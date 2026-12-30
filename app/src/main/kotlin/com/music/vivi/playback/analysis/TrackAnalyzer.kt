/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.playback.analysis

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Process
import java.io.File
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

/**
 * Throttled single-pass offline analyzer using Android's built-in [MediaExtractor] + [MediaCodec].
 * Decodes mono audio decimated to ~11 kHz to measure silence edges, quiet intros, fade-outs, and
 * outro start times without bundling ML models or extra libraries.
 */
class TrackAnalyzer(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val isPlaybackBuffering: () -> Boolean,
) {
    private val mutex = Mutex()

    suspend fun analyze(
        songId: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        isLocalFile: Boolean = false,
    ): TrackAnalysis? =
        withContext(Dispatchers.IO) {
            TrackAnalysisStore.init(context)
            TrackAnalysisStore.get(songId)?.let {
                return@withContext it
            }
            if (TrackAnalysisStore.isRecentlyFailed(songId)) return@withContext null

            mutex.withLock {
                // Re-check inside lock in case another queued request finished it.
                TrackAnalysisStore.get(songId)?.let {
                    return@withLock it
                }
                if (TrackAnalysisStore.isRecentlyFailed(songId)) return@withLock null

                val previousPriority = Process.getThreadPriority(Process.myTid())
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                var tempFile: File? = null
                try {
                    val targetPath =
                        if (isLocalFile) {
                            url
                        } else {
                            tempFile = downloadToTemp(songId, url, headers) ?: return@withLock null
                            tempFile.absolutePath
                        }
                    val result = decodeAndMeasure(songId, targetPath)
                    if (result != null) {
                        TrackAnalysisStore.put(result)
                        Timber.tag(TAG)
                            .d(
                                "Analyzed %s: dur=%dms first=%dms last=%dms intro=%dms outro=%s fade=%dms bpm=%s(%.2f) beat0=%s",
                                songId,
                                result.durationMs,
                                result.firstSoundMs,
                                result.lastSoundMs,
                                result.quietIntroMs,
                                result.outroStartMs?.toString() ?: "none",
                                result.fadeOutMs,
                                result.bpm?.let { "%.1f".format(it) } ?: "none",
                                result.bpmConfidence,
                                result.firstBeatOffsetMs?.toString() ?: "none",
                            )
                    } else {
                        TrackAnalysisStore.markFailed(songId)
                    }
                    result
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TrackAnalysisStore.markFailed(songId)
                    Timber.tag(TAG).w(e, "Track analysis failed for %s", songId)
                    null
                } finally {
                    tempFile?.delete()
                    runCatching { Process.setThreadPriority(previousPriority) }
                }
            }
        }

    private suspend fun downloadToTemp(
        songId: String,
        url: String,
        headers: Map<String, String>,
    ): File? {
        val requestBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }
        val call = okHttpClient.newCall(requestBuilder.build())
        val temp = File.createTempFile("vivi_an_", ".tmp", context.cacheDir)
        return try {
            val response = call.execute()
            response.use { res ->
                if (!res.isSuccessful) {
                    temp.delete()
                    TrackAnalysisStore.markFailed(songId)
                    return null
                }
                val body = res.body ?: return null.also { temp.delete() }
                // Cap downloads at 24 MB so unusually long/high-bitrate streams don't waste data.
                val maxBytes = 24L * 1024L * 1024L
                body.byteStream().use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            yieldIfBuffering()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                call.cancel()
                                break
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
            }
            temp
        } catch (e: kotlinx.coroutines.CancellationException) {
            call.cancel()
            temp.delete()
            throw e
        } catch (e: Exception) {
            call.cancel()
            temp.delete()
            TrackAnalysisStore.markFailed(songId)
            Timber.tag(TAG).w(e, "Analysis fetch failed for %s", songId)
            null
        }
    }

    private suspend fun yieldIfBuffering() {
        var waited = 0
        while (isPlaybackBuffering() && waited < MAX_YIELD_MS) {
            coroutineContext.ensureActive()
            delay(YIELD_STEP_MS)
            waited += YIELD_STEP_MS.toInt()
        }
    }

    private suspend fun decodeAndMeasure(songId: String, path: String): TrackAnalysis? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            val trackIndex =
                (0 until extractor.trackCount).firstOrNull { index ->
                    val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)
                    mime?.startsWith("audio/") == true
                } ?: return null

            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val durationUs =
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    format.getLong(MediaFormat.KEY_DURATION)
                } else {
                    0L
                }
            val durationMs = durationUs / 1000L
            if (durationMs in 1 until MIN_DURATION_MS) return null

            extractor.selectTrack(trackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var sampleRate =
                if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else {
                    44100
                }
            var channelCount =
                if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else {
                    2
                }
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            var decimation = max(1, sampleRate / TARGET_SAMPLE_RATE)
            var effectiveRate = max(1, sampleRate / decimation)
            var onsetFrameSamples = max(1, effectiveRate / ONSET_FRAME_HZ)
            var sampleCounter = 0L
            var secEnergy = 0.0
            var secCount = 0
            var frameEnergy = 0.0
            var frameCount = 0
            var prevFrameRms = 0f
            val onsetEnvelope = ArrayList<Float>(18_000)
            val maxOnsetFrames = (TEMPO_ANALYSIS_WINDOW_MS / ONSET_FRAME_MS).toInt()
            val perSecondRms = ArrayList<Float>(240)

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val maxSeconds = MAX_DURATION_MS / 1000L

            while (!outputDone && perSecondRms.size < maxSeconds) {
                coroutineContext.ensureActive()
                yieldIfBuffering()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val read = extractor.readSampleData(inBuf, 0)
                            if (read < 0) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                        decimation = max(1, sampleRate / TARGET_SAMPLE_RATE)
                        effectiveRate = max(1, sampleRate / decimation)
                        onsetFrameSamples = max(1, effectiveRate / ONSET_FRAME_HZ)
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0 && channelCount > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)

                            val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
                            val bytesPerSample = if (isFloat) 4 else 2
                            val frameStride = channelCount * bytesPerSample
                            var pos = outBuf.position()
                            while (pos + frameStride <= outBuf.limit()) {
                                if (sampleCounter % decimation == 0L) {
                                    var sum = 0.0
                                    for (ch in 0 until channelCount) {
                                        val s =
                                            if (isFloat) {
                                                outBuf.getFloat(pos + ch * 4).toDouble()
                                            } else {
                                                outBuf.getShort(pos + ch * 2).toDouble() / 32768.0
                                            }
                                        sum += s
                                    }
                                    val mono = sum / channelCount
                                    val sq = mono * mono
                                    secEnergy += sq
                                    secCount++
                                    if (secCount >= effectiveRate) {
                                        perSecondRms.add(sqrt(secEnergy / secCount).toFloat())
                                        secEnergy = 0.0
                                        secCount = 0
                                    }
                                    if (onsetEnvelope.size < maxOnsetFrames) {
                                        frameEnergy += sq
                                        frameCount++
                                        if (frameCount >= onsetFrameSamples) {
                                            val frameRms = sqrt(frameEnergy / frameCount).toFloat()
                                            onsetEnvelope.add(
                                                (frameRms - prevFrameRms).coerceAtLeast(0f),
                                            )
                                            prevFrameRms = frameRms
                                            frameEnergy = 0.0
                                            frameCount = 0
                                        }
                                    }
                                }
                                sampleCounter++
                                pos += frameStride
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (secCount >= effectiveRate / 2) {
                perSecondRms.add(sqrt(secEnergy / secCount).toFloat())
            }
            if (perSecondRms.size < MIN_SECONDS) return null

            val totalDurationMs = if (durationMs > 0L) durationMs else perSecondRms.size * 1000L
            val tempo = estimateTempo(onsetEnvelope)
            return buildAnalysis(songId, totalDurationMs, perSecondRms, tempo)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    internal data class TempoEstimate(
        val bpm: Float,
        val confidence: Float,
        val firstBeatOffsetMs: Long,
    )

    internal fun buildAnalysis(
        songId: String,
        durationMs: Long,
        perSecondRms: List<Float>,
        tempo: TempoEstimate? = null,
    ): TrackAnalysis? {
        if (perSecondRms.isEmpty()) return null
        val peak = perSecondRms.maxOrNull() ?: return null
        if (peak <= 1e-4f) return null

        val normalized = perSecondRms.map { it / peak }
        val firstSoundSec =
            normalized.indexOfFirst { it > SILENT_THRESHOLD }.takeIf { it >= 0 } ?: 0
        val lastSoundSec =
            normalized.indexOfLast { it > SILENT_THRESHOLD }.takeIf { it >= 0 }
                ?: (normalized.size - 1)
        val firstSoundMs = (firstSoundSec * 1000L).coerceIn(0L, durationMs)
        val lastSoundMs = ((lastSoundSec + 1) * 1000L).coerceIn(firstSoundMs, durationMs)

        val bodySlice =
            normalized.subList(firstSoundSec, (lastSoundSec + 1).coerceAtMost(normalized.size))
        val sortedBody = bodySlice.sorted()
        val medianBody = sortedBody[sortedBody.size / 2].coerceAtLeast(SILENT_THRESHOLD)
        val quietLevel = medianBody * QUIET_RATIO

        // Quiet intro: leading seconds below 60% of median body energy.
        var introEndSec = firstSoundSec
        while (introEndSec < lastSoundSec && smoothedEnergy(normalized, introEndSec) < quietLevel) {
            introEndSec++
        }
        val quietIntroMs = ((introEndSec - firstSoundSec) * 1000L).coerceAtLeast(0L)

        // Outro / fade-out: trailing run below 60% of median body energy for >= 6s after >= 30s
        // body.
        var outroStartSec = lastSoundSec
        while (
            outroStartSec > firstSoundSec && smoothedEnergy(normalized, outroStartSec) < quietLevel
        ) {
            outroStartSec--
        }
        val outroLenSec = lastSoundSec - outroStartSec
        val bodyLenSec = outroStartSec - firstSoundSec
        val outroStartMs =
            if (outroLenSec >= MIN_OUTRO_SECONDS && bodyLenSec >= MIN_BODY_SECONDS) {
                (outroStartSec * 1000L).coerceIn(firstSoundMs, lastSoundMs)
            } else {
                null
            }
        val fadeOutMs =
            if (outroStartMs != null) (lastSoundMs - outroStartMs).coerceAtLeast(0L) else 0L

        return TrackAnalysis(
            songId = songId,
            durationMs = durationMs,
            firstSoundMs = firstSoundMs,
            lastSoundMs = lastSoundMs,
            outroStartMs = outroStartMs,
            fadeOutMs = fadeOutMs,
            quietIntroMs = quietIntroMs,
            bpm = tempo?.bpm,
            bpmConfidence = tempo?.confidence ?: 0f,
            firstBeatOffsetMs = tempo?.firstBeatOffsetMs,
        )
    }

    /**
     * Classical autocorrelation tempo estimator over a ~100 Hz onset-strength envelope. Targets
     * 70..180 BPM with mild preference for the 90..160 BPM octave band.
     */
    internal fun estimateTempo(onsets: List<Float>): TempoEstimate? {
        val frameHz = ONSET_FRAME_HZ.toFloat()
        val minLag = (frameHz * 60f / MAX_BPM).roundToInt()
        val maxLag = (frameHz * 60f / MIN_BPM).roundToInt()
        val n = onsets.size
        if (n < maxLag * 3) return null

        var sum = 0.0
        for (i in 0 until n) sum += onsets[i]
        val mean = (sum / n).toFloat()
        val centered = FloatArray(n) { onsets[it] - mean }

        val lagCount = maxLag - minLag + 1
        val rawScores = FloatArray(lagCount)
        var positiveSum = 0.0
        for (idx in 0 until lagCount) {
            val lag = minLag + idx
            val cnt = n - lag
            var acc = 0.0
            for (i in 0 until cnt) {
                acc += centered[i] * centered[i + lag]
            }
            val score = (acc / cnt).toFloat()
            rawScores[idx] = score
            if (score > 0f) positiveSum += score
        }

        val meanPositive = (positiveSum / lagCount).toFloat()
        if (meanPositive <= 1e-6f) return null

        var bestIdx = 0
        var bestWeighted = -1f
        for (idx in 0 until lagCount) {
            val lag = minLag + idx
            val bpm = frameHz * 60f / lag
            val octaveWeight = if (bpm in PREFERRED_MIN_BPM..PREFERRED_MAX_BPM) 1f else 0.88f
            val weighted = rawScores[idx] * octaveWeight
            if (weighted > bestWeighted) {
                bestWeighted = weighted
                bestIdx = idx
            }
        }

        val bestLag = minLag + bestIdx
        val bestRaw = rawScores[bestIdx]
        var refinedLag = bestLag.toFloat()
        if (bestIdx in 1 until lagCount - 1) {
            val y0 = rawScores[bestIdx - 1]
            val y1 = rawScores[bestIdx]
            val y2 = rawScores[bestIdx + 1]
            val denom = y0 - 2f * y1 + y2
            if (abs(denom) > 1e-9f) {
                val delta = 0.5f * (y0 - y2) / denom
                if (delta in -0.5f..0.5f) {
                    refinedLag = bestLag + delta
                }
            }
        }

        val bpm = (frameHz * 60f / refinedLag).coerceIn(MIN_BPM, MAX_BPM)
        val confidence = ((bestRaw / meanPositive - 1f) / 6f).coerceIn(0f, 1f)
        if (confidence < MIN_BPM_CONFIDENCE) return null

        var bestPhase = 0
        var bestPhaseSum = -1.0
        for (phase in 0 until bestLag) {
            var total = 0.0
            var i = phase
            while (i < n) {
                total += onsets[i]
                i += bestLag
            }
            if (total > bestPhaseSum) {
                bestPhaseSum = total
                bestPhase = phase
            }
        }
        val offsetMs = (bestPhase * ONSET_FRAME_MS).coerceIn(0L, 60_000L)
        return TempoEstimate(
            bpm = bpm,
            confidence = confidence,
            firstBeatOffsetMs = offsetMs,
        )
    }

    private fun smoothedEnergy(values: List<Float>, index: Int): Float {
        val from = (index - 1).coerceAtLeast(0)
        val to = (index + 1).coerceAtMost(values.lastIndex)
        var sum = 0f
        for (i in from..to) sum += values[i]
        return sum / (to - from + 1)
    }

    companion object {
        private const val TAG = "TrackAnalyzer"
        private const val TARGET_SAMPLE_RATE = 11_025
        private const val CODEC_TIMEOUT_US = 5_000L
        private const val YIELD_STEP_MS = 250L
        private const val MAX_YIELD_MS = 4_000
        private const val MIN_SECONDS = 20
        private const val MIN_DURATION_MS = 20_000L
        private const val MAX_DURATION_MS = 15L * 60L * 1000L
        private const val SILENT_THRESHOLD = 0.01f // -40 dB relative to track peak
        private const val QUIET_RATIO = 0.6f
        private const val MIN_OUTRO_SECONDS = 6
        private const val MIN_BODY_SECONDS = 30
        private const val ONSET_FRAME_HZ = 100
        private const val ONSET_FRAME_MS = 10L
        private const val TEMPO_ANALYSIS_WINDOW_MS = 120_000L
        private const val MIN_BPM = 70f
        private const val MAX_BPM = 180f
        private const val PREFERRED_MIN_BPM = 90f
        private const val PREFERRED_MAX_BPM = 160f
        private const val MIN_BPM_CONFIDENCE = 0.25f
    }
}
