package fr.spotifeur.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import fr.spotifeur.data.preferences.AppSettings
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class VisualizerIntegrationTest {

    @Test fun visualizerSettingsSerializationAndBackwardCompatibility() {
        val defaults = AppSettings()
        assertFalse(defaults.visualizerEnabled)
        assertEquals(AppSettings.VISUALIZER_STYLE_SPECTRUM, defaults.visualizerStyle)
        assertEquals(AppSettings.VISUALIZER_ACCENT_VIOLET, defaults.visualizerAccent)

        val styles = listOf(
            AppSettings.VISUALIZER_STYLE_SPECTRUM,
            AppSettings.VISUALIZER_STYLE_WAVEFORM,
            AppSettings.VISUALIZER_STYLE_CIRCULAR,
            AppSettings.VISUALIZER_STYLE_PARTICLES,
        )
        val accents = listOf(
            AppSettings.VISUALIZER_ACCENT_VIOLET,
            AppSettings.VISUALIZER_ACCENT_ALBUM_ART,
            AppSettings.VISUALIZER_ACCENT_CYAN,
            AppSettings.VISUALIZER_ACCENT_ROSE,
        )
        for (style in styles) {
            for (accent in accents) {
                val custom = defaults.copy(
                    visualizerEnabled = true,
                    visualizerStyle = style,
                    visualizerAccent = accent,
                )
                assertEquals(custom, AppSettings.fromJson(custom.toJson()))
            }
        }

        // Legacy JSON missing new visualizer fields stays valid and defaults safely.
        val legacy = AppSettings.fromJson(JSONObject().put("audioNormalization", true))
        assertTrue(legacy.audioNormalization)
        assertFalse(legacy.visualizerEnabled)
        assertEquals(AppSettings.VISUALIZER_STYLE_SPECTRUM, legacy.visualizerStyle)
        assertEquals(AppSettings.VISUALIZER_ACCENT_VIOLET, legacy.visualizerAccent)

        // Unknown values sanitize back to Spectrum + Violet.
        val corrupt = AppSettings.fromJson(
            JSONObject()
                .put("visualizerEnabled", true)
                .put("visualizerStyle", "unknown_style")
                .put("visualizerAccent", "unknown_accent"),
        )
        assertTrue(corrupt.visualizerEnabled)
        assertEquals(AppSettings.VISUALIZER_STYLE_SPECTRUM, corrupt.visualizerStyle)
        assertEquals(AppSettings.VISUALIZER_ACCENT_VIOLET, corrupt.visualizerAccent)
    }

    @Test fun subscriberLifecycleTracksCountIdempotentlyAndClearsOnZero() {
        val runtime = VisualizerRuntime()
        runtime.setEnabled(true)
        assertEquals(0, runtime.subscriberCount.value)
        assertFalse(runtime.shouldCapture())

        val sub1 = runtime.subscribe()
        val sub2 = runtime.subscribe()
        assertEquals(2, runtime.subscriberCount.value)
        assertTrue(runtime.shouldCapture())

        val processor = VisualizerAudioProcessor(runtime)
        processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
        processor.flush(StreamMetadata.DEFAULT)
        val buffer = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until 1024) buffer.putFloat(sin(2.0 * PI * 440.0 * i / 48_000.0).toFloat())
        buffer.flip()
        processor.queueInput(buffer)

        val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
        val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
        assertTrue(runtime.sample(bands, waveform))
        assertTrue(bands.max() > 0f)

        // Idempotent close on sub1 keeps sub2 active.
        sub1.close()
        sub1.close()
        assertEquals(1, runtime.subscriberCount.value)
        assertTrue(runtime.shouldCapture())

        // Closing the final subscriber stops capture and clears stale snapshots.
        sub2.close()
        assertEquals(0, runtime.subscriberCount.value)
        assertFalse(runtime.shouldCapture())
        runtime.readSnapshot(bands, waveform)
        assertTrue(bands.all { it == 0f })
        assertTrue(waveform.all { it == 0f })
    }

    @Test fun trackChangePauseSeekAndCastClearStaleAudioData() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 0.5f)
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            processor.flush(StreamMetadata.DEFAULT)

            fun pushSine() {
                val pcm = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until 1024) {
                    val sample = (sin(2.0 * PI * 880.0 * i / 48_000.0) * 24_000.0).toInt().toShort()
                    pcm.putShort(sample).putShort(sample)
                }
                pcm.flip()
                processor.queueInput(pcm)
                processor.getOutput()
            }

            pushSine()
            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            assertTrue(waveform.any { it != 0f })

            // Pausing immediately clears raw waveform so stale samples are never exposed.
            runtime.setPaused(true)
            runtime.readSnapshot(bands, waveform)
            assertTrue(waveform.all { it == 0f })
            runtime.setPaused(false)

            // Track change clears both waveform and bands immediately.
            pushSine()
            assertTrue(runtime.sample(bands, waveform))
            assertTrue(bands.max() > 0f)
            runtime.onTrackChanged()
            runtime.readSnapshot(bands, waveform)
            assertTrue(bands.all { it == 0f })
            assertTrue(waveform.all { it == 0f })

            // Chromecast makes the local visualizer idle even if enabled and subscribed.
            pushSine()
            assertTrue(runtime.sample(bands, waveform))
            assertTrue(bands.max() > 0f)
            runtime.setCastActive(true)
            assertFalse(runtime.shouldCapture())
            assertFalse(runtime.sample(bands, waveform))
            assertTrue(bands.all { it == 0f })
            assertTrue(waveform.all { it == 0f })
            runtime.setCastActive(false)
            assertTrue(runtime.shouldCapture())
        }
    }

    @Test fun audioProcessorChainWithSignalProbePreservesOutputBytesAndCaptures() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 1.0f)
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val probe = SignalProbe()
            val visualizer = VisualizerAudioProcessor(runtime)
            val format = AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)

            probe.configure(format)
            visualizer.configure(format)
            probe.flush(StreamMetadata.DEFAULT)
            visualizer.flush(StreamMetadata.DEFAULT)

            val input = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until 1024) {
                val sample = (sin(2.0 * PI * 1_000.0 * i / 48_000.0) * 20_000.0).toInt().toShort()
                input.putShort(sample).putShort(sample)
            }
            input.flip()
            val expectedBytes = ByteArray(input.remaining())
            input.duplicate().get(expectedBytes)

            val beforeSignalBuffers = PlaybackDiagnostics.nonSilentBuffers.get()
            probe.queueInput(input)
            val probeOutput = probe.getOutput()
            visualizer.queueInput(probeOutput)
            val finalOutput = visualizer.getOutput()

            val actualBytes = ByteArray(finalOutput.remaining())
            finalOutput.get(actualBytes)
            assertArrayEquals(expectedBytes, actualBytes)
            assertTrue(PlaybackDiagnostics.nonSilentBuffers.get() > beforeSignalBuffers)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            assertTrue(bands.max() > 0.5f)
            assertTrue(waveform.any { it != 0f })
        }
    }
}
