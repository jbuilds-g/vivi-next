package com.music.vivi.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.music.vivi.playback.audio.ImmersiveStereoAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImmersiveStereoAudioProcessorTest {

    private fun processor(
        enabled: Boolean,
        intensity: Float = 1f,
        channels: Int = 2,
        encoding: Int = C.ENCODING_PCM_16BIT,
    ): ImmersiveStereoAudioProcessor =
        ImmersiveStereoAudioProcessor().apply {
            this.enabled = enabled
            this.intensity = intensity
            configure(AudioProcessor.AudioFormat(48_000, channels, encoding))
        }

    private fun runPcm16(
        processor: ImmersiveStereoAudioProcessor,
        samples: ShortArray,
    ): ShortArray {
        val input =
            ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { input.putShort(it) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        return ShortArray(output.remaining() / 2) { output.short }
    }

    private fun runFloat(
        processor: ImmersiveStereoAudioProcessor,
        samples: FloatArray,
    ): FloatArray {
        val input =
            ByteBuffer.allocateDirect(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { input.putFloat(it) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(output.remaining() / 4) { output.float }
    }

    @Test
    fun bypassWhenDisabledOrZeroIntensity() {
        val samples = shortArrayOf(0, 1000, -1000, 32767, -32768, 12345, -22222, 777)
        assertTrue(samples.contentEquals(runPcm16(processor(enabled = false), samples)))
        assertTrue(
            samples.contentEquals(runPcm16(processor(enabled = true, intensity = 0f), samples)),
        )
    }

    @Test
    fun monoInputPassesThroughUnchanged() {
        val samples = shortArrayOf(0, 30000, -30000, 32767, -32768, 42)
        val output = runPcm16(processor(enabled = true, channels = 1), samples)
        assertTrue(samples.contentEquals(output))
    }

    @Test
    fun fullScaleStereoStaysInBounds() {
        // Worst case for widening: full-scale opposite-phase channels plus full-scale center.
        val frames = 4800
        val samples = ShortArray(frames * 2)
        for (frame in 0 until frames) {
            samples[frame * 2] = if (frame % 2 == 0) 32767 else -32768
            samples[frame * 2 + 1] = if (frame % 2 == 0) -32768 else 32767
        }
        val output = runPcm16(processor(enabled = true), samples)
        assertEquals(samples.size, output.size)
        output.forEach { assertTrue(it.toInt() in -32768..32767) }

        val center = ShortArray(frames * 2) { 32767 }
        runPcm16(processor(enabled = true), center).forEach {
            assertTrue(it.toInt() in -32768..32767)
        }
    }

    @Test
    fun floatInputNeverProducesNaNOrClipping() {
        val samples =
            floatArrayOf(
                Float.NaN,
                Float.NaN,
                Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY,
                1f,
                -1f,
                2f,
                -2f,
                0.5f,
                0.5f,
            )
        val output =
            runFloat(processor(enabled = true, encoding = C.ENCODING_PCM_FLOAT), samples)
        assertEquals(samples.size, output.size)
        output.forEach {
            assertTrue(!it.isNaN() && !it.isInfinite())
            assertTrue(abs(it) <= 1f)
        }
    }

    @Test
    fun wideningIncreasesSideSignalAndPreservesCenter() {
        val frames = 4800
        // Pure side signal (opposite phase) should grow; pure center should stay centered.
        val side = ShortArray(frames * 2)
        val center = ShortArray(frames * 2)
        for (frame in 0 until frames) {
            side[frame * 2] = 10000
            side[frame * 2 + 1] = -10000
            center[frame * 2] = 10000
            center[frame * 2 + 1] = 10000
        }
        val sideOut = runPcm16(processor(enabled = true), side)
        val lastSide = abs(sideOut[sideOut.size - 2].toInt() - sideOut[sideOut.size - 1].toInt())
        assertTrue("side signal should widen", lastSide > 20000)

        val centerOut = runPcm16(processor(enabled = true), center)
        val lastLeft = centerOut[centerOut.size - 2].toInt()
        val lastRight = centerOut[centerOut.size - 1].toInt()
        assertEquals("center stays centered", lastLeft, lastRight)
        assertTrue("center is not boosted", lastLeft <= 10000)
    }

    @Test
    fun softLimiterBounds() {
        assertEquals(0.5f, ImmersiveStereoAudioProcessor.softLimit(0.5f), 0f)
        assertEquals(0f, ImmersiveStereoAudioProcessor.softLimit(Float.NaN), 0f)
        assertTrue(ImmersiveStereoAudioProcessor.softLimit(10f) <= 1f)
        assertTrue(ImmersiveStereoAudioProcessor.softLimit(-10f) >= -1f)
    }
}
