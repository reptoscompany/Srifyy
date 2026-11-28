package fr.spotifeur

import fr.spotifeur.data.Login5Error
import fr.spotifeur.data.Login5ProtocolRefused
import fr.spotifeur.data.METHOD_EMAIL
import fr.spotifeur.data.METHOD_PASSWORD
import fr.spotifeur.data.SpotifyFailure
import fr.spotifeur.data.SpotifyRateLimited
import fr.spotifeur.data.mapLogin5Error
import fr.spotifeur.data.unsupportedChallengeFailure
import fr.spotifeur.presentation.screens.SpotifySignInFormState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SpotifyEmailPasswordLoginTest {

    @Test
    fun login5ErrorsMapCredentialsUnknownAccountRateLimitAndProtocolRefusal() {
        val wrongPassword = mapLogin5Error(error = 1, method = METHOD_PASSWORD, version = 4, codeSubmitted = false)
        assertTrue(wrongPassword is Login5Error)
        assertTrue(wrongPassword.message!!.contains("password", ignoreCase = true))

        val wrongEmailCode = mapLogin5Error(error = 1, method = METHOD_EMAIL, version = 4, codeSubmitted = true)
        assertTrue(wrongEmailCode is Login5Error)
        assertTrue(wrongEmailCode.message!!.contains("verification code", ignoreCase = true))

        val unknownPasswordAccount = mapLogin5Error(error = 5, method = METHOD_PASSWORD, version = 4, codeSubmitted = false)
        assertTrue(unknownPasswordAccount is Login5Error)
        assertTrue(unknownPasswordAccount.message!!.contains("no account", ignoreCase = true))

        val unknownEmailAccount = mapLogin5Error(error = 5, method = METHOD_EMAIL, version = 4, codeSubmitted = false)
        assertTrue(unknownEmailAccount is Login5Error)
        assertTrue(unknownEmailAccount.message!!.contains("email", ignoreCase = true))

        val rateLimited = mapLogin5Error(error = 6, method = METHOD_PASSWORD, version = 4, codeSubmitted = false)
        assertTrue(rateLimited is SpotifyRateLimited)
        assertEquals(429, rateLimited.status)

        val rateLimited8 = mapLogin5Error(error = 8, method = METHOD_EMAIL, version = 4, codeSubmitted = false)
        assertTrue(rateLimited8 is SpotifyRateLimited)

        val protocolRefused = mapLogin5Error(error = 3, method = METHOD_PASSWORD, version = 4, codeSubmitted = false)
        assertTrue(protocolRefused is Login5ProtocolRefused)
    }

    @Test
    fun unsupportedPasswordChallengeOffersEmailCodeFallbackWhileEmailChallengeDoesNot() {
        val passwordChallenge = unsupportedChallengeFailure(method = METHOD_PASSWORD, challengeField = 4)
        val passwordUi = toAccountErrorUi(passwordChallenge)
        assertTrue(passwordUi.offerEmailCodeFallback)
        assertTrue(passwordUi.error!!.contains("email", ignoreCase = true))

        val emailChallenge = unsupportedChallengeFailure(method = METHOD_EMAIL, challengeField = 7)
        val emailUi = toAccountErrorUi(emailChallenge)
        assertFalse(emailUi.offerEmailCodeFallback)

        val protocolFallbackUi = toAccountErrorUi(
            Login5ProtocolRefused("Spotify rejected both modern (v4) and legacy (v3) password login protocols."),
        )
        assertFalse(protocolFallbackUi.offerEmailCodeFallback)
        assertTrue(protocolFallbackUi.error!!.contains("v3"))

        assertTrue(toAccountErrorUi(IOException("timeout")).error!!.contains("interrupted", ignoreCase = true))
        assertTrue(toAccountErrorUi(SpotifyFailure("Custom failure")).error == "Custom failure")
    }

    @Test
    fun formStatePreservesPasswordOnFailureAndClearsOnlyOnSuccessCancelOrSwitch() {
        val entered = SpotifySignInFormState(
            username = "user@gmail.com",
            password = "secret-password",
            passwordMode = true,
        )

        // Authentication failure retains typed password so user can retry without retyping.
        val afterFailure = entered.reconcileAuthProgress(
            wasWorking = true,
            nowWorking = false,
            error = "Incorrect password",
            hasCodePrompt = false,
        )
        assertEquals("secret-password", afterFailure.password)
        assertEquals("user@gmail.com", afterFailure.username)

        // Successful completion clears password cleanly.
        val afterSuccess = entered.reconcileAuthProgress(
            wasWorking = true,
            nowWorking = false,
            error = null,
            hasCodePrompt = false,
        )
        assertEquals("", afterSuccess.password)
        assertEquals("", afterSuccess.code)

        // Explicit cancel clears password cleanly while keeping username.
        val afterCancel = entered.cancel()
        assertEquals("", afterCancel.password)
        assertEquals("user@gmail.com", afterCancel.username)

        // Switching to email-code fallback clears password, switches mode, and detects email address.
        val (fallbackWithEmail, hasEmail) = entered.switchToEmailCodeFallback()
        assertTrue(hasEmail)
        assertFalse(fallbackWithEmail.passwordMode)
        assertEquals("", fallbackWithEmail.password)
        assertEquals("user@gmail.com", fallbackWithEmail.username)

        val (fallbackUsernameOnly, hasEmailOnly) = entered.copy(username = "plain_username").switchToEmailCodeFallback()
        assertFalse(hasEmailOnly)
        assertFalse(fallbackUsernameOnly.passwordMode)
        assertEquals("", fallbackUsernameOnly.password)
    }
}
