package fr.spotifeur.presentation.components

import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.PlaylistKind
import fr.spotifeur.presentation.navigation.decodeRouteArg
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistCreationFixTest {
    @Test
    fun spotifyCreationChoiceRequiresNativeRuntimeAndPrefersYouTubeForYouTubeSeed() {
        val noNativeChoices = availablePlaylistDestinations(signedInForCreation = false, youTubeAllowed = true)
        assertEquals(listOf(PlaylistKind.YouTubeMusic, PlaylistKind.MultiService), noNativeChoices.map { it.first })

        val ytmTrack = Music("ytm:track:abc123", "Song", "Artist", MusicKind.Track)
        assertEquals(
            PlaylistKind.YouTubeMusic,
            defaultPlaylistDestination(signedIn = true, youTubeAllowed = true, initialItem = ytmTrack),
        )
        assertEquals(
            PlaylistKind.MultiService,
            defaultPlaylistDestination(signedIn = false, youTubeAllowed = false, initialItem = null),
        )
        assertEquals(
            PlaylistKind.YouTubeMusic,
            coercePlaylistDestination(PlaylistKind.Spotify, noNativeChoices),
        )
    }

    @Test
    fun decodeRouteArgHandlesEncodedAndAlreadyDecodedPercentStringsSafely() {
        assertEquals("local:playlist:1234-5678", decodeRouteArg("local%3Aplaylist%3A1234-5678"))
        assertEquals("playlist%with%raw", decodeRouteArg("playlist%with%raw"))
        assertEquals("", decodeRouteArg(""))
    }
}
