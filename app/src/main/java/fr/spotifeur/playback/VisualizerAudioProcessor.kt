package fr.spotifeur.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Media3 [BaseAudioProcessor] that taps decoded PCM audio for [VisualizerRuntime] while passing
 * every input byte downstream bit-for-bit unchanged.
 *
 * Designed for Media3's audio thread: zero allocations, zero locks, and instant bypass when no UI
 * visualizer subscriber is active or when the visualizer is disabled.
 */
@UnstableApi
internal class VisualizerAudioProcessor(
    private val runtime: VisualizerRuntime = VisualizerRuntime.shared,
) : BaseAudioProcessor() {

    private var sampleRateHz = 0
    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID
    private var bytesPerSample = 0
    private var frameSizeBytes = 0

    // Preallocated scratch for frames split across consecutive queueInput() ByteBuffers.
    private var partialFrameBytes = ByteArray(INITIAL_PARTIAL_CAPACITY)
    private var partialLength = 0
    private var partialByteBuffer: ByteBuffer = ByteBuffer.wrap(partialFrameBytes).order(ByteOrder.LITTLE_ENDIAN)

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supported || inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0) {
            return AudioFormat.NOT_SET
        }

        sampleRateHz = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        frameSizeBytes = channelCount * bytesPerSample
        partialLength = 0

        if (frameSizeBytes > partialFrameBytes.size) {
            partialFrameBytes = ByteArray(frameSizeBytes)
            partialByteBuffer = ByteBuffer.wrap(partialFrameBytes).order(ByteOrder.LITTLE_ENDIAN)
        }

        runtime.onAudioFormatChanged(sampleRateHz, channelCount, encoding)
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: StreamMetadata) {
        partialLength = 0
        runtime.onFlush()
    }

    override fun onReset() {
        partialLength = 0
        sampleRateHz = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        bytesPerSample = 0
        frameSizeBytes = 0
        runtime.onReset()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        if (runtime.shouldCapture() && frameSizeBytes > 0) {
            captureSamples(inputBuffer)
        } else {
            partialLength = 0
        }

        // Preserve exact byte-for-byte passthrough using Media3's ByteBuffer ownership contract.
        replaceOutputBuffer(remaining).put(inputBuffer).flip()
    }

    private fun captureSamples(inputBuffer: ByteBuffer) {
        val view = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var wroteAny = false

        // Complete any partial frame carried over from the previous queueInput() call.
        if (partialLength > 0) {
            val needed = frameSizeBytes - partialLength
            if (view.remaining() < needed) {
                val take = view.remaining()
                view.get(partialFrameBytes, partialLength, take)
                partialLength += take
                return
            }
            view.get(partialFrameBytes, partialLength, needed)
            partialByteBuffer.position(0)
            partialByteBuffer.limit(frameSizeBytes)
            runtime.writeMonoSample(readMonoFrame(partialByteBuffer))
            partialLength = 0
            wroteAny = true
        }

        val fullFrames = view.remaining() / frameSizeBytes
        for (i in 0 until fullFrames) {
            runtime.writeMonoSample(readMonoFrame(view))
        }
        if (fullFrames > 0) wroteAny = true

        val leftover = view.remaining()
        if (leftover > 0) {
            view.get(partialFrameBytes, 0, leftover)
            partialLength = leftover
        }

        if (wroteAny) {
            runtime.publishCapturedSamples()
        }
    }

    private fun readMonoFrame(buffer: ByteBuffer): Float {
        var sum = 0f
        if (encoding == C.ENCODING_PCM_16BIT) {
            for (ch in 0 until channelCount) {
                sum += buffer.short.toFloat() / 32768f
            }
        } else {
            for (ch in 0 until channelCount) {
                val sample = buffer.float
                sum += if (sample.isFinite()) sample else 0f
            }
        }
        val mono = sum / channelCount.toFloat()
        return if (mono.isFinite()) mono.coerceIn(-1f, 1f) else 0f
    }

    private companion object {
        // Supports up to 16 channels * 4 bytes/sample with zero reconfiguration allocations.
        const val INITIAL_PARTIAL_CAPACITY = 64
    }
}
