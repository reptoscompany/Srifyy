package fr.spotifeur.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.StreamMetadata
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VisualizerEngineTest {

    @Test fun decodesPcm16BitAndPreservesPassthroughWithNonZeroPosition() {
        val runtime = VisualizerRuntime()
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
            processor.flush(StreamMetadata.DEFAULT)
            assertTrue(processor.isActive)

            val samples = FloatArray(1024) { i -> sin(2.0 * PI * 1000.0 * i / 48_000.0).toFloat() * 0.8f }
            // Add a 6-byte prefix before position to verify ByteBuffer position offset handling.
            val raw = ByteBuffer.allocate(6 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            raw.put(byteArrayOf(11, 22, 33, 44, 55, 66))
            samples.forEach { sample ->
                raw.putShort((sample * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
            raw.flip()
            raw.position(6)
            val expectedBytes = ByteArray(raw.remaining())
            raw.duplicate().get(expectedBytes)

            processor.queueInput(raw)
            assertEquals(0, raw.remaining())

            val output = processor.getOutput()
            val actualBytes = ByteArray(output.remaining())
            output.get(actualBytes)
            assertArrayEquals(expectedBytes, actualBytes)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            for (i in samples.indices) {
                assertEquals(samples[i], waveform[i], 0.002f)
            }
        }
    }

    @Test fun decodesPcmFloatClampsOutOfRangeValuesAndPassesBytesBitForBit() {
        val runtime = VisualizerRuntime()
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(44_100, 1, C.ENCODING_PCM_FLOAT))
            processor.flush(StreamMetadata.DEFAULT)

            val inputs = FloatArray(1024) { i ->
                when (i) {
                    0 -> 2.5f
                    1 -> -2.5f
                    2 -> Float.NaN
                    3 -> Float.POSITIVE_INFINITY
                    else -> 0.5f * sin(2.0 * PI * 440.0 * i / 44_100.0).toFloat()
                }
            }
            val buffer = ByteBuffer.allocateDirect(inputs.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            inputs.forEach(buffer::putFloat)
            buffer.flip()
            val expectedBytes = ByteArray(buffer.remaining())
            buffer.duplicate().get(expectedBytes)

            processor.queueInput(buffer)
            val out = processor.getOutput()
            val actualBytes = ByteArray(out.remaining())
            out.get(actualBytes)
            assertArrayEquals(expectedBytes, actualBytes)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            assertEquals(1.0f, waveform[0], 0.0001f)
            assertEquals(-1.0f, waveform[1], 0.0001f)
            assertEquals(0.0f, waveform[2], 0.0001f)
            assertEquals(0.0f, waveform[3], 0.0001f)
            assertTrue(bands.all { it.isFinite() && it in 0f..1f })
        }
    }

    @Test fun downmixesMonoStereoAndMultichannelCorrectly() {
        // Stereo cancellation: (+0.8, -0.8) -> 0.0; asymmetric (+0.9, -0.3) -> +0.3.
        val stereoRuntime = VisualizerRuntime()
        stereoRuntime.setEnabled(true)
        stereoRuntime.subscribe().use {
            val stereo = VisualizerAudioProcessor(stereoRuntime)
            stereo.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            stereo.flush(StreamMetadata.DEFAULT)
            val buf = ByteBuffer.allocate(8 * 4).order(ByteOrder.LITTLE_ENDIAN)
            buf.putFloat(0.8f).putFloat(-0.8f)
            buf.putFloat(0.9f).putFloat(-0.3f)
            buf.putFloat(-0.6f).putFloat(-0.2f)
            buf.putFloat(0.5f).putFloat(0.5f)
            buf.flip()
            stereo.queueInput(buf)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(stereoRuntime.sample(bands, waveform))
            val tail = waveform.size - 4
            assertEquals(0.0f, waveform[tail], 0.0001f)
            assertEquals(0.3f, waveform[tail + 1], 0.0001f)
            assertEquals(-0.4f, waveform[tail + 2], 0.0001f)
            assertEquals(0.5f, waveform[tail + 3], 0.0001f)
        }

        // 6-channel (5.1) PCM 16-bit downmix: average across all 6 channels.
        val surroundRuntime = VisualizerRuntime()
        surroundRuntime.setEnabled(true)
        surroundRuntime.subscribe().use {
            val surround = VisualizerAudioProcessor(surroundRuntime)
            surround.configure(AudioFormat(48_000, 6, C.ENCODING_PCM_16BIT))
            surround.flush(StreamMetadata.DEFAULT)
            val values = shortArrayOf(16384, 16384, 0, 0, -8192, 8192) // sum = 32768 -> avg = 32768/6 / 32768 = 1/6
            val buf = ByteBuffer.allocate(values.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            values.forEach(buf::putShort)
            buf.flip()
            surround.queueInput(buf)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(surroundRuntime.sample(bands, waveform))
            assertEquals(1f / 6f, waveform.last(), 0.001f)
        }
    }

    @Test fun handlesPartialFramesAcrossSuccessiveBuffersWithoutCorruption() {
        val runtime = VisualizerRuntime()
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            // Stereo 16-bit = 4 bytes/frame. Split frames across chunk boundaries: 3 + 3 + 2 = 8 bytes (2 frames).
            processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            processor.flush(StreamMetadata.DEFAULT)

            val fullBytes = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                .putShort(16384).putShort(16384) // Frame 0 -> +0.5
                .putShort(-16384).putShort(0)    // Frame 1 -> -0.25
                .array()

            val chunk1 = ByteBuffer.wrap(fullBytes.copyOfRange(0, 3))
            val chunk2 = ByteBuffer.wrap(fullBytes.copyOfRange(3, 6))
            val chunk3 = ByteBuffer.wrap(fullBytes.copyOfRange(6, 8))

            val passthrough = ArrayList<Byte>()
            listOf(chunk1, chunk2, chunk3).forEach { chunk ->
                processor.queueInput(chunk)
                val out = processor.getOutput()
                while (out.hasRemaining()) passthrough += out.get()
            }
            assertArrayEquals(fullBytes, passthrough.toByteArray())

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            assertEquals(0.5f, waveform[waveform.size - 2], 0.001f)
            assertEquals(-0.25f, waveform[waveform.size - 1], 0.001f)
        }
    }

    @Test fun adaptsFftBandMappingToSampleRateChangesAndDetectsSinePeaks() {
        val fft = AudioVisualizerFft(attackSmoothing = 1.0f, releaseSmoothing = 1.0f)

        fun peakBandIndexFor(freqHz: Double, sampleRateHz: Int): Int {
            val pcm = FloatArray(AudioVisualizerFft.FFT_SIZE) { i ->
                sin(2.0 * PI * freqHz * i / sampleRateHz).toFloat()
            }
            val mags = FloatArray(AudioVisualizerFft.SPECTRUM_BINS)
            fft.computeBinMagnitudes(pcm, mags)
            val expectedBin = ((freqHz * AudioVisualizerFft.FFT_SIZE) / sampleRateHz).toInt()
            val actualPeakBin = (1 until mags.size).maxBy { mags[it] }
            assertTrue("Expected bin near $expectedBin, got $actualPeakBin", abs(actualPeakBin - expectedBin) <= 1)

            fft.reset()
            val bands = FloatArray(AudioVisualizerFft.BAND_COUNT)
            fft.analyze(pcm, sampleRateHz, bands)
            assertTrue(bands.all { it.isFinite() && it in 0f..1f })
            val peakBand = bands.indices.maxBy { bands[it] }
            assertTrue("Peak band should have strong energy", bands[peakBand] > 0.7f)
            return peakBand
        }

        val lowAt44k = peakBandIndexFor(90.0, 44_100)
        val midAt44k = peakBandIndexFor(1_000.0, 44_100)
        val highAt44k = peakBandIndexFor(9_000.0, 44_100)
        assertTrue(lowAt44k < midAt44k && midAt44k < highAt44k)

        // Switching sample rate to 96 kHz updates bin mapping accurately (fewer bins per Hz -> smaller max bin index).
        fft.configureSampleRate(44_100)
        val topBinAt44k = fft.bandBinRange(AudioVisualizerFft.BAND_COUNT - 1).last
        val midAt96k = peakBandIndexFor(1_000.0, 96_000)
        val highAt96k = peakBandIndexFor(12_000.0, 96_000)
        val topBinAt96k = fft.bandBinRange(AudioVisualizerFft.BAND_COUNT - 1).last
        assertTrue(midAt96k < highAt96k)
        assertTrue("Expected 96 kHz top bin ($topBinAt96k) < 44.1 kHz top bin ($topBinAt44k)", topBinAt96k < topBinAt44k)
    }

    @Test fun silenceProducesZeroEnergyWithoutNaNOrInfinity() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 1.0f)
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
            processor.flush(StreamMetadata.DEFAULT)

            val silence = ByteBuffer.allocate(1024 * 4)
            processor.queueInput(silence)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            assertTrue(bands.all { it == 0f })
            assertTrue(waveform.all { it == 0f })
        }
    }

    @Test fun flushResetAndPauseClearOrDecaySnapshots() {
        val runtime = VisualizerRuntime(attackSmoothing = 1.0f, releaseSmoothing = 0.5f)
        runtime.setEnabled(true)
        runtime.subscribe().use {
            val processor = VisualizerAudioProcessor(runtime)
            processor.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
            processor.flush(StreamMetadata.DEFAULT)

            val tone = ByteBuffer.allocate(1024 * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until 1024) {
                tone.putFloat(sin(2.0 * PI * 1000.0 * i / 48_000.0).toFloat())
            }
            tone.flip()
            processor.queueInput(tone)

            val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
            val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
            assertTrue(runtime.sample(bands, waveform))
            val activePeak = bands.max()
            assertTrue(activePeak > 0.7f)

            // Pausing smoothly decays bands without reading new samples.
            runtime.setPaused(true)
            assertFalse(runtime.sample(bands, waveform))
            val decayedPeak = bands.max()
            assertTrue(decayedPeak < activePeak && decayedPeak > 0f)
            runtime.setPaused(false)

            // Flush clears buffer immediately (e.g. seek or track change).
            processor.flush(StreamMetadata.DEFAULT)
            runtime.sample(bands, waveform)
            assertTrue(bands.all { it == 0f })
            assertTrue(waveform.all { it == 0f })

            // Reset clears format and state.
            processor.reset()
            assertEquals(C.ENCODING_INVALID, runtime.audioFormat.value.encoding)
        }
    }

    @Test fun disabledOrZeroSubscribersBypassesCaptureWhilePassingAudioUnchanged() {
        val runtime = VisualizerRuntime()
        val processor = VisualizerAudioProcessor(runtime)
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush(StreamMetadata.DEFAULT)

        fun feedTone(): Pair<ByteArray, ByteArray> {
            val input = ByteBuffer.allocate(256 * 4).order(ByteOrder.LITTLE_ENDIAN)
            repeat(256 * 2) { input.putShort(12345) }
            input.flip()
            val expected = ByteArray(input.remaining())
            input.duplicate().get(expected)
            processor.queueInput(input)
            val out = processor.getOutput()
            val actual = ByteArray(out.remaining())
            out.get(actual)
            return expected to actual
        }

        // Case 1: Disabled, no subscribers.
        val (e1, a1) = feedTone()
        assertArrayEquals(e1, a1)
        val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
        val waveform = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
        assertFalse(runtime.sample(bands, waveform))
        assertTrue(bands.all { it == 0f })

        // Case 2: Enabled, but 0 active subscribers -> still bypassed.
        runtime.setEnabled(true)
        val (e2, a2) = feedTone()
        assertArrayEquals(e2, a2)
        assertFalse(runtime.sample(bands, waveform))
        assertTrue(waveform.all { it == 0f })

        // Case 3: Subscribed, then disabled mid-stream -> clears snapshot and stops capture.
        val sub = runtime.subscribe()
        val (e3, a3) = feedTone()
        assertArrayEquals(e3, a3)
        assertTrue(runtime.sample(bands, waveform))
        assertEquals(12345f / 32768f, waveform.last(), 0.001f)

        runtime.setEnabled(false)
        assertFalse(runtime.sample(bands, waveform))
        assertTrue(bands.all { it == 0f })
        assertTrue(waveform.all { it == 0f })
        sub.close()
    }

    @Test fun concurrentProducerAndMultipleConsumersRemainSafeAndFinite() {
        val runtime = VisualizerRuntime()
        runtime.setEnabled(true)
        val sub = runtime.subscribe()
        val processor = VisualizerAudioProcessor(runtime)
        processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush(StreamMetadata.DEFAULT)

        val running = AtomicBoolean(true)
        val failure = AtomicReference<Throwable?>(null)
        val started = CountDownLatch(1)

        val producer = Thread {
            try {
                val buf = ByteBuffer.allocate(512 * 8).order(ByteOrder.LITTLE_ENDIAN)
                var phase = 0.0
                val step = 2.0 * PI * 660.0 / 48_000.0
                started.countDown()
                for (iter in 0 until 250) {
                    if (!running.get()) break
                    buf.clear()
                    for (s in 0 until 512) {
                        val v = sin(phase).toFloat()
                        buf.putFloat(v).putFloat(v * 0.5f)
                        phase += step
                    }
                    buf.flip()
                    processor.queueInput(buf)
                    processor.getOutput()
                    if (iter == 120) processor.flush(StreamMetadata.DEFAULT)
                }
            } catch (t: Throwable) {
                failure.compareAndSet(null, t)
            } finally {
                running.set(false)
            }
        }

        val consumers = List(2) {
            Thread {
                try {
                    started.await(2, TimeUnit.SECONDS)
                    val bands = FloatArray(VisualizerRuntime.BAND_COUNT)
                    val wave = FloatArray(VisualizerRuntime.WAVEFORM_SIZE)
                    while (running.get()) {
                        runtime.sample(bands, wave)
                        for (b in bands) {
                            assertTrue("Invalid band value $b", b.isFinite() && b in 0f..1f)
                        }
                        for (w in wave) {
                            assertTrue("Invalid wave value $w", w.isFinite() && w in -1f..1f)
                        }
                    }
                } catch (t: Throwable) {
                    failure.compareAndSet(null, t)
                }
            }
        }

        producer.start()
        consumers.forEach(Thread::start)
        producer.join(5_000)
        running.set(false)
        consumers.forEach { it.join(5_000) }
        sub.close()

        failure.get()?.let { throw AssertionError("Concurrency check failed", it) }
    }
}
