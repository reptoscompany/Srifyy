package fr.spotifeur.data.auth

import fr.spotifeur.data.NetworkMonitor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.concurrent.TimeUnit

internal enum class GoogleTokenErrorReason {
    MALFORMED_TOKEN,
    UNSUPPORTED_ALGORITHM,
    WRONG_ISSUER,
    WRONG_AUDIENCE,
    EXPIRED,
    NONCE_MISMATCH,
    MISSING_IDENTITY,
    UNVERIFIED_EMAIL,
    SIGNATURE_INVALID,
    NETWORK_UNAVAILABLE,
}

internal class GoogleTokenValidationException(
    val reason: GoogleTokenErrorReason,
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause)

internal data class ValidatedGoogleToken(
    val subject: String,
    val email: String,
    val emailVerified: Boolean,
    val displayName: String?,
    val photoUrl: String?,
    val issuedAtEpochSec: Long,
    val expiresAtEpochSec: Long,
    val keyId: String,
    val algorithm: String,
    internal val signingInput: ByteArray,
    internal val signatureBytes: ByteArray,
)

/**
 * Validates Google OIDC ID tokens received from Android Credential Manager:
 * checks JWT structure, issuer, audience, nonce, expiration, email identity, and
 * verifies the RS256 signature against Google's official JWKS certs endpoint.
 */
internal object GoogleIdTokenValidator {
    private const val CERTS_URL = "https://www.googleapis.com/oauth2/v3/certs"
    private const val CLOCK_SKEW_SECONDS = 300L
    private const val DEFAULT_JWKS_CACHE_MS = 30L * 60 * 1000
    private val VALID_ISSUERS = setOf("https://accounts.google.com", "accounts.google.com")

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @Volatile private var cachedJwksJson: String? = null
    @Volatile private var cachedJwksExpiresAtMs: Long = 0L

    fun validate(
        idToken: String,
        expectedAudience: String,
        expectedNonce: String?,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        jwksProvider: (forceRefresh: Boolean) -> String = ::fetchGoogleJwks,
    ): ValidatedGoogleToken {
        val parsed = parseAndValidateClaims(
            idToken = idToken,
            expectedAudience = expectedAudience,
            expectedNonce = expectedNonce,
            nowEpochSec = nowEpochSec,
        )

        var jwks = jwksProvider(false)
        var verified = verifySignatureWithJwks(parsed, jwks)
        if (!verified) {
            // Key rotation can introduce a new kid before the cached JWKS expires.
            jwks = jwksProvider(true)
            verified = verifySignatureWithJwks(parsed, jwks)
        }
        if (!verified) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.SIGNATURE_INVALID,
                "Google ID token signature could not be verified.",
            )
        }
        return parsed
    }

    fun parseAndValidateClaims(
        idToken: String,
        expectedAudience: String,
        expectedNonce: String?,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): ValidatedGoogleToken {
        val parts = idToken.trim().split('.')
        if (parts.size != 3 || parts.any(String::isEmpty)) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.MALFORMED_TOKEN,
                "Malformed Google ID token.",
            )
        }

        val headerJson = decodeJsonObject(parts[0])
            ?: throw GoogleTokenValidationException(GoogleTokenErrorReason.MALFORMED_TOKEN, "Invalid JWT header.")
        val payloadJson = decodeJsonObject(parts[1])
            ?: throw GoogleTokenValidationException(GoogleTokenErrorReason.MALFORMED_TOKEN, "Invalid JWT payload.")
        val signatureBytes = decodeBase64Url(parts[2])
            ?: throw GoogleTokenValidationException(GoogleTokenErrorReason.MALFORMED_TOKEN, "Invalid JWT signature encoding.")

        val algorithm = headerJson.optString("alg").trim()
        if (algorithm != "RS256") {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.UNSUPPORTED_ALGORITHM,
                "Unsupported Google ID token algorithm: $algorithm",
            )
        }
        val keyId = headerJson.optString("kid").trim()
        if (keyId.isEmpty()) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.MALFORMED_TOKEN,
                "Missing key identifier (kid) in Google ID token.",
            )
        }

        val issuer = payloadJson.optString("iss").trim()
        if (issuer !in VALID_ISSUERS) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.WRONG_ISSUER,
                "Untrusted Google ID token issuer.",
            )
        }

        if (!matchesAudience(payloadJson, expectedAudience)) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.WRONG_AUDIENCE,
                "Google ID token audience does not match SRIFYY configuration.",
            )
        }

        if (expectedNonce != null) {
            val tokenNonce = payloadJson.optString("nonce")
            if (tokenNonce != expectedNonce) {
                throw GoogleTokenValidationException(
                    GoogleTokenErrorReason.NONCE_MISMATCH,
                    "Google ID token nonce mismatch.",
                )
            }
        }

        val expiresAt = payloadJson.optLong("exp", -1L)
        if (expiresAt <= 0L || nowEpochSec >= expiresAt + CLOCK_SKEW_SECONDS) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.EXPIRED,
                "Google ID token has expired.",
            )
        }

        val issuedAt = payloadJson.optLong("iat", 0L)
        if (issuedAt > 0L && issuedAt > nowEpochSec + CLOCK_SKEW_SECONDS) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.EXPIRED,
                "Google ID token issued-at timestamp is invalid.",
            )
        }

        val subject = payloadJson.optString("sub").trim()
        val email = payloadJson.optString("email").trim()
        if (subject.isEmpty() || email.isEmpty()) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.MISSING_IDENTITY,
                "Google ID token is missing required account identity.",
            )
        }

        val emailVerified = if (payloadJson.has("email_verified")) {
            payloadJson.optBoolean("email_verified", false)
        } else {
            true
        }
        if (!emailVerified) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.UNVERIFIED_EMAIL,
                "Google account email address is not verified.",
            )
        }

        val displayName = payloadJson.optString("name").trim().takeIf(String::isNotEmpty)
        val photoUrl = payloadJson.optString("picture").trim().takeIf { it.startsWith("https://") }
        val signingInput = "${parts[0]}.${parts[1]}".toByteArray(Charsets.US_ASCII)

        return ValidatedGoogleToken(
            subject = subject,
            email = email,
            emailVerified = emailVerified,
            displayName = displayName,
            photoUrl = photoUrl,
            issuedAtEpochSec = issuedAt,
            expiresAtEpochSec = expiresAt,
            keyId = keyId,
            algorithm = algorithm,
            signingInput = signingInput,
            signatureBytes = signatureBytes,
        )
    }

    fun verifySignatureWithJwks(token: ValidatedGoogleToken, jwksJson: String): Boolean {
        val root = runCatching { JSONObject(jwksJson) }.getOrNull() ?: return false
        val keys = root.optJSONArray("keys") ?: return false
        for (index in 0 until keys.length()) {
            val jwk = keys.optJSONObject(index) ?: continue
            if (jwk.optString("kty") != "RSA") continue
            if (jwk.optString("kid") != token.keyId) continue
            val use = jwk.optString("use")
            if (use.isNotEmpty() && use != "sig") continue
            val alg = jwk.optString("alg")
            if (alg.isNotEmpty() && alg != token.algorithm) continue

            val publicKey = parseRsaPublicKey(jwk) ?: continue
            val verified = runCatching {
                Signature.getInstance("SHA256withRSA").apply {
                    initVerify(publicKey)
                    update(token.signingInput)
                }.verify(token.signatureBytes)
            }.getOrDefault(false)
            if (verified) return true
        }
        return false
    }

    private fun parseRsaPublicKey(jwk: JSONObject): RSAPublicKey? {
        val modulusBytes = decodeBase64Url(jwk.optString("n")) ?: return null
        val exponentBytes = decodeBase64Url(jwk.optString("e")) ?: return null
        val modulus = BigInteger(1, modulusBytes)
        val exponent = BigInteger(1, exponentBytes)
        return runCatching {
            KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(modulus, exponent)) as? RSAPublicKey
        }.getOrNull()
    }

    private fun fetchGoogleJwks(forceRefresh: Boolean): String {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = cachedJwksJson
            if (cached != null && now < cachedJwksExpiresAtMs) return cached
        }
        if (!NetworkMonitor.online.value) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.NETWORK_UNAVAILABLE,
                "Network connection is required to verify Google sign-in.",
            )
        }
        val request = Request.Builder().url(CERTS_URL).get().build()
        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw GoogleTokenValidationException(
                        GoogleTokenErrorReason.NETWORK_UNAVAILABLE,
                        "Could not fetch Google verification keys (HTTP ${response.code}).",
                    )
                }
                val body = response.body?.string()?.takeIf { it.isNotBlank() }
                    ?: throw GoogleTokenValidationException(
                        GoogleTokenErrorReason.NETWORK_UNAVAILABLE,
                        "Empty Google verification keys response.",
                    )
                val maxAgeSec = response.header("Cache-Control")
                    ?.let { Regex("max-age=(\\d+)").find(it)?.groupValues?.get(1)?.toLongOrNull() }
                val ttlMs = (maxAgeSec?.times(1000L) ?: DEFAULT_JWKS_CACHE_MS).coerceIn(60_000L, 6 * 3600_000L)
                cachedJwksJson = body
                cachedJwksExpiresAtMs = now + ttlMs
                return body
            }
        } catch (alreadyTyped: GoogleTokenValidationException) {
            throw alreadyTyped
        } catch (io: IOException) {
            throw GoogleTokenValidationException(
                GoogleTokenErrorReason.NETWORK_UNAVAILABLE,
                "Network unavailable while verifying Google sign-in.",
                io,
            )
        }
    }

    private fun matchesAudience(payload: JSONObject, expectedAudience: String): Boolean {
        val normalizedExpected = expectedAudience.trim()
        if (normalizedExpected.isEmpty()) return false
        val rawAud = payload.opt("aud") ?: return false
        return when (rawAud) {
            is String -> rawAud.trim() == normalizedExpected
            is JSONArray -> (0 until rawAud.length()).any { rawAud.optString(it).trim() == normalizedExpected }
            else -> false
        }
    }

    private fun decodeJsonObject(encodedPart: String): JSONObject? {
        val bytes = decodeBase64Url(encodedPart) ?: return null
        return runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrNull()
    }

    private fun decodeBase64Url(raw: String): ByteArray? {
        if (raw.isBlank()) return null
        return runCatching { Base64.getUrlDecoder().decode(raw.trim()) }.getOrNull()
    }
}
