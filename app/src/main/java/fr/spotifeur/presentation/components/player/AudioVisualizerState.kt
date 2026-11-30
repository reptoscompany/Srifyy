package fr.spotifeur.presentation.components.player

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp as lerpColor
import fr.spotifeur.data.preferences.AppSettings
import fr.spotifeur.playback.VisualizerRuntime
import fr.spotifeur.ui.glass.GlassTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Immutable
internal data class VisualizerPalette(
    val primary: Color,
    val glow: Color,
    val highlight: Color,
    val ambientTint: Color,
)

internal fun resolveVisualizerPalette(
    accentKey: String,
    artworkPrimary: Color,
    artworkSecondary: Color,
): VisualizerPalette = when (AppSettings.sanitizeVisualizerAccent(accentKey)) {
    AppSettings.VISUALIZER_ACCENT_ALBUM_ART -> {
        val safePrimary = artworkPrimary.takeIf { it != Color.Transparent && it != Color.Unspecified }
            ?: GlassTokens.VioletAccent
        val safeSecondary = artworkSecondary.takeIf { it != Color.Transparent && it != Color.Unspecified }
            ?: safePrimary
        VisualizerPalette(
            primary = lerpColor(safePrimary, Color.White, 0.14f),
            glow = lerpColor(safeSecondary, GlassTokens.CanvasObsidian, 0.28f),
            highlight = lerpColor(safePrimary, Color.White, 0.42f),
            ambientTint = lerpColor(safePrimary, GlassTokens.AuraPrimary, 0.25f),
        )
    }
    AppSettings.VISUALIZER_ACCENT_CYAN -> VisualizerPalette(
        primary = Color(0xFF56D8EB),
        glow = Color(0xFF1B8FA8),
        highlight = Color(0xFFB4F4FF),
        ambientTint = Color(0xFF144E63),
    )
    AppSettings.VISUALIZER_ACCENT_ROSE -> VisualizerPalette(
        primary = Color(0xFFF07CA8),
        glow = Color(0xFFB33D6D),
        highlight = Color(0xFFFFC2DA),
        ambientTint = Color(0xFF591D3A),
    )
    else -> VisualizerPalette(
        primary = GlassTokens.VioletAccent,
        glow = GlassTokens.VioletGlow,
        highlight = GlassTokens.VioletHighlight,
        ambientTint = GlassTokens.AuraPrimary,
    )
}

internal fun shouldActivateVisualizer(
    enabled: Boolean,
    allowRealtimeUpdates: Boolean,
    expansionFraction: Float,
    lifecycleStarted: Boolean,
    showLyricsSheet: Boolean,
    isCastActive: Boolean,
): Boolean = enabled &&
    allowRealtimeUpdates &&
    lifecycleStarted &&
    !showLyricsSheet &&
    !isCastActive &&
    expansionFraction > 0.08f

/**
 * Preallocated, zero-recomposition frame state for the Canvas visualizer.
 *
 * All arrays and [waveformPath] are allocated once per instance; `withFrameNanos` updates them
 * in-place and increments [frameTick], which is read solely inside the Canvas draw phase.
 */
@Stable
internal class VisualizerCanvasState {
    val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
    val displayBands = FloatArray(VisualizerRuntime.BAND_COUNT)
    val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
    val smoothedWave = FloatArray(WAVEFORM_POINTS)
    val waveformPath = Path()

    val particleX = FloatArray(PARTICLE_COUNT)
    val particleY = FloatArray(PARTICLE_COUNT)
    val particleVx = FloatArray(PARTICLE_COUNT)
    val particleVy = FloatArray(PARTICLE_COUNT)
    val particleRadius = FloatArray(PARTICLE_COUNT)
    val particleAlpha = FloatArray(PARTICLE_COUNT)
    val particlePhase = FloatArray(PARTICLE_COUNT)
    val particlePhaseSpeed = FloatArray(PARTICLE_COUNT)
    val particleBandIndex = IntArray(PARTICLE_COUNT) { (it * VisualizerRuntime.BAND_COUNT) / PARTICLE_COUNT }
    val particleHighlight = BooleanArray(PARTICLE_COUNT) { it % 3 == 0 }
    val particleHasHalo = BooleanArray(PARTICLE_COUNT) { it % 2 == 0 }

    var energyLevel: Float = 0f
        private set
    var bassLevel: Float = 0f
        private set
    var rotationPhaseRad: Float = 0f
        private set

    var frameTick by mutableIntStateOf(0)
        private set

    private var lastSampleElapsedNs: Long = Long.MIN_VALUE

    init {
        resetParticles()
    }

    /**
     * Pulls a safe snapshot from [runtime] and advances visual interpolation by [dtSeconds].
     * Returns `true` while visual motion/energy remains active, or `false` once settled to idle.
     */
    fun stepFrame(
        runtime: VisualizerRuntime,
        style: String,
        isPlaying: Boolean,
        isCastActive: Boolean,
        reducedMotion: Boolean,
        dtSeconds: Float,
        frameTimeNanos: Long = Long.MIN_VALUE,
    ): Boolean {
        val safeDt = dtSeconds.coerceIn(0.001f, 0.05f)
        val cleanStyle = AppSettings.sanitizeVisualizerStyle(style)
        val needsWaveform = cleanStyle == AppSettings.VISUALIZER_STYLE_WAVEFORM

        if (!isPlaying || isCastActive || !runtime.shouldCapture()) {
            lastSampleElapsedNs = Long.MIN_VALUE
            return stepIdleDecay(reducedMotion = reducedMotion, dtSeconds = safeDt)
        }

        val minSampleIntervalNs = when {
            reducedMotion -> REDUCED_SAMPLE_INTERVAL_NS
            cleanStyle == AppSettings.VISUALIZER_STYLE_PARTICLES -> PARTICLES_SAMPLE_INTERVAL_NS
            cleanStyle == AppSettings.VISUALIZER_STYLE_CIRCULAR -> CIRCULAR_SAMPLE_INTERVAL_NS
            else -> ACTIVE_SAMPLE_INTERVAL_NS
        }
        val shouldResample = frameTimeNanos == Long.MIN_VALUE ||
            lastSampleElapsedNs == Long.MIN_VALUE ||
            (frameTimeNanos - lastSampleElapsedNs) >= minSampleIntervalNs

        if (shouldResample) {
            val sampled = runtime.sample(
                outBands = bands,
                outWaveform = if (needsWaveform) waveform else null,
            )
            if (!sampled) {
                return stepIdleDecay(reducedMotion = reducedMotion, dtSeconds = safeDt)
            }
            if (frameTimeNanos != Long.MIN_VALUE) {
                lastSampleElapsedNs = frameTimeNanos
            }
        }

        val smoothing = if (reducedMotion) 0.22f else 0.55f
        var peakSum = 0f
        var bassSum = 0f
        for (i in 0 until VisualizerRuntime.BAND_COUNT) {
            val target = bands[i].let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
            val next = displayBands[i] + (target - displayBands[i]) * smoothing
            displayBands[i] = if (next.isFinite()) next.coerceIn(0f, 1f) else 0f
            peakSum += displayBands[i]
            if (i < 6) bassSum += displayBands[i]
        }
        energyLevel = (peakSum / VisualizerRuntime.BAND_COUNT).coerceIn(0f, 1f)
        bassLevel = (bassSum / 6f).coerceIn(0f, 1f)

        if (needsWaveform) {
            updateSmoothedWaveform(reducedMotion = reducedMotion)
        }
        if (cleanStyle == AppSettings.VISUALIZER_STYLE_PARTICLES) {
            advanceParticles(safeDt, reducedMotion = reducedMotion)
        }
        if (cleanStyle == AppSettings.VISUALIZER_STYLE_CIRCULAR && !reducedMotion) {
            rotationPhaseRad = ((rotationPhaseRad + safeDt * (0.28f + energyLevel * 0.45f)) % TWO_PI)
        }

        frameTick++
        return true
    }

    fun resetImmediate() {
        bands.fill(0f)
        displayBands.fill(0f)
        waveform.fill(0f)
        smoothedWave.fill(0f)
        energyLevel = 0f
        bassLevel = 0f
        rotationPhaseRad = 0f
        lastSampleElapsedNs = Long.MIN_VALUE
        resetParticles()
        frameTick++
    }

    private fun stepIdleDecay(reducedMotion: Boolean, dtSeconds: Float): Boolean {
        val decayRate = if (reducedMotion) 0.5f else (1f - (dtSeconds * 8.5f)).coerceIn(0.65f, 0.92f)
        var maxEnergy = 0f
        for (i in 0 until VisualizerRuntime.BAND_COUNT) {
            val next = displayBands[i] * decayRate
            val clean = if (!next.isFinite() || next < IDLE_EPSILON) 0f else next
            displayBands[i] = clean
            if (clean > maxEnergy) maxEnergy = clean
        }
        for (i in 0 until WAVEFORM_POINTS) {
            val next = smoothedWave[i] * decayRate
            smoothedWave[i] = if (!next.isFinite() || abs(next) < IDLE_EPSILON) 0f else next
        }
        energyLevel = (energyLevel * decayRate).let { if (it < IDLE_EPSILON) 0f else it }
        bassLevel = (bassLevel * decayRate).let { if (it < IDLE_EPSILON) 0f else it }
        for (i in 0 until PARTICLE_COUNT) {
            particleAlpha[i] = (particleAlpha[i] * decayRate).let { if (it < 0.04f) 0.04f else it }
        }
        frameTick++
        return maxEnergy > 0f || energyLevel > 0f
    }

    private fun updateSmoothedWaveform(reducedMotion: Boolean) {
        val bucketSize = VisualizerRuntime.WAVEFORM_SIZE / WAVEFORM_POINTS
        val blend = if (reducedMotion) 0.25f else 0.48f
        for (p in 0 until WAVEFORM_POINTS) {
            val start = p * bucketSize
            var sum = 0f
            for (k in 0 until bucketSize) {
                val sample = waveform[start + k]
                if (sample.isFinite()) sum += sample
            }
            val avg = (sum / bucketSize).coerceIn(-1f, 1f)
            val prev = smoothedWave[p]
            val next = prev + (avg - prev) * blend
            smoothedWave[p] = if (next.isFinite()) next.coerceIn(-1f, 1f) else 0f
        }
    }

    private fun advanceParticles(dtSeconds: Float, reducedMotion: Boolean) {
        val boost = 0.25f + energyLevel * 1.45f + bassLevel * 0.9f
        val posStep = dtSeconds * boost
        for (i in 0 until PARTICLE_COUNT) {
            val bandEnergy = displayBands[particleBandIndex[i]]
            if (!reducedMotion) {
                val nextPhase = (particlePhase[i] + dtSeconds * particlePhaseSpeed[i]) % TWO_PI
                particlePhase[i] = nextPhase
                val lutIdx = ((nextPhase * RAD_TO_LUT).toInt() and LUT_MASK)
                val sway = SIN_LUT[lutIdx] * 0.045f
                particleX[i] = wrapUnit(particleX[i] + (particleVx[i] + sway) * posStep)
                particleY[i] = wrapUnit(particleY[i] - (particleVy[i] * posStep))
            }
            val targetAlpha = (0.14f + bandEnergy * 0.68f).coerceIn(0.12f, 0.85f)
            particleAlpha[i] += (targetAlpha - particleAlpha[i]) * 0.32f
        }
    }

    private fun resetParticles() {
        for (i in 0 until PARTICLE_COUNT) {
            val frac = (i + 0.5f) / PARTICLE_COUNT
            particleX[i] = ((i * 0.618034f) % 1f)
            particleY[i] = ((frac * 1.37f) % 1f)
            particleVx[i] = (((i % 7) - 3) * 0.015f)
            particleVy[i] = 0.08f + (i % 4) * 0.035f
            particleRadius[i] = 2.2f + (i % 4) * 1.15f
            particleAlpha[i] = 0.16f
            particlePhase[i] = (i * 0.7f) % TWO_PI
            particlePhaseSpeed[i] = 1.2f + (i % 5) * 0.3f
        }
    }

    private fun wrapUnit(value: Float): Float {
        val mod = value % 1f
        return if (mod < 0f) mod + 1f else mod
    }

    companion object {
        const val WAVEFORM_POINTS = 64
        const val PARTICLE_COUNT = 28
        private const val IDLE_EPSILON = 0.002f
        private const val TWO_PI = (2.0 * PI).toFloat()
        private const val LUT_SIZE = 256
        private const val LUT_MASK = LUT_SIZE - 1
        private const val RAD_TO_LUT = LUT_SIZE / TWO_PI
        internal const val ACTIVE_SAMPLE_INTERVAL_NS = 20_000_000L
        internal const val CIRCULAR_SAMPLE_INTERVAL_NS = 26_000_000L
        internal const val PARTICLES_SAMPLE_INTERVAL_NS = 32_000_000L
        internal const val REDUCED_SAMPLE_INTERVAL_NS = 66_000_000L

        internal val SIN_LUT = FloatArray(LUT_SIZE) { idx ->
            sin((idx.toDouble() / LUT_SIZE) * 2.0 * PI).toFloat()
        }

        internal val CIRCULAR_UNIT_COS = FloatArray(VisualizerRuntime.BAND_COUNT) { idx ->
            val angle = (idx.toDouble() / VisualizerRuntime.BAND_COUNT) * 2.0 * PI
            cos(angle).toFloat()
        }

        internal val CIRCULAR_UNIT_SIN = FloatArray(VisualizerRuntime.BAND_COUNT) { idx ->
            val angle = (idx.toDouble() / VisualizerRuntime.BAND_COUNT) * 2.0 * PI
            sin(angle).toFloat()
        }
    }
}
