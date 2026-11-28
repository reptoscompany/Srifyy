package fr.spotifeur.data.auth

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64

class GoogleIdTokenValidatorTest {
    private val clientId = "1234567890-testclient.apps.googleusercontent.com"
    private val nowSec = 1_800_000_000L

    private val keyPair: KeyPair = KeyPairGenerator.getInstance("RSA").apply {
        initialize(2048)
    }.generateKeyPair()

    private fun jwksFor(kid: String, pair: KeyPair = keyPair): String {
        val pub = pair.public as RSAPublicKey
        fun b64Unsigned(value: java.math.BigInteger): String {
            val raw = value.toByteArray()
            val stripped = if (raw.size > 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
            return Base64.getUrlEncoder().withoutPadding().encodeToString(stripped)
        }
        val jwk = JSONObject()
            .put("kty", "RSA")
            .put("alg", "RS256")
            .put("use", "sig")
            .put("kid", kid)
            .put("n", b64Unsigned(pub.modulus))
            .put("e", b64Unsigned(pub.publicExponent))
        return JSONObject().put("keys", JSONArray().put(jwk)).toString()
    }

    private fun signJwt(
        header: JSONObject,
        payload: JSONObject,
        pair: KeyPair = keyPair,
    ): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val h = encoder.encodeToString(header.toString().toByteArray(Charsets.UTF_8))
        val p = encoder.encodeToString(payload.toString().toByteArray(Charsets.UTF_8))
        val input = "$h.$p"
        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(pair.private)
            update(input.toByteArray(Charsets.US_ASCII))
        }.sign()
        return "$input.${encoder.encodeToString(sig)}"
    }

    private fun defaultHeader(kid: String = "key-1") = JSONObject()
        .put("alg", "RS256")
        .put("typ", "JWT")
        .put("kid", kid)

    private fun defaultPayload(
        iss: String = "https://accounts.google.com",
        aud: Any = clientId,
        nonce: String = "nonce-123",
        exp: Long = nowSec + 3600L,
        iat: Long = nowSec,
        sub: String = "google-sub-42",
        email: String = "listener@gmail.com",
        emailVerified: Boolean = true,
    ) = JSONObject()
        .put("iss", iss)
        .put("aud", aud)
        .put("nonce", nonce)
        .put("exp", exp)
        .put("iat", iat)
        .put("sub", sub)
        .put("email", email)
        .put("email_verified", emailVerified)
        .put("name", "Alex Listener")
        .put("picture", "https://lh3.googleusercontent.com/a/avatar")

    @Test
    fun validatesGenuineSignedGoogleIdTokenAndSupportsKeyRotationRefresh() {
        val token = signJwt(defaultHeader("key-rotated"), defaultPayload())
        var calls = 0
        val result = GoogleIdTokenValidator.validate(
            idToken = token,
            expectedAudience = clientId,
            expectedNonce = "nonce-123",
            nowEpochSec = nowSec,
            jwksProvider = { forceRefresh ->
                calls++
                if (forceRefresh) jwksFor("key-rotated") else jwksFor("key-old")
            },
        )
        assertEquals(2, calls)
        assertEquals("google-sub-42", result.subject)
        assertEquals("listener@gmail.com", result.email)
        assertEquals("Alex Listener", result.displayName)
        assertTrue(result.emailVerified)
    }

    @Test
    fun rejectsTamperedPayloadOrWrongKeySignature() {
        val parts = signJwt(defaultHeader("key-1"), defaultPayload()).split('.').toMutableList()
        val alteredPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
            defaultPayload(email = "attacker@gmail.com").toString().toByteArray(Charsets.UTF_8),
        )
        val tampered = "${parts[0]}.$alteredPayload.${parts[2]}"
        val ex = assertThrows(GoogleTokenValidationException::class.java) {
            GoogleIdTokenValidator.validate(
                idToken = tampered,
                expectedAudience = clientId,
                expectedNonce = "nonce-123",
                nowEpochSec = nowSec,
                jwksProvider = { jwksFor("key-1") },
            )
        }
        assertEquals(GoogleTokenErrorReason.SIGNATURE_INVALID, ex.reason)
    }

    @Test
    fun rejectsExpiredWrongAudienceWrongIssuerWrongNonceAndUnverifiedEmail() {
        fun assertReason(expected: GoogleTokenErrorReason, token: String) {
            val ex = assertThrows(GoogleTokenValidationException::class.java) {
                GoogleIdTokenValidator.parseAndValidateClaims(
                    idToken = token,
                    expectedAudience = clientId,
                    expectedNonce = "nonce-123",
                    nowEpochSec = nowSec,
                )
            }
            assertEquals(expected, ex.reason)
        }

        assertReason(GoogleTokenErrorReason.MALFORMED_TOKEN, "not.a.valid.jwt")
        assertReason(
            GoogleTokenErrorReason.UNSUPPORTED_ALGORITHM,
            signJwt(JSONObject().put("alg", "HS256").put("kid", "k"), defaultPayload()),
        )
        assertReason(
            GoogleTokenErrorReason.WRONG_ISSUER,
            signJwt(defaultHeader(), defaultPayload(iss = "https://evil.example")),
        )
        assertReason(
            GoogleTokenErrorReason.WRONG_AUDIENCE,
            signJwt(defaultHeader(), defaultPayload(aud = "other-client.apps.googleusercontent.com")),
        )
        assertReason(
            GoogleTokenErrorReason.NONCE_MISMATCH,
            signJwt(defaultHeader(), defaultPayload(nonce = "wrong-nonce")),
        )
        assertReason(
            GoogleTokenErrorReason.EXPIRED,
            signJwt(defaultHeader(), defaultPayload(exp = nowSec - 600L)),
        )
        assertReason(
            GoogleTokenErrorReason.UNVERIFIED_EMAIL,
            signJwt(defaultHeader(), defaultPayload(emailVerified = false)),
        )
        assertReason(
            GoogleTokenErrorReason.MISSING_IDENTITY,
            signJwt(defaultHeader(), defaultPayload(sub = " ")),
        )
    }
}
