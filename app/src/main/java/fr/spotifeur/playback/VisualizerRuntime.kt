package fr.spotifeur.playback

import androidx.media3.common.C
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates PCM capture from [VisualizerAudioProcessor] and on-demand FFT / waveform sampling
 * without permanent background threads, locks, or allocations on the audio playback thread.
 */
internal class VisualizerRuntime(
    attackSmoothing: Float = AudioVisualizerFft.DEFAULT_ATTACK,
    releaseSmoothing: Float = AudioVisualizerFft.DEFAULT_RELEASE,
) {
    data class AudioFormatSnapshot(
        val sampleRateHz: Int = AudioVisualizerFft.DEFAULT_SAMPLE_RATE_HZ,
        val channelCount: Int = 2,
        val encoding: Int = C.ENCODING_INVALID,
    )

    private val enabledFlag = AtomicBoolean(false)
    private val mutableEnabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = mutableEnabled.asStateFlow()

    private val activeSubscribers = AtomicInteger(0)
    private val mutableSubscriberCount = MutableStateFlow(0)
    val subscriberCount: StateFlow<Int> = mutableSubscriberCount.asStateFlow()

    private val pausedFlag = AtomicBoolean(false)
    private val mutablePaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = mutablePaused.asStateFlow()

    private val castActiveFlag = AtomicBoolean(false)
    private val mutableCastActive = MutableStateFlow(false)
    val isCastActive: StateFlow<Boolean> = mutableCastActive.asStateFlow()

    @Volatile private var currentFormat = AudioFormatSnapshot()
    private val mutableAudioFormat = MutableStateFlow(currentFormat)
    val audioFormat: StateFlow<AudioFormatSnapshot> = mutableAudioFormat.asStateFlow()

    // Lock-free SPSC PCM ring buffer (size = 8x FFT window so reader copies never race).
    private val ringBuffer = FloatArray(RING_CAPACITY)
    private val writeCount = AtomicLong(0L)
    private val epoch = AtomicLong(0L)
    private var producerWriteCursor = 0L

    // Consumer-only scratch/snapshot state (never touched by the audio playback thread).
    private val consumerLock = Any()
    private val fft = AudioVisualizerFft(attackSmoothing, releaseSmoothing)
    private val scratchWaveform = FloatArray(WAVEFORM_SIZE)
    private val latestWaveform = FloatArray(WAVEFORM_SIZE)
    private val latestBands = FloatArray(BAND_COUNT)
    private var lastSampledWriteCount = -1L
    private var lastSampledEpoch = -1L

    /** Fast lock-free check invoked inside [VisualizerAudioProcessor.queueInput]. */
    fun shouldCapture(): Boolean = enabledFlag.get() && activeSubscribers.get() > 0 && !castActiveFlag.get()

    fun setEnabled(enabled: Boolean) {
        val previous = enabledFlag.getAndSet(enabled)
        if (previous != enabled) {
            mutableEnabled.value = enabled
            if (!enabled) resetSnapshots()
        }
    }

    /** Registers a UI/consumer observer and returns a handle that releases it on close. */
    fun subscribe(): AutoCloseable {
        val count = activeSubscribers.incrementAndGet()
        mutableSubscriberCount.value = count
        val released = AtomicBoolean(false)
        return AutoCloseable {
            if (released.compareAndSet(false, true)) {
                val remaining = activeSubscribers.decrementAndGet().coerceAtLeast(0)
                mutableSubscriberCount.value = remaining
                if (remaining == 0) resetSnapshots()
            }
        }
    }

    fun setPaused(paused: Boolean) {
        if (pausedFlag.getAndSet(paused) != paused) {
            mutablePaused.value = paused
            if (paused) {
                clearRingBuffer()
                synchronized(consumerLock) {
                    scratchWaveform.fill(0f)
                    latestWaveform.fill(0f)
                    lastSampledWriteCount = -1L
                }
            }
        }
    }

    fun setCastActive(active: Boolean) {
        if (castActiveFlag.getAndSet(active) != active) {
            mutableCastActive.value = active
            if (active) {
                clearRingBuffer()
                resetSnapshots()
            }
        }
    }

    fun onTrackChanged() {
        onFlush()
    }

    private fun clearRingBuffer(newFormat: AudioFormatSnapshot? = null) {
        beginEpochTransition()
        if (newFormat != null) {
            currentFormat = newFormat
            mutableAudioFormat.value = newFormat
        }
        producerWriteCursor = 0L
        writeCount.set(0L)
        ringBuffer.fill(0f)
        endEpochTransition()
    }

    /** Called by [VisualizerAudioProcessor] when the decoder/sink audio format changes. */
    internal fun onAudioFormatChanged(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        clearRingBuffer(AudioFormatSnapshot(sampleRateHz, channelCount, encoding))
    }

    /** Called by [VisualizerAudioProcessor] when ExoPlayer flushes (seek / discontinuity). */
    internal fun onFlush() {
        clearRingBuffer()
        resetSnapshots()
    }

    /** Called by [VisualizerAudioProcessor] on processor reset/release. */
    internal fun onReset() {
        clearRingBuffer(AudioFormatSnapshot())
        resetSnapshots()
    }

    /**
     * Lock-free append of one mono sample from the playback thread. Must be followed by
     * [publishCapturedSamples] once the input buffer's frames are written.
     */
    internal fun writeMonoSample(sample: Float) {
        val safe = if (sample.isFinite()) sample.coerceIn(-1f, 1f) else 0f
        val index = (producerWriteCursor and RING_MASK.toLong()).toInt()
        ringBuffer[index] = safe
        producerWriteCursor++
    }

    /** Atomically publishes all mono frames appended via [writeMonoSample]. */
    internal fun publishCapturedSamples() {
        writeCount.lazySet(producerWriteCursor)
    }

    /**
     * Computes or updates the latest spectrum/waveform on-demand (e.g. from a Compose frame loop)
     * and copies the result into caller-provided preallocated arrays.
     *
     * Returns `true` when active audio was sampled, or `false` when bypassed/paused/empty (with
     * smoothed decay applied on pause or zeroed when disabled).
     */
    fun sample(outBands: FloatArray, outWaveform: FloatArray? = null): Boolean {
        require(outBands.size >= BAND_COUNT)
        if (outWaveform != null) require(outWaveform.size >= WAVEFORM_SIZE)

        synchronized(consumerLock) {
            if (!shouldCapture()) {
                fft.reset()
                latestBands.fill(0f)
                latestWaveform.fill(0f)
                outBands.fill(0f, 0, BAND_COUNT)
                outWaveform?.fill(0f, 0, WAVEFORM_SIZE)
                return false
            }

            if (pausedFlag.get()) {
                fft.decay(latestBands)
                decayWaveform(latestWaveform)
                latestBands.copyInto(outBands, 0, 0, BAND_COUNT)
                outWaveform?.let { latestWaveform.copyInto(it, 0, 0, WAVEFORM_SIZE) }
                return false
            }

            val copied = copyLatestWindowLocked()
            if (!copied) {
                // No full new window yet (e.g., right after flush or initial buffering): decay softly.
                if (writeCount.get() == 0L) {
                    fft.decay(latestBands)
                    decayWaveform(latestWaveform)
                }
                latestBands.copyInto(outBands, 0, 0, BAND_COUNT)
                outWaveform?.let { latestWaveform.copyInto(it, 0, 0, WAVEFORM_SIZE) }
                return writeCount.get() > 0L
            }

            val format = currentFormat
            fft.analyze(scratchWaveform, format.sampleRateHz, latestBands)
            scratchWaveform.copyInto(latestWaveform, 0, 0, WAVEFORM_SIZE)
            latestBands.copyInto(outBands, 0, 0, BAND_COUNT)
            outWaveform?.let { latestWaveform.copyInto(it, 0, 0, WAVEFORM_SIZE) }
            return true
        }
    }

    /** Copies the latest computed spectrum and/or waveform snapshot without running FFT again. */
    fun readSnapshot(outBands: FloatArray, outWaveform: FloatArray? = null) {
        require(outBands.size >= BAND_COUNT)
        if (outWaveform != null) require(outWaveform.size >= WAVEFORM_SIZE)
        synchronized(consumerLock) {
            latestBands.copyInto(outBands, 0, 0, BAND_COUNT)
            outWaveform?.let { latestWaveform.copyInto(it, 0, 0, WAVEFORM_SIZE) }
        }
    }

    private fun copyLatestWindowLocked(): Boolean {
        repeat(SEQLOCK_RETRIES) {
            val epochBefore = epoch.get()
            if ((epochBefore and 1L) != 0L) return@repeat

            val countBefore = writeCount.get()
            if (countBefore <= 0L) {
                lastSampledWriteCount = -1L
                return false
            }
            if (countBefore == lastSampledWriteCount && epochBefore == lastSampledEpoch) {
                return false
            }

            val available = countBefore.coerceAtMost(WAVEFORM_SIZE.toLong()).toInt()
            val leadingZeros = WAVEFORM_SIZE - available
            if (leadingZeros > 0) scratchWaveform.fill(0f, 0, leadingZeros)

            val startSample = countBefore - available
            for (i in 0 until available) {
                val ringIndex = ((startSample + i) and RING_MASK.toLong()).toInt()
                scratchWaveform[leadingZeros + i] = ringBuffer[ringIndex]
            }

            val countAfter = writeCount.get()
            val epochAfter = epoch.get()
            val overwritten = countAfter - startSample > RING_CAPACITY
            if (epochBefore == epochAfter && !overwritten) {
                lastSampledWriteCount = countBefore
                lastSampledEpoch = epochBefore
                return true
            }
        }
        return false
    }

    private fun beginEpochTransition() {
        // Odd epoch signals concurrent readers that ringBuffer is resetting.
        epoch.incrementAndGet()
    }

    private fun endEpochTransition() {
        // Even epoch signals stable buffer state.
        epoch.incrementAndGet()
    }

    private fun resetSnapshots() {
        synchronized(consumerLock) {
            fft.reset()
            scratchWaveform.fill(0f)
            latestWaveform.fill(0f)
            latestBands.fill(0f)
            lastSampledWriteCount = -1L
            lastSampledEpoch = -1L
        }
    }

    private fun decayWaveform(waveform: FloatArray) {
        for (i in waveform.indices) {
            val v = waveform[i] * AudioVisualizerFft.PAUSE_DECAY_FACTOR
            waveform[i] = if (!v.isFinite() || kotlin.math.abs(v) < 0.001f) 0f else v
        }
    }

    companion object {
        const val WAVEFORM_SIZE = AudioVisualizerFft.FFT_SIZE
        const val BAND_COUNT = AudioVisualizerFft.BAND_COUNT
        private const val RING_CAPACITY = WAVEFORM_SIZE * 8
        private const val RING_MASK = RING_CAPACITY - 1
        private const val SEQLOCK_RETRIES = 3

        val shared: VisualizerRuntime by lazy { VisualizerRuntime() }
    }
}
