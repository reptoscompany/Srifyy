package fr.spotifeur.presentation.screens

import android.app.Activity
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import fr.spotifeur.data.youtube.YouTubeAuthRequired
import fr.spotifeur.presentation.shouldShowStartupAuthScreen
import fr.spotifeur.data.youtube.YouTubeFailure
import fr.spotifeur.data.youtube.delegatedPageId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GoogleSignInSupportTest {

    @Test
    fun successfulGoogleAuthRecognizesCookiesAndConfig() {
        val cookie = "SID=abc; __Secure-3PAPISID=token_123; SAPISID=sapisid_456"
        assertTrue(hasSignedInAuthCookies(cookie))

        val config = parseYouTubePageConfig("""{"v":"CgtVISITOR123","d":"mainAccount||"}""")
        assertEquals("CgtVISITOR123", config.visitorData)
        assertEquals("mainAccount||", config.dataSyncId)
        assertTrue(config.hasCompleteConfig)
        assertEquals(
            LeaveAction.FINISH,
            resolveLeaveAction(checking = false, hasAuthCookies = true, currentHost = "music.youtube.com", sentToMusic = true),
        )
    }

    @Test
    fun accountCancellationPopsBackCleanlyWithoutAuthCookies() {
        assertEquals(
            LeaveAction.POP_BACK,
            resolveLeaveAction(checking = false, hasAuthCookies = false, currentHost = "accounts.google.com", sentToMusic = false),
        )
        assertEquals(
            LeaveAction.IGNORE,
            resolveLeaveAction(checking = true, hasAuthCookies = true, currentHost = "music.youtube.com", sentToMusic = true),
        )
        assertEquals(
            LeaveAction.CONTINUE_TO_MUSIC,
            resolveLeaveAction(checking = false, hasAuthCookies = true, currentHost = "www.youtube.com", sentToMusic = false),
        )
    }

    @Test
    fun unavailableOrPartialCookiesAreRejected() {
        assertFalse(hasSignedInAuthCookies(null))
        assertFalse(hasSignedInAuthCookies(""))
        assertFalse(hasSignedInAuthCookies("VISITOR_INFO1_LIVE=xyz; YSC=abc"))
        assertTrue(hasSignedInAuthCookies("__Secure-3PAPISID=only_secure_cookie"))
        assertTrue(hasSignedInAuthCookies("SAPISID=only_sapisid"))
    }

    @Test
    fun missingVisitorDataRetriesBoundedlyAndRecoversOrCompletes() = runBlocking {
        // Delayed hydration: available on 3rd attempt
        var calls = 0
        var delays = 0
        val recovered = extractYouTubePageConfigWithRetry(
            evaluateConfig = {
                calls++
                when (calls) {
                    1 -> "null"
                    2 -> """{"v":"","d":""}"""
                    else -> """{"v":"CgtREADY","d":"acct||"}"""
                }
            },
            pause = { delays++ },
            maxAttempts = 6,
            retryDelayMs = 10L,
        )
        assertEquals(3, calls)
        assertEquals(2, delays)
        assertEquals("CgtREADY", recovered.visitorData)
        assertEquals("acct||", recovered.dataSyncId)

        // Permanently missing VISITOR_DATA must stop cleanly after maxAttempts
        var missedCalls = 0
        var missedDelays = 0
        val fallback = extractYouTubePageConfigWithRetry(
            evaluateConfig = {
                missedCalls++
                """{"v":"","d":""}"""
            },
            pause = { missedDelays++ },
            maxAttempts = 4,
            retryDelayMs = 10L,
        )
        assertEquals(4, missedCalls)
        assertEquals(3, missedDelays)
        assertNull(fallback.visitorData)
        assertNull(fallback.dataSyncId)
    }

    @Test
    fun brandAccountDelegationIsPreservedFromExtractedConfig() {
        val brandConfig = parseYouTubePageConfig("""{"v":"CgtBRAND","d":"page_987||owner_123"}""")
        assertEquals("CgtBRAND", brandConfig.visitorData)
        assertEquals("page_987||owner_123", brandConfig.dataSyncId)
        assertEquals("page_987", delegatedPageId(brandConfig.dataSyncId))

        // Main account format still resolves no delegation page id
        val mainConfig = parseYouTubePageConfig(""""{\"v\":\"CgtMAIN\",\"d\":\"owner_123||\"}"""")
        assertEquals("CgtMAIN", mainConfig.visitorData)
        assertNull(delegatedPageId(mainConfig.dataSyncId))
    }

    @Test
    fun navigationSchemesErrorsAndSanitizedLoggingHandleFailuresSafely() {
        assertTrue(isAllowedNavigationScheme("https"))
        assertTrue(isAllowedNavigationScheme("http"))
        assertTrue(isAllowedNavigationScheme("HTTPS"))
        assertFalse(isAllowedNavigationScheme("intent"))
        assertFalse(isAllowedNavigationScheme("javascript"))
        assertFalse(isAllowedNavigationScheme(null))

        assertEquals(
            "https://accounts.google.com/ServiceLogin",
            sanitizeUrlForLog("https://accounts.google.com/ServiceLogin?ltmpl=music&continue=secret_token"),
        )
        assertEquals("intent://music.youtube.com/", sanitizeUrlForLog("intent://music.youtube.com/#Intent;end"))
        assertEquals("tel", sanitizeUrlForLog("tel:1234567890"))

        val fallback = "Generic failure"
        assertTrue(
            formatYouTubeSignInError(YouTubeFailure("denied", "403"), fallback).contains("403"),
        )
        assertTrue(
            formatYouTubeSignInError(YouTubeFailure("rate limited", "429"), fallback).contains("429"),
        )
        assertEquals(
            "Incomplete session",
            formatYouTubeSignInError(YouTubeAuthRequired("Incomplete session"), fallback),
        )
        assertTrue(
            formatYouTubeSignInError(IOException("timeout"), fallback).contains("Network"),
        )
        assertEquals(
            fallback,
            formatYouTubeSignInError(IllegalStateException("unexpected"), fallback),
        )
        assertTrue(
            formatWebViewHttpError(403, "accounts.google.com").contains("403"),
        )
        assertTrue(
            formatWebViewLoadError(-2, "ERR_NAME_NOT_RESOLVED", "music.youtube.com").contains("ERR_NAME_NOT_RESOLVED"),
        )
    }

    @Test
    fun nativeAccountPickerStrategyChoosesCredentialManagerOnlyWhenConfigured() {
        assertNull(normalizeGoogleWebClientId(null))
        assertNull(normalizeGoogleWebClientId("   "))
        assertNull(normalizeGoogleWebClientId("YOUR_WEB_CLIENT_ID.apps.googleusercontent.com"))
        assertEquals(
            "123456-abc.apps.googleusercontent.com",
            normalizeGoogleWebClientId(" 123456-abc.apps.googleusercontent.com "),
        )

        assertEquals(
            GooglePickerStrategy.ANDROID_ACCOUNT_CHOOSER,
            resolveGooglePickerStrategy(webClientId = "", supportsCredentialManager = true),
        )
        assertEquals(
            GooglePickerStrategy.ANDROID_ACCOUNT_CHOOSER,
            resolveGooglePickerStrategy(webClientId = "123456-abc.apps.googleusercontent.com", supportsCredentialManager = false),
        )
        assertEquals(
            GooglePickerStrategy.CREDENTIAL_MANAGER,
            resolveGooglePickerStrategy(webClientId = "123456-abc.apps.googleusercontent.com", supportsCredentialManager = true),
        )
    }

    @Test
    fun signInUrlPreHintsChosenGoogleEmailWithoutExposingPasswords() {
        val base = buildYouTubeSignInUrl(null)
        assertFalse(base.contains("login_hint="))
        val hinted = buildYouTubeSignInUrl("listener+music@gmail.com")
        assertTrue(hinted.contains("login_hint=listener%2Bmusic%40gmail.com"))
        assertTrue(hinted.contains("Email=listener%2Bmusic%40gmail.com"))
    }

    @Test
    fun credentialAndSystemChooserFailuresAndResultsHandleAllCasesCleanly() {
        val noAccountsMsg = "No accounts"
        val genericMsg = "Picker failed"

        assertEquals(
            CredentialFailureOutcome.Cancelled,
            classifyCredentialFailure(GetCredentialCancellationException("dismissed"), noAccountsMsg, genericMsg),
        )
        assertTrue(
            classifyCredentialFailure(GetCredentialProviderConfigurationException("missing"), noAccountsMsg, genericMsg)
                is CredentialFailureOutcome.FallbackToSystemChooser,
        )
        assertTrue(
            classifyCredentialFailure(GetCredentialUnsupportedException("unsupported"), noAccountsMsg, genericMsg)
                is CredentialFailureOutcome.FallbackToSystemChooser,
        )
        assertEquals(
            CredentialFailureOutcome.ShowError(noAccountsMsg),
            classifyCredentialFailure(NoCredentialException("empty"), noAccountsMsg, genericMsg),
        )
        assertEquals(
            CredentialFailureOutcome.ShowError("Play services error"),
            classifyCredentialFailure(
                GetCredentialCustomException("com.example.TYPE", "Play services error"),
                noAccountsMsg,
                genericMsg,
            ),
        )

        assertNull(parseAccountChooserResult(Activity.RESULT_CANCELED, "user@gmail.com", "com.google"))
        assertNull(parseAccountChooserResult(Activity.RESULT_OK, "  ", "com.google"))
        assertNull(parseAccountChooserResult(Activity.RESULT_OK, "user@other.com", "com.other"))
        val picked = parseAccountChooserResult(Activity.RESULT_OK, " user@gmail.com ", "com.google")
        assertEquals("user@gmail.com", picked?.email)
        assertFalse(picked?.fromCredentialManager ?: true)
    }

    @Test
    fun startupAuthScreenRoutesBasedOnSpotifyGoogleYouTubeAndGuestSessions() {
        // Neither provider signed in and not guest -> show first-launch provider screen
        assertTrue(shouldShowStartupAuthScreen(spotifyEnabled = false, hasYouTubeSession = false, guest = false, spotifySignInRequested = false, hasGoogleAccount = false))
        // Any provider signed in or guest mode active -> skip login hub
        assertFalse(shouldShowStartupAuthScreen(spotifyEnabled = true, hasYouTubeSession = false, guest = false, spotifySignInRequested = false, hasGoogleAccount = false))
        assertFalse(shouldShowStartupAuthScreen(spotifyEnabled = false, hasYouTubeSession = true, guest = false, spotifySignInRequested = false, hasGoogleAccount = false))
        assertFalse(shouldShowStartupAuthScreen(spotifyEnabled = false, hasYouTubeSession = false, guest = false, spotifySignInRequested = false, hasGoogleAccount = true))
        assertFalse(shouldShowStartupAuthScreen(spotifyEnabled = false, hasYouTubeSession = false, guest = true, spotifySignInRequested = false, hasGoogleAccount = false))
        // Explicit Settings "Sign in to Spotify" request opens Spotify auth even when Google or YouTube Music is active
        assertTrue(shouldShowStartupAuthScreen(spotifyEnabled = false, hasYouTubeSession = false, guest = false, spotifySignInRequested = true, hasGoogleAccount = true))
        // Once Spotify connects, do not show auth gate even if flag hadn't cleared yet
        assertFalse(shouldShowStartupAuthScreen(spotifyEnabled = true, hasYouTubeSession = true, guest = false, spotifySignInRequested = true, hasGoogleAccount = true))
    }
}
