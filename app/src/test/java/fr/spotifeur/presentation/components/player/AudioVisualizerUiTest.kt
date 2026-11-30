package fr.spotifeur.presentation.components.player

import androidx.compose.ui.graphics.Color
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import fr.spotifeur.data.preferences.AppSettings
import fr.spotifeur.playback.VisualizerAudioProcessor
import fr.spotifeur.playback.VisualizerRuntime
import fr.spotifeur.ui.glass.GlassTokens
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class AudioVisualizerUiTest {

    @Test fun styleAndAccentSelectionPersistAndSynchronizeAcrossSettingsJson() {
        val initial = AppSettings()
        assertFalse(initial.visualizerEnabled)
        assertEquals(AppSettings.VISUALIZER_STYLE_SPECTRUM, initial.visualizerStyle)
        assertEquals(AppSettings.VISUALIZER_ACCENT_VIOLET, initial.visualizerAccent)

        // Simulate selecting styles from the full-player pill row and accents from Settings.
        var current = initial.copy(visualizerEnabled = true)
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
                current = current.copy(visualizerStyle = style, visualizerAccent = accent)
                val restored = AppSettings.fromJson(JSONObject(current.toJson().toString()))
                assertEquals(true, restored.visualizerEnabled)
                assertEquals(style, restored.visualizerStyle)
                assertEquals(accent, restored.visualizerAccent)
            }
        }
    }

    @Test fun resolvesAllFourAccentPalettesIncludingAlbumArtFallback() {
        val customPrimary = Color(0xFFE65100)
        val customSecondary = Color(0xFF00897B)

        val violet = resolveVisualizerPalette(AppSettings.VISUALIZER_ACCENT_VIOLET, customPrimary, customSecondary)
        assertEquals(GlassTokens.VioletAccent, violet.primary)
        assertEquals(GlassTokens.VioletGlow, violet.glow)

        val cyan = resolveVisualizerPalette(AppSettings.VISUALIZER_ACCENT_CYAN, customPrimary, customSecondary)
        val rose = resolveVisualizerPalette(AppSettings.VISUALIZER_ACCENT_ROSE, customPrimary, customSecondary)
        assertNotEquals(violet.primary, cyan.primary)
        assertNotEquals(cyan.primary, rose.primary)

        val albumArt = resolveVisualizerPalette(AppSettings.VISUALIZER_ACCENT_ALBUM_ART, customPrimary, customSecondary)
        assertNotEquals(GlassTokens.VioletAccent, albumArt.primary)

        // Unspecified or transparent artwork colors fall back safely to Midnight Glass violet.
        val albumArtFallback = resolveVisualizerPalette(
            AppSettings.VISUALIZER_ACCENT_ALBUM_ART,
            Color.Unspecified,
            Color.Transparent,
        )
        assertNotEquals(Color.Transparent, albumArtFallback.primary)
        assertNotEquals(Color.Unspecified, albumArtFallback.glow)
    }

    @Test fun activationGateDisablesVisualizerWhenDisabledCollapsedBackgroundLyricsOrCast() {
        assertTrue(
            shouldActivateVisualizer(
                enabled = true,
                allowRealtimeUpdates = true,
                expansionFraction = 1f,
                lifecycleStarted = true,
                showLyricsSheet = false,
                isCastActive = false,
            )
        )
        assertFalse(
            shouldActivateVisualizer(
                enabled = false,
                allowRealtimeUpdates = true,
                expansionFraction = 1f,
                lifecycleStarted = true,
                showLyricsSheet = false,
                isCastActive = false,
            )
        )
        assertFalse(
            shouldActivateVisualizer(
                enabled = true,
                allowRealtimeUpdates = false,
                expansionFraction = 1f,
                lifecycleStarted = true,
                showLyricsSheet = false,
                isCastActive = false,
            )
        )
        assertFalse(
            shouldActivateVisualizer(
                enabled = true,
                allowRealtimeUpdates = true,
                expansionFraction = 0.05f,
                lifecycleStarted = true,
                showLyricsSheet = false,
                isCastActive = false,
            )
        )
        assertFalse(
            shouldActivateVisualizer(
                enabled = true,
                allowRealtimeUpdates = true,
                expansionFraction = 1f,
                lifecycleStarted = false,
                showLyricsSheet = false,
                isCastActive = false,
            )
        )
        assertFalse(
            shouldActivateVisualizer(
                enabled = true,
                allowRealtimeUpdates = true,
                expansionFraction = 1f,
                lifecycleStarted = true,
                showLyricsSheet = true,
                isCastActive = false,
            )
        )
        assertFalse(
            shouldActivateVisualizer(
                enabled = true,
                allowRealtimeUpdates = true,
                expansionFraction = 1f,
                lifecycleStarted = true,
                showLyricsSheet = false,
                isCastActive = true,
            )
        )
    }

    @Test fun stepsAllFourStylesSafelyAndDecaysOnPauseCastAndDisable() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 0.5f)
        runtime.setEnabled(true)
        val sub = runtime.subscribe()
        val processor = VisualizerAudioProcessor(runtime)
        processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
        processor.flush(StreamMetadata.DEFAULT)

        fun feedTone(freqHz: Double = 600.0) {
            val buf = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until 1024) {
                buf.putFloat(sin(2.0 * PI * freqHz * i / 48_000.0).toFloat() * 0.9f)
            }
            buf.flip()
            processor.queueInput(buf)
            processor.getOutput()
        }

        val state = VisualizerCanvasState()
        val styles = listOf(
            AppSettings.VISUALIZER_STYLE_SPECTRUM,
            AppSettings.VISUALIZER_STYLE_WAVEFORM,
            AppSettings.VISUALIZER_STYLE_CIRCULAR,
            AppSettings.VISUALIZER_STYLE_PARTICLES,
        )

        for (style in styles) {
            feedTone(750.0)
            val tickBefore = state.frameTick
            val active = state.stepFrame(
                runtime = runtime,
                style = style,
                isPlaying = true,
                isCastActive = false,
                reducedMotion = false,
                dtSeconds = 1f / 60f,
            )
            assertTrue(active)
            assertEquals(tickBefore + 1, state.frameTick)
            assertTrue(state.displayBands.all { it.isFinite() && it in 0f..1f })
            assertTrue(state.displayBands.max() > 0.2f)
            if (style == AppSettings.VISUALIZER_STYLE_WAVEFORM) {
                assertTrue(state.smoothedWave.any { it != 0f })
                assertTrue(state.smoothedWave.all { it.isFinite() && it in -1f..1f })
            }
            if (style == AppSettings.VISUALIZER_STYLE_PARTICLES) {
                assertTrue(state.particleX.all { it.isFinite() && it in 0f..1f })
                assertTrue(state.particleY.all { it.isFinite() && it in 0f..1f })
                assertTrue(state.particleAlpha.all { it.isFinite() && it in 0f..1f })
            }
        }

        // Pausing decays energy cleanly toward zero without leaving stale peaks.
        repeat(40) {
            state.stepFrame(
                runtime = runtime,
                style = AppSettings.VISUALIZER_STYLE_SPECTRUM,
                isPlaying = false,
                isCastActive = false,
                reducedMotion = false,
                dtSeconds = 1f / 30f,
            )
        }
        assertTrue(state.displayBands.all { it == 0f })
        assertEquals(0f, state.energyLevel, 0.0001f)

        // Cast activation forces decay/idle even when samples were queued before.
        feedTone(440.0)
        assertTrue(
            state.stepFrame(
                runtime = runtime,
                style = AppSettings.VISUALIZER_STYLE_CIRCULAR,
                isPlaying = true,
                isCastActive = false,
                reducedMotion = false,
                dtSeconds = 1f / 60f,
            )
        )
        repeat(40) {
            state.stepFrame(
                runtime = runtime,
                style = AppSettings.VISUALIZER_STYLE_CIRCULAR,
                isPlaying = true,
                isCastActive = true,
                reducedMotion = false,
                dtSeconds = 1f / 30f,
            )
        }
        assertTrue(state.displayBands.all { it == 0f })

        // Disabling resets cleanly.
        runtime.setEnabled(false)
        state.resetImmediate()
        assertTrue(state.displayBands.all { it == 0f })
        assertTrue(state.smoothedWave.all { it == 0f })
        sub.close()
    }

    @Test fun reducedMotionDampsMotionAndFreezesCircularRotationAndParticleDrift() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 0.5f)
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
            processor.flush(StreamMetadata.DEFAULT)

            val buf = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until 1024) buf.putFloat(sin(2.0 * PI * 500.0 * i / 48_000.0).toFloat())
            buf.flip()
            processor.queueInput(buf)

            val state = VisualizerCanvasState()
            val initialX = state.particleX.copyOf()
            val initialY = state.particleY.copyOf()

            // Circular style in reduced motion keeps rotationPhaseRad fixed at 0.
            state.stepFrame(
                runtime = runtime,
                style = AppSettings.VISUALIZER_STYLE_CIRCULAR,
                isPlaying = true,
                isCastActive = false,
                reducedMotion = true,
                dtSeconds = 0.05f,
            )
            assertEquals(0f, state.rotationPhaseRad, 0.0001f)

            // Particles style in reduced motion modulates alpha/energy without drifting positions.
            buf.rewind()
            processor.queueInput(buf)
            state.stepFrame(
                runtime = runtime,
                style = AppSettings.VISUALIZER_STYLE_PARTICLES,
                isPlaying = true,
                isCastActive = false,
                reducedMotion = true,
                dtSeconds = 0.05f,
            )
            for (i in initialX.indices) {
                assertEquals(initialX[i], state.particleX[i], 0.0001f)
                assertEquals(initialY[i], state.particleY[i], 0.0001f)
            }
        }
    }

    @Test fun precomputedCircularAnglesAndSinLutMatchExactTrigonometry() {
        val baseAngle = 0.63f
        val cosB = kotlin.math.cos(baseAngle.toDouble()).toFloat()
        val sinB = kotlin.math.sin(baseAngle.toDouble()).toFloat()
        for (i in 0 until VisualizerRuntime.BAND_COUNT) {
            val expectedCos = kotlin.math.cos(baseAngle + (i.toDouble() / VisualizerRuntime.BAND_COUNT) * 2.0 * PI).toFloat()
            val expectedSin = kotlin.math.sin(baseAngle + (i.toDouble() / VisualizerRuntime.BAND_COUNT) * 2.0 * PI).toFloat()
            val rotCos = cosB * VisualizerCanvasState.CIRCULAR_UNIT_COS[i] - sinB * VisualizerCanvasState.CIRCULAR_UNIT_SIN[i]
            val rotSin = sinB * VisualizerCanvasState.CIRCULAR_UNIT_COS[i] + cosB * VisualizerCanvasState.CIRCULAR_UNIT_SIN[i]
            assertEquals(expectedCos, rotCos, 0.0001f)
            assertEquals(expectedSin, rotSin, 0.0001f)
        }
        assertEquals(0f, VisualizerCanvasState.SIN_LUT[0], 0.0001f)
        assertEquals(1f, VisualizerCanvasState.SIN_LUT[64], 0.0001f)
        assertEquals(-1f, VisualizerCanvasState.SIN_LUT[192], 0.0001f)
    }

    @Test fun particlesThrottlesFftResamplingWhilePreservingSmooth60FpsMotion() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 0.5f)
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
            processor.flush(StreamMetadata.DEFAULT)

            fun pushSamples(amplitude: Float) {
                val buf = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until 1024) {
                    buf.putFloat(sin(2.0 * PI * 300.0 * i / 48_000.0).toFloat() * amplitude)
                }
                buf.flip()
                processor.queueInput(buf)
                processor.getOutput()
            }

            val state = VisualizerCanvasState()
            pushSamples(0.8f)

            // Frame 0 resamples FFT immediately.
            assertTrue(
                state.stepFrame(
                    runtime = runtime,
                    style = AppSettings.VISUALIZER_STYLE_PARTICLES,
                    isPlaying = true,
                    isCastActive = false,
                    reducedMotion = false,
                    dtSeconds = 1f / 60f,
                    frameTimeNanos = 1_000_000_000L,
                )
            )
            val bandsAfterFirst = state.bands.copyOf()
            val yAfterFirst = state.particleY[0]

            // Intermediate 16ms frame does not re-run FFT (even if PCM changed) yet smoothly advances particles.
            processor.flush(StreamMetadata.DEFAULT)
            assertTrue(
                state.stepFrame(
                    runtime = runtime,
                    style = AppSettings.VISUALIZER_STYLE_PARTICLES,
                    isPlaying = true,
                    isCastActive = false,
                    reducedMotion = false,
                    dtSeconds = 1f / 60f,
                    frameTimeNanos = 1_016_000_000L,
                )
            )
            assertEquals(bandsAfterFirst.toList(), state.bands.toList())
            assertNotEquals(yAfterFirst, state.particleY[0], 0.00001f)

            // After PARTICLES_SAMPLE_INTERVAL_NS, FFT resamples new PCM cleanly.
            pushSamples(0.95f)
            assertTrue(
                state.stepFrame(
                    runtime = runtime,
                    style = AppSettings.VISUALIZER_STYLE_PARTICLES,
                    isPlaying = true,
                    isCastActive = false,
                    reducedMotion = false,
                    dtSeconds = 1f / 60f,
                    frameTimeNanos = 1_000_000_000L + VisualizerCanvasState.PARTICLES_SAMPLE_INTERVAL_NS + 1_000_000L,
                )
            )
            assertTrue(state.displayBands.max() > 0.2f)
        }
    }
}
