package fr.spotifeur.data.auth

import fr.spotifeur.data.youtube.YouTubeAccountInfo

/** Supported music service authentication domains in SRIFYY. */
internal enum class AuthProvider {
    SPOTIFY,
    YOUTUBE_MUSIC,
}

/**
 * Normalized connection lifecycle for an authentication boundary.
 *
 * Google Identity (OIDC ID token) and YouTube Music (`music.youtube.com` web cookies) are tracked
 * separately because proving Google identity does not create a YouTube Music playback session.
 */
internal sealed interface ProviderAuthStatus {
    data object Disconnected : ProviderAuthStatus
    data object Connecting : ProviderAuthStatus
    data class Connected(val label: String? = null) : ProviderAuthStatus
    data class Expired(val label: String? = null) : ProviderAuthStatus
    data class Error(val message: String) : ProviderAuthStatus

    val isConnected: Boolean
        get() = this is Connected
}

/** Consolidated immutable authentication snapshot observed across account coordinators and UI. */
internal data class AuthSnapshot(
    val spotify: ProviderAuthStatus = ProviderAuthStatus.Disconnected,
    val googleIdentity: ProviderAuthStatus = ProviderAuthStatus.Disconnected,
    val youTubeMusic: ProviderAuthStatus = ProviderAuthStatus.Disconnected,
    val guestMode: Boolean = false,
) {
    val hasSpotify: Boolean
        get() = spotify.isConnected

    val hasYouTubeMusic: Boolean
        get() = youTubeMusic.isConnected

    val hasAnyMusicSession: Boolean
        get() = hasSpotify || hasYouTubeMusic

    val isGoogleIdentityExpired: Boolean
        get() = googleIdentity is ProviderAuthStatus.Expired

    /** True when Google identity succeeded or expired, yet YouTube Music cookies are not active. */
    val needsYouTubeWebSession: Boolean
        get() = (googleIdentity is ProviderAuthStatus.Connected || googleIdentity is ProviderAuthStatus.Expired) &&
            youTubeMusic !is ProviderAuthStatus.Connected
}

internal fun resolveSpotifyStatus(
    spotifyEnabled: Boolean,
    working: Boolean,
    error: String?,
): ProviderAuthStatus = when {
    spotifyEnabled -> ProviderAuthStatus.Connected()
    working -> ProviderAuthStatus.Connecting
    !error.isNullOrBlank() -> ProviderAuthStatus.Error(error)
    else -> ProviderAuthStatus.Disconnected
}

internal fun resolveGoogleIdentityStatus(
    session: GoogleAccountSession?,
    nowEpochSec: Long = System.currentTimeMillis() / 1000L,
): ProviderAuthStatus = when {
    session == null -> ProviderAuthStatus.Disconnected
    session.isCredentialExpired(nowEpochSec) -> ProviderAuthStatus.Expired(session.preferredLabel)
    else -> ProviderAuthStatus.Connected(session.preferredLabel)
}

internal fun resolveYouTubeMusicStatus(
    info: YouTubeAccountInfo?,
    loading: Boolean = false,
): ProviderAuthStatus = when {
    info != null -> ProviderAuthStatus.Connected(info.handle.ifBlank { info.name })
    loading -> ProviderAuthStatus.Connecting
    else -> ProviderAuthStatus.Disconnected
}

/**
 * Selects the Credential Manager request mode for Google sign-in.
 *
 * Explicit account switches and reconnects when a YouTube Music session is already active force
 * [GoogleSignInMode.SWITCH_ACCOUNT] so Android always opens the full account picker instead of
 * silently re-selecting the previously authorized Google account.
 */
internal fun resolveGooglePickerMode(
    isSwitchingAccount: Boolean,
    hasActiveYouTubeSession: Boolean,
): GoogleSignInMode = if (isSwitchingAccount || hasActiveYouTubeSession) {
    GoogleSignInMode.SWITCH_ACCOUNT
} else {
    GoogleSignInMode.DEFAULT
}

/**
 * Returns true if a first-time Google sign-in flow should clear an unlinked [GoogleAccountSession]
 * when the user cancels before finishing YouTube Music web authorization.
 */
internal fun shouldClearUnlinkedGoogleIdentityOnCancel(
    hadExistingYouTubeSession: Boolean,
    isYouTubeCurrentlySignedIn: Boolean,
): Boolean = !hadExistingYouTubeSession && !isYouTubeCurrentlySignedIn
