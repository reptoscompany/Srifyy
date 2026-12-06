package fr.spotifeur.data.auth

import fr.spotifeur.data.youtube.YouTubeAccountInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthArchitectureTest {

    @Test
    fun googleIdentityAndYouTubeMusicSessionRemainDistinctDomains() {
        val googleSession = GoogleAccountSession(
            subject = "sub-123",
            email = "listener@gmail.com",
            displayName = "Listener",
            idToken = "header.payload.sig",
            issuedAtEpochSec = 100L,
            expiresAtEpochSec = 3700L,
        )
        val snapshot = AuthSnapshot(
            spotify = ProviderAuthStatus.Disconnected,
            googleIdentity = resolveGoogleIdentityStatus(googleSession, nowEpochSec = 500L),
            youTubeMusic = resolveYouTubeMusicStatus(info = null, loading = false),
        )

        assertTrue(snapshot.googleIdentity.isConnected)
        assertFalse(snapshot.hasYouTubeMusic)
        assertFalse(snapshot.hasAnyMusicSession)
        assertTrue(snapshot.needsYouTubeWebSession)

        val connectedYtm = snapshot.copy(
            youTubeMusic = resolveYouTubeMusicStatus(
                info = YouTubeAccountInfo(name = "Listener", handle = "@listener"),
                loading = false,
            ),
        )
        assertTrue(connectedYtm.hasYouTubeMusic)
        assertTrue(connectedYtm.hasAnyMusicSession)
        assertFalse(connectedYtm.needsYouTubeWebSession)
    }

    @Test
    fun expiredGoogleIdTokenIsFlaggedWithoutDroppingYouTubeSession() {
        val expiredSession = GoogleAccountSession(
            subject = "sub-123",
            email = "listener@gmail.com",
            idToken = "header.payload.sig",
            issuedAtEpochSec = 100L,
            expiresAtEpochSec = 500L,
        )
        val snapshot = AuthSnapshot(
            googleIdentity = resolveGoogleIdentityStatus(expiredSession, nowEpochSec = 500L),
            youTubeMusic = resolveYouTubeMusicStatus(YouTubeAccountInfo(name = "Listener")),
        )

        assertTrue(snapshot.isGoogleIdentityExpired)
        assertEquals(ProviderAuthStatus.Expired("listener@gmail.com"), snapshot.googleIdentity)
        assertTrue(snapshot.hasYouTubeMusic)
        assertFalse(snapshot.needsYouTubeWebSession)
    }

    @Test
    fun spotifyStatusMapsConnectingConnectedAndErrors() {
        assertEquals(
            ProviderAuthStatus.Disconnected,
            resolveSpotifyStatus(spotifyEnabled = false, working = false, error = null),
        )
        assertEquals(
            ProviderAuthStatus.Connecting,
            resolveSpotifyStatus(spotifyEnabled = false, working = true, error = "ignored while busy"),
        )
        assertEquals(
            ProviderAuthStatus.Error("Invalid code"),
            resolveSpotifyStatus(spotifyEnabled = false, working = false, error = "Invalid code"),
        )
        assertEquals(
            ProviderAuthStatus.Connected(),
            resolveSpotifyStatus(spotifyEnabled = true, working = false, error = null),
        )
    }

    @Test
    fun accountSwitchingAlwaysForcesExplicitGoogleAccountPicker() {
        assertEquals(
            GoogleSignInMode.DEFAULT,
            resolveGooglePickerMode(isSwitchingAccount = false, hasActiveYouTubeSession = false),
        )
        assertEquals(
            GoogleSignInMode.SWITCH_ACCOUNT,
            resolveGooglePickerMode(isSwitchingAccount = true, hasActiveYouTubeSession = false),
        )
        assertEquals(
            GoogleSignInMode.SWITCH_ACCOUNT,
            resolveGooglePickerMode(isSwitchingAccount = false, hasActiveYouTubeSession = true),
        )
        assertEquals(
            GoogleSignInMode.SWITCH_ACCOUNT,
            resolveGooglePickerMode(isSwitchingAccount = true, hasActiveYouTubeSession = true),
        )
    }

    @Test
    fun cancellingFirstTimeYouTubeAuthReconcilesUnlinkedGoogleIdentity() {
        assertTrue(
            shouldClearUnlinkedGoogleIdentityOnCancel(
                hadExistingYouTubeSession = false,
                isYouTubeCurrentlySignedIn = false,
            ),
        )
        assertFalse(
            shouldClearUnlinkedGoogleIdentityOnCancel(
                hadExistingYouTubeSession = true,
                isYouTubeCurrentlySignedIn = true,
            ),
        )
        assertFalse(
            shouldClearUnlinkedGoogleIdentityOnCancel(
                hadExistingYouTubeSession = false,
                isYouTubeCurrentlySignedIn = true,
            ),
        )
    }
}
