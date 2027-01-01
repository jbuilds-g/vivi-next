/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Optional psychoacoustic stereo widening with gentle headphone crossfeed. This is a plain
 * stereo effect: mid/side widening keeps the center image (vocals) untouched while lifting the
 * side signal, and a delayed, low-passed copy of each channel is mixed into the opposite ear.
 * It makes no surround or spatial-audio claims.
 *
 * Safety properties:
 * - Disabled (the default) or zero intensity: bit-exact passthrough.
 * - Mono and multichannel input: bit-exact passthrough, so mono compatibility is preserved.
 *   The stereo processing itself also preserves the mono fold-down center: the mid signal is
 *   never boosted, only the side signal that cancels in mono.
 * - Headroom gain plus a soft-knee limiter bound every output sample to [-1, 1]; NaN or
 *   infinite input samples are treated as silence.
 * - Zero allocation in [queueInput] once configured: one reusable output buffer and a
 *   preallocated crossfeed delay line.
 *
 * Note: when audio offloading or passthrough output is active, Media3 bypasses the PCM
 * processor chain entirely and this effect cannot run; the settings UI surfaces that state.
 */
@UnstableApi
@Suppress("DEPRECATION")
class ImmersiveStereoAudioProcessor : AudioProcessor {

    @Volatile var enabled: Boolean = false

    /** Gentle intensity in `[0, 1]`; values outside are clamped when applied. */
    @Volatile var intensity: Float = DEFAULT_INTENSITY

    private var sampleRate = 0
    private var channelCount = 0
    private var encoding = C.ENCODING_INVALID
    private var configured = false

    private var buffer: ByteBuffer = EMPTY_BUFFER
    private var outputBuffer: ByteBuffer = EMPTY_BUFFER
    private var inputEnded = false

    // Crossfeed delay line (one ring per channel) and one-pole low-pass state.
    private var delayLeft = FloatArray(0)
    private var delayRight = FloatArray(0)
    private var delayIndex = 0
    private var lowPassLeft = 0f
    private var lowPassRight = 0f

    override fun configure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val delaySamples =
            if (sampleRate > 0) (sampleRate * CROSSFEED_DELAY_SECONDS).toInt().coerceAtLeast(1)
            else 1
        if (delayLeft.size != delaySamples) {
            delayLeft = FloatArray(delaySamples)
            delayRight = FloatArray(delaySamples)
        } else {
            delayLeft.fill(0f)
            delayRight.fill(0f)
        }
        delayIndex = 0
        lowPassLeft = 0f
        lowPassRight = 0f
        configured = true
        return inputAudioFormat
    }

    /**
     * Inactive processors are excluded from Media3's pipeline entirely, so when disabled, at
     * zero intensity, or on mono/multichannel output there is not even a buffer copy. Media3
     * only re-evaluates this when the pipeline is (re)configured and flushed, so MusicService
     * seeks to the current position when the active boundary is crossed at runtime.
     */
    override fun isActive(): Boolean =
        configured && enabled && intensity.coerceIn(0f, 1f) > 0f && channelCount == 2

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) {
            outputBuffer = EMPTY_BUFFER
            return
        }
        val out = replaceOutputBuffer(remaining)
        val amount = intensity.coerceIn(0f, 1f)
        if (!enabled || amount <= 0f || channelCount != 2) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        out.order(ByteOrder.LITTLE_ENDIAN)
        // Conservative coefficients: at full intensity the side signal grows by 45% and the
        // crossfeed mix stays under -18 dB, with matching headroom so peaks cannot clip.
        val sideGain = 1f + 0.45f * amount
        val crossfeed = 0.12f * amount
        val headroom = 1f / (1f + 0.25f * amount)
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                while (inputBuffer.remaining() >= 4) {
                    val left = inputBuffer.short / 32768f
                    val right = inputBuffer.short / 32768f
                    processFrame(left, right, sideGain, crossfeed, headroom)
                    out.putShort(toPcm16(frameLeft))
                    out.putShort(toPcm16(frameRight))
                }
                // Trailing partial frame, if any, passes through untouched.
                while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
            }
            C.ENCODING_PCM_FLOAT -> {
                while (inputBuffer.remaining() >= 8) {
                    val left = sanitize(inputBuffer.float)
                    val right = sanitize(inputBuffer.float)
                    processFrame(left, right, sideGain, crossfeed, headroom)
                    out.putFloat(frameLeft)
                    out.putFloat(frameRight)
                }
                while (inputBuffer.hasRemaining()) out.put(inputBuffer.get())
            }
            else -> out.put(inputBuffer)
        }
        out.flip()
    }

    // Result of the most recent [processFrame] call; fields avoid per-frame allocation.
    private var frameLeft = 0f
    private var frameRight = 0f

    /** One stereo frame of mid/side widening plus delayed low-passed crossfeed. */
    private fun processFrame(
        left: Float,
        right: Float,
        sideGain: Float,
        crossfeed: Float,
        headroom: Float,
    ) {
        val mid = (left + right) * 0.5f
        val side = (left - right) * 0.5f * sideGain
        var outLeft = mid + side
        var outRight = mid - side

        // Crossfeed reads the delayed opposite channel, then stores the current frame.
        val delayedLeft = delayLeft[delayIndex]
        val delayedRight = delayRight[delayIndex]
        delayLeft[delayIndex] = left
        delayRight[delayIndex] = right
        delayIndex++
        if (delayIndex >= delayLeft.size) delayIndex = 0
        lowPassLeft += (delayedLeft - lowPassLeft) * LOW_PASS_COEFFICIENT
        lowPassRight += (delayedRight - lowPassRight) * LOW_PASS_COEFFICIENT
        outLeft += crossfeed * lowPassRight
        outRight += crossfeed * lowPassLeft

        frameLeft = softLimit(outLeft * headroom)
        frameRight = softLimit(outRight * headroom)
    }

    override fun queueEndOfStream() {
        inputEnded = true
    }

    override fun getOutput(): ByteBuffer {
        val output = outputBuffer
        outputBuffer = EMPTY_BUFFER
        return output
    }

    override fun isEnded(): Boolean = inputEnded && outputBuffer === EMPTY_BUFFER

    @Deprecated("Deprecated in AudioProcessor")
    override fun flush() {
        outputBuffer = EMPTY_BUFFER
        inputEnded = false
        delayLeft.fill(0f)
        delayRight.fill(0f)
        delayIndex = 0
        lowPassLeft = 0f
        lowPassRight = 0f
    }

    @Deprecated("Deprecated in AudioProcessor")
    override fun reset() {
        flush()
        buffer = EMPTY_BUFFER
        sampleRate = 0
        channelCount = 0
        encoding = C.ENCODING_INVALID
        configured = false
    }

    private fun replaceOutputBuffer(size: Int): ByteBuffer {
        if (buffer.capacity() < size) {
            buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        } else {
            buffer.clear()
        }
        outputBuffer = buffer
        return buffer
    }

    companion object {
        const val DEFAULT_INTENSITY = 0.35f

        /**
         * Whether the effect should be in the pipeline at all for these settings (channel count
         * aside). MusicService compares this before/after a settings change to detect crossing
         * the active boundary, which needs a pipeline flush to take effect; moving the slider
         * within (0, 1] does not.
         */
        fun isEffectActive(enabled: Boolean, intensity: Float): Boolean =
            enabled && intensity.coerceIn(0f, 1f) > 0f

        // ~0.25 ms interaural delay, in the usual headphone crossfeed range.
        private const val CROSSFEED_DELAY_SECONDS = 0.00025f
        private const val LOW_PASS_COEFFICIENT = 0.35f
        private val EMPTY_BUFFER: ByteBuffer =
            ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())

        internal fun sanitize(sample: Float): Float =
            if (sample.isNaN() || sample.isInfinite()) 0f else sample

        /** Soft-knee limiter: linear below 0.9, asymptotically bounded by 1.0 above it. */
        internal fun softLimit(sample: Float): Float {
            val value = sanitize(sample)
            val magnitude = abs(value)
            if (magnitude <= 0.9f) return value
            val excess = magnitude - 0.9f
            val limited = 0.9f + 0.1f * (1f - 1f / (1f + excess * 10f))
            return if (value < 0f) -limited else limited
        }

        private fun toPcm16(sample: Float): Short =
            (sanitize(sample) * 32768f).coerceIn(-32768f, 32767f).toInt().toShort()
    }
}
