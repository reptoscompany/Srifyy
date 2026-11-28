package fr.spotifeur.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PlaybackSilenceFixTest {
    @Test
    fun spotifyTracksRouteToYouTubeWhenNativeRuntimeUnavailable() {
        assertTrue(YouTubeUris.shouldRouteSpotifyTrackToYouTube(spotifySignedIn = true, nativeAudioAvailable = false))
        assertFalse(YouTubeUris.shouldRouteSpotifyTrackToYouTube(spotifySignedIn = true, nativeAudioAvailable = true))
        assertTrue(YouTubeUris.shouldRouteSpotifyTrackToYouTube(spotifySignedIn = false, nativeAudioAvailable = true))
    }

    @Test
    fun trackLoudnessLinearHandlesNonFiniteInputsSafely() {
        assertEquals(1f, TrackLoudness.linear(Float.NaN), 0f)
        assertEquals(1f, TrackLoudness.linear(Float.NEGATIVE_INFINITY), 0f)
        assertEquals(1f, TrackLoudness.linear(Float.POSITIVE_INFINITY), 0f)
        assertEquals(0.501f, TrackLoudness.linear(-6f), 0.002f)
    }

    @Test
    fun signalProbeDetectsSustainedDigitalSilenceAndResetsOnRealAudio() {
        var alerts = 0
        var lastSilentMs = 0L
        val probe = SignalProbe { ms ->
            alerts++
            lastSilentMs = ms
        }
        val configured = probe.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_16BIT, configured.encoding)
        probe.flush()

        fun pcm16Buffer(frames: Int, sampleValue: Short): ByteBuffer =
            ByteBuffer.allocateDirect(frames * 2 * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
                repeat(frames * 2) { putShort(sampleValue) }
                flip()
            }

        // Simulate 4s of real lead-in audio: must not trigger silence alert.
        probe.queueInput(pcm16Buffer(44_100 * 4, 1500))
        assertEquals(0, alerts)

        // Simulate 9s of zero PCM (e.g. broken Widevine / silent output after clear lead-in).
        repeat(9) {
            probe.queueInput(pcm16Buffer(44_100, 0))
        }
        assertEquals(1, alerts)
        assertTrue(lastSilentMs >= SignalProbe.SUSTAINED_SILENCE_MS)

        // Real audio resets silence tracking so another sustained failure is reported again.
        probe.queueInput(pcm16Buffer(4_410, 900))
        repeat(9) {
            probe.queueInput(pcm16Buffer(44_100, 0))
        }
        assertEquals(2, alerts)
    }

    @Test
    fun signalProbeSupportsFloatPcmSamples() {
        val activeFloat = ByteBuffer.allocateDirect(16).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(0.25f).putFloat(-0.25f).putFloat(0f).putFloat(0f).apply { flip() }
        val silentFloat = ByteBuffer.allocateDirect(16).order(ByteOrder.LITTLE_ENDIAN)
            .putFloat(0f).putFloat(0f).putFloat(0f).putFloat(0f).apply { flip() }

        assertTrue(SignalProbe.hasNonSilentSignal(activeFloat, C.ENCODING_PCM_FLOAT))
        assertFalse(SignalProbe.hasNonSilentSignal(silentFloat.duplicate().order(ByteOrder.LITTLE_ENDIAN), C.ENCODING_PCM_FLOAT))
        assertTrue(SignalProbe.isDigitalZeroPcm(silentFloat, C.ENCODING_PCM_FLOAT))
    }
}
