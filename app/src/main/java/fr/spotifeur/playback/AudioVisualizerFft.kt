package fr.spotifeur.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Reusable zero-allocation 1024-point radix-2 FFT and 32-band logarithmic spectrum analyzer.
 *
 * Precomputes the Hann window, bit-reversal permutation, and twiddle factors once per instance,
 * and updates frequency-to-bin mappings only when the input sample rate changes.
 * Not thread-safe on its own; callers serialize access outside the audio playback thread.
 */
internal class AudioVisualizerFft(
    private val attackSmoothing: Float = DEFAULT_ATTACK,
    private val releaseSmoothing: Float = DEFAULT_RELEASE,
) {
    private val real = FloatArray(FFT_SIZE)
    private val imag = FloatArray(FFT_SIZE)
    private val hannWindow = FloatArray(FFT_SIZE)
    private val bitReversed = IntArray(FFT_SIZE)
    private val cosTable = FloatArray(FFT_SIZE / 2)
    private val sinTable = FloatArray(FFT_SIZE / 2)
    private val binMagnitudes = FloatArray(SPECTRUM_BINS)

    private val bandStartBins = IntArray(BAND_COUNT)
    private val bandEndBins = IntArray(BAND_COUNT)
    private val smoothedBands = FloatArray(BAND_COUNT)
    private var configuredSampleRateHz = 0

    init {
        val log2N = Integer.numberOfTrailingZeros(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            hannWindow[i] = (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
            bitReversed[i] = Integer.reverse(i) ushr (32 - log2N)
        }
        for (i in 0 until FFT_SIZE / 2) {
            val angle = -2.0 * PI * i / FFT_SIZE
            cosTable[i] = cos(angle).toFloat()
            sinTable[i] = sin(angle).toFloat()
        }
        configureSampleRate(DEFAULT_SAMPLE_RATE_HZ)
    }

    /** Updates the 32 logarithmic band boundaries for [sampleRateHz]. */
    fun configureSampleRate(sampleRateHz: Int) {
        val safeRate = if (sampleRateHz > 0) sampleRateHz else DEFAULT_SAMPLE_RATE_HZ
        if (safeRate == configuredSampleRateHz) return
        configuredSampleRateHz = safeRate

        val nyquist = safeRate * 0.5f
        val minFreq = MIN_FREQUENCY_HZ.coerceAtMost(nyquist * 0.25f).coerceAtLeast(1f)
        val maxFreq = MAX_FREQUENCY_HZ.coerceAtMost(nyquist * 0.96f).coerceAtLeast(minFreq * 2f)
        val ratio = (maxFreq / minFreq).toDouble()
        val binResolution = safeRate.toFloat() / FFT_SIZE.toFloat()

        for (band in 0 until BAND_COUNT) {
            val lowFreq = (minFreq * ratio.pow(band.toDouble() / BAND_COUNT)).toFloat()
            val highFreq = (minFreq * ratio.pow((band + 1).toDouble() / BAND_COUNT)).toFloat()
            val start = (lowFreq / binResolution).roundToInt().coerceIn(1, SPECTRUM_BINS - 1)
            val end = (highFreq / binResolution).roundToInt().coerceIn(start, SPECTRUM_BINS - 1)
            bandStartBins[band] = start
            bandEndBins[band] = end
        }
    }

    /** Returns the mapped frequency range `[lowBin, highBin]` for [bandIndex]. */
    internal fun bandBinRange(bandIndex: Int): IntRange {
        require(bandIndex in 0 until BAND_COUNT)
        return bandStartBins[bandIndex]..bandEndBins[bandIndex]
    }

    /**
     * Computes single-sided normalized FFT bin magnitudes (`1..FFT_SIZE/2`) from [pcmSamples] into
     * [outMagnitudes]. [pcmSamples] must have at least [FFT_SIZE] elements and [outMagnitudes] at least
     * [SPECTRUM_BINS] elements.
     */
    internal fun computeBinMagnitudes(pcmSamples: FloatArray, outMagnitudes: FloatArray) {
        require(pcmSamples.size >= FFT_SIZE)
        require(outMagnitudes.size >= SPECTRUM_BINS)

        for (i in 0 until FFT_SIZE) {
            val raw = pcmSamples[i]
            val clamped = if (raw.isFinite()) raw.coerceIn(-1f, 1f) else 0f
            val target = bitReversed[i]
            real[target] = clamped * hannWindow[i]
            imag[target] = 0f
        }

        var halfSize = 1
        var tableStep = FFT_SIZE / 2
        while (halfSize < FFT_SIZE) {
            val step = halfSize shl 1
            var groupStart = 0
            while (groupStart < FFT_SIZE) {
                var tableIndex = 0
                for (k in 0 until halfSize) {
                    val evenIndex = groupStart + k
                    val oddIndex = evenIndex + halfSize
                    val twiddleCos = cosTable[tableIndex]
                    val twiddleSin = sinTable[tableIndex]

                    val oddReal = real[oddIndex]
                    val oddImag = imag[oddIndex]
                    val tReal = twiddleCos * oddReal - twiddleSin * oddImag
                    val tImag = twiddleCos * oddImag + twiddleSin * oddReal

                    val evenReal = real[evenIndex]
                    val evenImag = imag[evenIndex]
                    real[oddIndex] = evenReal - tReal
                    imag[oddIndex] = evenImag - tImag
                    real[evenIndex] = evenReal + tReal
                    imag[evenIndex] = evenImag + tImag

                    tableIndex += tableStep
                }
                groupStart += step
            }
            halfSize = step
            tableStep = tableStep ushr 1
        }

        // Hann coherent gain = 0.5, single-sided scale = 2 / (FFT_SIZE * 0.5) = 4 / FFT_SIZE.
        val scale = 4f / FFT_SIZE.toFloat()
        outMagnitudes[0] = 0f // Exclude DC offset from visualizer spectrum.
        for (bin in 1 until SPECTRUM_BINS) {
            val mag = hypot(real[bin], imag[bin]) * scale
            outMagnitudes[bin] = if (mag.isFinite()) mag.coerceAtLeast(0f) else 0f
        }
    }

    /**
     * Analyzes [pcmSamples] at [sampleRateHz] and writes 32 smoothed normalized magnitudes in
     * `[0f, 1f]` into [outBands].
     */
    fun analyze(pcmSamples: FloatArray, sampleRateHz: Int, outBands: FloatArray) {
        require(pcmSamples.size >= FFT_SIZE)
        require(outBands.size >= BAND_COUNT)
        configureSampleRate(sampleRateHz)
        computeBinMagnitudes(pcmSamples, binMagnitudes)

        for (band in 0 until BAND_COUNT) {
            val start = bandStartBins[band]
            val end = bandEndBins[band]
            var peak = 0f
            var sumSq = 0f
            var count = 0
            for (bin in start..end) {
                val mag = binMagnitudes[bin]
                if (mag > peak) peak = mag
                sumSq += mag * mag
                count++
            }
            val rms = if (count > 0) kotlin.math.sqrt(sumSq / count) else 0f
            val combined = 0.7f * peak + 0.3f * rms
            val normalized = normalizeMagnitude(combined)

            val previous = smoothedBands[band]
            val factor = if (normalized >= previous) attackSmoothing else releaseSmoothing
            val updated = previous + (normalized - previous) * factor
            val safe = if (updated.isFinite()) updated.coerceIn(0f, 1f) else 0f
            val finalValue = if (safe < NOISE_GATE_THRESHOLD && normalized == 0f) 0f else safe
            smoothedBands[band] = finalValue
            outBands[band] = finalValue
        }
    }

    /** Smoothly decays existing band energy toward silence when paused or idling. */
    fun decay(outBands: FloatArray, decayFactor: Float = PAUSE_DECAY_FACTOR) {
        require(outBands.size >= BAND_COUNT)
        val clamped = decayFactor.coerceIn(0f, 1f)
        for (band in 0 until BAND_COUNT) {
            val next = smoothedBands[band] * clamped
            val safe = if (!next.isFinite() || next < NOISE_GATE_THRESHOLD) 0f else next.coerceIn(0f, 1f)
            smoothedBands[band] = safe
            outBands[band] = safe
        }
    }

    /** Clears all smoothed band energy immediately. */
    fun reset() {
        smoothedBands.fill(0f)
        binMagnitudes.fill(0f)
        real.fill(0f)
        imag.fill(0f)
    }

    private fun normalizeMagnitude(magnitude: Float): Float {
        if (!magnitude.isFinite() || magnitude <= SILENCE_FLOOR) return 0f
        val db = 20f * log10(magnitude.coerceAtLeast(SILENCE_FLOOR))
        val normalized = (db - MIN_DB) / (MAX_DB - MIN_DB)
        // Mild perceptual curve so mid-level dynamics stay expressive without pinning to 1.0.
        val clamped = if (normalized.isFinite()) normalized.coerceIn(0f, 1f) else 0f
        return ln(1f + clamped * LOG_CURVE_SCALE) / LOG_CURVE_DENOM
    }

    companion object {
        const val FFT_SIZE = 1024
        const val SPECTRUM_BINS = FFT_SIZE / 2
        const val BAND_COUNT = 32
        const val DEFAULT_SAMPLE_RATE_HZ = 48_000
        private const val MIN_FREQUENCY_HZ = 28f
        private const val MAX_FREQUENCY_HZ = 18_000f
        private const val SILENCE_FLOOR = 1e-5f
        private const val MIN_DB = -62f
        private const val MAX_DB = -3f
        private const val LOG_CURVE_SCALE = 1.8f
        private val LOG_CURVE_DENOM = ln(1f + LOG_CURVE_SCALE)
        private const val NOISE_GATE_THRESHOLD = 0.002f
        const val DEFAULT_ATTACK = 0.65f
        const val DEFAULT_RELEASE = 0.22f
        const val PAUSE_DECAY_FACTOR = 0.78f
    }
}
