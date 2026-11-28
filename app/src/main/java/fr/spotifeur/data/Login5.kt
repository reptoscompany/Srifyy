package fr.spotifeur.data

import android.os.SystemClock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** The server does not take this Login5 version or request layout; another version may. */
internal class Login5ProtocolRefused(message: String) : SpotifyFailure(message)

/** Login5 answered with an error code (`LoginResponse` field 2). */
internal class Login5Error(
    message: String,
    val error: Int,
    status: Int? = null,
    val fromProtocolFallback: Boolean = false,
) : SpotifyFailure(message, status)

/** Spotify returned a security challenge (e.g. CAPTCHA, WebAuthn, or integrity check) that cannot be shown natively. */
internal class Login5ChallengeUnsupported(
    message: String,
    val challengeField: Int?,
    val method: Int,
) : SpotifyFailure(message)

internal class StoredCredential(val username: String, val bytes: ByteArray)

internal class LoginGrant(val access: String, val expiresAt: Long, val credential: StoredCredential?) {
    fun valid() = SystemClock.elapsedRealtime() < expiresAt
}

internal class Login5(
    private val transport: SpotifyTransport,
    private val clientId: String,
    private val deviceId: String,
) {
    suspend fun email(
        clientToken: String,
        email: String,
        flowId: String,
        code: suspend (Int) -> String,
    ): LoginGrant = try {
        exchange(
            clientToken, METHOD_EMAIL, proto { writeString(1, email) },
            version = 4, flowId = flowId, requestCode = code,
        )
    } catch (failure: Login5ProtocolRefused) {
        throw Login5ProtocolRefused("Spotify rejected email-code sign-in on login protocol v4.")
    }

    /**
     * Password sign-in. The 9.2 app sends `NativePassword` (1 id, 2 password) as field 101 of a v4
     * request with a flow ID; v3 (`LegacyV3Password`, same field) is only used if v4 is refused as a protocol.
     */
    suspend fun password(
        clientToken: String,
        username: String,
        password: String,
        code: suspend (Int) -> String,
    ): LoginGrant {
        val credential = proto {
            writeString(1, username)
            writeString(2, password)
        }
        val flowId = java.util.UUID.randomUUID().toString()
        try {
            return try {
                exchange(clientToken, METHOD_PASSWORD, credential, version = 4, flowId = flowId, requestCode = code)
            } catch (failure: Login5ProtocolRefused) {
                try {
                    exchange(clientToken, METHOD_PASSWORD, credential, requestCode = code)
                } catch (fallbackRefused: Login5ProtocolRefused) {
                    throw Login5ProtocolRefused("Spotify rejected both modern (v4) and legacy (v3) password login protocols.")
                } catch (fallbackError: Login5Error) {
                    throw Login5Error(
                        fallbackError.message ?: "Spotify rejected password sign-in after protocol fallback.",
                        fallbackError.error,
                        fallbackError.status,
                        fromProtocolFallback = true,
                    )
                }
            }
        } finally {
            credential.fill(0)
        }
    }

    /**
     * Sign-in with Google: `GoogleSignInCredential` as field 108 (v4: 1 auth_code, 2 redirect_uri, 3 id_token).
     * The 9.2 app sends either an ID token alone (Credential Manager) or an auth code with its redirect
     * address (Google Sign-In). The ID token is tried first, then the code; v3 (code only) if v4 is
     * refused as a protocol.
     */
    suspend fun google(clientToken: String, authCode: String?, idToken: String?, redirectUri: String, code: suspend (Int) -> String): LoginGrant {
        val attempts = listOfNotNull(
            idToken?.let { token -> "id_token" to proto { writeString(3, token) } },
            authCode?.let { value -> "auth_code" to proto { writeString(1, value); writeString(2, redirectUri) } },
        )
        require(attempts.isNotEmpty())
        var refused: SpotifyFailure? = null
        try {
            for ((kind, credential) in attempts) {
                try {
                    return exchange(clientToken, GOOGLE_SIGN_IN, credential, version = 4, flowId = java.util.UUID.randomUUID().toString(), requestCode = code)
                } catch (failure: Login5Error) {
                    fr.spotifeur.data.diagnostics.DiagnosticLog.record("login", "google $kind v4 error=${failure.error}")
                    refused = failure
                } catch (failure: Login5ProtocolRefused) {
                    if (kind != "auth_code") { refused = failure; continue }
                    return exchange(clientToken, GOOGLE_SIGN_IN, credential, requestCode = code)
                }
            }
        } finally {
            attempts.forEach { it.second.fill(0) }
        }
        throw refused ?: SpotifyFailure("Spotify sign-in with Google failed.")
    }

    suspend fun restore(clientToken: String, saved: StoredCredential): LoginGrant =
        exchange(clientToken, 100, proto {
            writeString(1, saved.username)
            writeByteArray(2, saved.bytes)
        }) { throw SpotifyAuthRequired("Spotify requires signing in again.") }

    private suspend fun exchange(
        clientToken: String,
        method: Int,
        credentials: ByteArray,
        version: Int = 3,
        flowId: String? = null,
        requestCode: suspend (Int) -> String,
    ): LoginGrant {
        var context: ByteArray? = null
        var solutions = emptyList<ByteArray>()
        var codeSubmitted = false
        repeat(4) {
            val body = proto {
                writeByteArray(1, proto {
                    writeString(1, clientId)
                    writeString(2, deviceId)
                })
                context?.let { writeByteArray(2, it) }
                if (solutions.isNotEmpty()) {
                    writeByteArray(3, proto { solutions.forEach { writeByteArray(1, it) } })
                }
                if (version == 4 && flowId != null) writeString(6, flowId)
                writeByteArray(method, credentials)
            }
            val request = Request.Builder().url("https://login5.spotify.com/v$version/login")
                .header("Accept", "application/x-protobuf")
                .header("client-token", clientToken)
                .post(body.toRequestBody("application/x-protobuf".toMediaType()))
                .build()
            val response = try {
                Proto(transport.send(request, "Spotify sign-in"))
            } catch (failure: SpotifyFailure) {
                if (failure.status == 400) throw Login5ProtocolRefused("Spotify rejected Android login protocol v$version.")
                throw failure
            } finally {
                body.fill(0)
            }
            response.message(1)?.let(::readGrant)?.let { return it }
            response.number(2)?.let { error ->
                throw mapLogin5Error(error, method, version, codeSubmitted)
            }

            val challengeContext = response.bytes(5) ?: throw SpotifyFailure("Missing Login5 context.")
            val challenges = response.message(3)?.messages(1).orEmpty()
            if (challenges.isEmpty() || challenges.size > 4) throw SpotifyFailure("Unexpected Login5 challenge.")
            context = challengeContext
            solutions = challenges.map { challenge ->
                val hashcash = challenge.message(1)
                if (hashcash != null) {
                    val prefix = hashcash.bytes(1) ?: throw SpotifyFailure("Invalid Hashcash challenge.")
                    val start = System.nanoTime()
                    val suffix = solveHashcash(challengeContext, prefix, hashcash.number(2) ?: 0)
                    val elapsed = System.nanoTime() - start
                    proto {
                        writeByteArray(1, proto {
                            writeByteArray(1, suffix)
                            writeByteArray(2, proto {
                                writeInt64(1, elapsed / 1_000_000_000L)
                                writeInt32(2, (elapsed % 1_000_000_000L).toInt())
                            })
                        })
                    }
                } else {
                    val code = challenge.message(2) ?: run {
                        val type = (3..10).firstOrNull { challenge.bytes(it) != null }
                        fr.spotifeur.data.diagnostics.DiagnosticLog.record("login", "unsupported challenge field=${type ?: "unknown"} method=$method v$version")
                        throw unsupportedChallengeFailure(method, type)
                    }
                    val length = code.number(2)?.takeIf { it in 1..12 } ?: 6
                    val value = requestCode(length)
                    codeSubmitted = true
                    proto { writeByteArray(2, proto { writeString(1, value) }) }
                }
            }
        }
        throw SpotifyFailure("Spotify keeps renewing the login challenge.")
    }

    private fun readGrant(ok: Proto): LoginGrant {
        val access = ok.text(2)?.takeIf { it.isNotBlank() && it.all { char -> char in '!'..'~' } }
            ?: throw SpotifyFailure("Invalid Login5 token.")
        val expiry = ok.number(4)?.takeIf { it > 0 } ?: throw SpotifyFailure("Invalid Login5 token lifetime.")
        val username = ok.text(1)?.takeIf(String::isNotBlank)
        val saved = ok.bytes(3)?.takeIf(ByteArray::isNotEmpty)?.let { bytes ->
            username?.let { StoredCredential(it, bytes) }
        }
        return LoginGrant(access, SystemClock.elapsedRealtime() + expiry * 1000L - minOf(30_000L, expiry * 100L), saved)
    }
}

internal const val METHOD_PASSWORD = 101
internal const val METHOD_EMAIL = 111
/** `LoginRequest` field of `GoogleSignInCredential` (librespot's v3 schema; accepted as a credential in v4). */
internal const val GOOGLE_SIGN_IN = 108

internal fun mapLogin5Error(
    error: Int,
    method: Int,
    version: Int,
    codeSubmitted: Boolean,
): SpotifyFailure = when (error) {
    1 -> Login5Error(
        when {
            method == METHOD_EMAIL && codeSubmitted -> "Spotify rejected the verification code. Request a new code to try again."
            method == METHOD_EMAIL -> "Spotify could not sign in with that email address."
            method == GOOGLE_SIGN_IN -> "Spotify did not accept this Google account. It must be linked to a Spotify account."
            else -> "Incorrect email/username or password. Check your credentials and try again."
        },
        1, 401,
    )
    3 -> Login5ProtocolRefused("Spotify rejected Android login protocol v$version.")
    5 -> Login5Error(
        when (method) {
            GOOGLE_SIGN_IN -> "Spotify found no account linked to this Google account."
            METHOD_EMAIL -> "Spotify found no account for that email address."
            else -> "Spotify found no account for that email or username."
        },
        5, 401,
    )
    6, 8 -> SpotifyRateLimited("Spotify is limiting sign-in attempts right now. Wait a minute and try again.", 60_000L)
    else -> Login5Error("Spotify sign-in was rejected (code $error).", error)
}

internal fun unsupportedChallengeFailure(method: Int, challengeField: Int?): Login5ChallengeUnsupported {
    val message = if (method == METHOD_PASSWORD) {
        "Spotify requested an additional security check (CAPTCHA, WebAuthn, or device integrity) that SRIFYY cannot show. Use an email verification code instead."
    } else {
        "Spotify requires a security check that SRIFYY cannot complete natively. Wait and retry later."
    }
    return Login5ChallengeUnsupported(message, challengeField, method)
}
