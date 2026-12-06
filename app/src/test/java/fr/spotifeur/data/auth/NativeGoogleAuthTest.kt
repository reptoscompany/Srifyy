package fr.spotifeur.data.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeGoogleAuthTest {
    private val clientId = "1234567890-testclient.apps.googleusercontent.com"

    @Test
    fun normalizesConfiguredWebClientIdAndRejectsBlankOrPlaceholderValues() {
        assertNull(NativeGoogleAuth.normalizeClientId(null))
        assertNull(NativeGoogleAuth.normalizeClientId(""))
        assertNull(NativeGoogleAuth.normalizeClientId("   "))
        assertNull(NativeGoogleAuth.normalizeClientId("YOUR_WEB_CLIENT_ID"))
        assertEquals(clientId, NativeGoogleAuth.normalizeClientId(" $clientId "))
    }

    @Test
    fun selectsFirstTimeReturningAndAccountSwitchingQueryStrategiesCleanly() {
        assertEquals(
            GoogleCredentialQueryParams(filterByAuthorizedAccounts = false, autoSelectEnabled = false),
            NativeGoogleAuth.resolveInitialQueryParams(GoogleSignInMode.DEFAULT, hasPreviouslyAuthorized = false),
        )
        assertEquals(
            GoogleCredentialQueryParams(filterByAuthorizedAccounts = true, autoSelectEnabled = true),
            NativeGoogleAuth.resolveInitialQueryParams(GoogleSignInMode.DEFAULT, hasPreviouslyAuthorized = true),
        )
        assertEquals(
            GoogleCredentialQueryParams(filterByAuthorizedAccounts = false, autoSelectEnabled = false),
            NativeGoogleAuth.resolveInitialQueryParams(GoogleSignInMode.SWITCH_ACCOUNT, hasPreviouslyAuthorized = true),
        )
        assertEquals(
            GoogleCredentialQueryParams(filterByAuthorizedAccounts = true, autoSelectEnabled = true),
            NativeGoogleAuth.resolveInitialQueryParams(GoogleSignInMode.SILENT_OR_REFRESH, hasPreviouslyAuthorized = false),
        )
    }

    @Test
    fun classifiesCredentialErrorsCancellationAndNetworkFailures() {
        assertEquals(NativeGoogleAuthOutcome.Cancelled, NativeGoogleAuth.classifyException(GetCredentialCancellationException("user cancelled")))
        assertEquals(NativeGoogleAuthOutcome.NoGoogleAccount, NativeGoogleAuth.classifyException(NoCredentialException("none")))
        assertEquals(
            NativeGoogleAuthOutcome.Offline,
            NativeGoogleAuth.classifyException(GoogleTokenValidationException(GoogleTokenErrorReason.NETWORK_UNAVAILABLE, "offline")),
        )
        assertEquals(
            NativeGoogleAuthOutcome.TokenValidationFailed(GoogleTokenErrorReason.EXPIRED),
            NativeGoogleAuth.classifyException(GoogleTokenValidationException(GoogleTokenErrorReason.EXPIRED, "expired")),
        )
        assertEquals(
            NativeGoogleAuthOutcome.TokenValidationFailed(GoogleTokenErrorReason.MALFORMED_TOKEN),
            NativeGoogleAuth.classifyException(GoogleTokenValidationException(GoogleTokenErrorReason.MALFORMED_TOKEN, "malformed")),
        )
        assertTrue(NativeGoogleAuth.classifyException(GetCredentialProviderConfigurationException("no provider")) is NativeGoogleAuthOutcome.Error)
        assertEquals(
            NativeGoogleAuthOutcome.Error("Play services temporary failure"),
            NativeGoogleAuth.classifyException(GetCredentialCustomException("TYPE", "Play services temporary failure")),
        )
        assertEquals(
            NativeGoogleAuthOutcome.DeveloperConfigurationError("[28444] Developer console is not set up correctly."),
            NativeGoogleAuth.classifyException(GetCredentialCustomException("TYPE", "[28444] Developer console is not set up correctly.")),
        )
        assertEquals(
            NativeGoogleAuthOutcome.Error(null),
            NativeGoogleAuth.classifyException(IllegalStateException("unexpected")),
        )
    }

    @Test
    fun sessionSerializationAndExpirationDetectExpiredTokensCleanly() {
        val session = GoogleAccountSession(
            subject = "sub-1",
            email = "alex@gmail.com",
            displayName = "Alex",
            photoUrl = "https://example.com/p.png",
            idToken = "header.payload.sig",
            issuedAtEpochSec = 1000L,
            expiresAtEpochSec = 4600L,
            signedInAtMs = 1_800_000_000_000L,
        )
        val decoded = GoogleAccountSession.decodeJson(GoogleAccountSession.encodeJson(session))
        assertNotNull(decoded)
        assertEquals(session, decoded)
        assertFalse(session.isCredentialExpired(nowEpochSec = 4599L))
        assertTrue(session.isCredentialExpired(nowEpochSec = 4600L))
        assertEquals("Alex", session.preferredLabel)
        assertEquals("alex@gmail.com", session.copy(displayName = " ").preferredLabel)
        assertNull(GoogleAccountSession.decodeJson("{}"))
        assertNull(GoogleAccountSession.decodeJson("not-json"))
    }

    @Test
    fun systemAccountChooserFallbackMatchesRecoverableFailuresOnly() {
        assertTrue(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.MissingConfig))
        assertTrue(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.NoGoogleAccount))
        assertTrue(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.DeveloperConfigurationError("28444")))
        assertTrue(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.Error("gms error")))

        assertFalse(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.Cancelled))
        assertFalse(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.Offline))
        assertFalse(NativeGoogleAuth.shouldFallbackToSystemAccountChooser(NativeGoogleAuthOutcome.TokenValidationFailed(GoogleTokenErrorReason.EXPIRED)))
        assertFalse(
            NativeGoogleAuth.shouldFallbackToSystemAccountChooser(
                NativeGoogleAuthOutcome.Success(
                    GoogleAccountSession(
                        subject = "sub-1",
                        email = "alex@gmail.com",
                        idToken = "id.token.sig",
                    ),
                ),
            ),
        )
    }
}
