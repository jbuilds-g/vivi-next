package com.music.vivi.playback

import com.music.vivi.constants.TransitionMode
import com.music.vivi.constants.TransitionStyle
import com.music.vivi.playback.analysis.TrackAnalysis
import kotlin.math.abs

internal data class AlbumTrack(
    val id: String?,
    val title: CharSequence?,
    val artist: CharSequence?,
    val number: Int?,
)

internal object CrossfadeMath {
    // Older sliders saved fractional seconds but displayed the integer part.
    fun durationSeconds(saved: Float): Int = saved.toInt().coerceIn(1, 15)

    fun gapless(a: AlbumTrack, b: AlbumTrack): Boolean {
        if (a.number != null && b.number != null && b.number != a.number + 1) return false
        if (!a.id.isNullOrBlank() && !b.id.isNullOrBlank()) return a.id == b.id
        return !a.title.isNullOrBlank() &&
            a.title == b.title &&
            (a.artist == null || b.artist == null || a.artist == b.artist)
    }

    fun abortStall(stalledMs: Long, remaining: Long, terminal: Boolean) =
        terminal || stalledMs >= 4000 || remaining < 150

    fun window(requested: Long, outgoing: Long, incoming: Long): Long =
        minOf(requested, outgoing / 3, if (incoming > 0) incoming / 3 else requested)

    /**
     * Computes an adaptive transition duration in `[1_500, 12_000]` ms using cached fade-out,
     * outro, and quiet-intro metadata. Falls back identically to [window] when unanalyzed.
     */
    fun adaptiveWindow(
        requested: Long,
        outgoingDuration: Long,
        incomingDuration: Long,
        outAnalysis: TrackAnalysis?,
        inAnalysis: TrackAnalysis?,
    ): Long {
        val base = window(requested, outgoingDuration, incomingDuration)
        if (outAnalysis == null && inAnalysis == null) return base

        val outFade = outAnalysis?.fadeOutMs ?: 0L
        val inIntro = inAnalysis?.quietIntroMs ?: 0L
        val candidate =
            when {
                outFade >= 2_000L && inIntro >= 1_500L -> maxOf(outFade, inIntro)
                outFade >= 2_000L -> outFade
                inIntro >= 2_000L -> inIntro.coerceAtMost(6_000L)
                else -> requested
            }
        val bounded = candidate.coerceIn(1_500L, 12_000L)
        return minOf(
            bounded,
            outgoingDuration / 3,
            if (incomingDuration > 0) incomingDuration / 3 else bounded,
        )
    }

    /** Prevents overlapping dual-player gains from exceeding full scale when unnormalized. */
    fun fullScale(outGain: Float, inGain: Float): Pair<Float, Float> {
        val o = outGain.coerceIn(0f, 1f)
        val i = inGain.coerceIn(0f, 1f)
        val sum = o + i
        return if (sum > 1f) (o / sum) to (i / sum) else o to i
    }

    fun waitMs(remaining: Long, window: Long, speed: Float): Long =
        ((remaining - window) / speed.coerceAtLeast(0.1f)).toLong().coerceIn(16L, 1000L)

    // Leave 100 ms of wall time to retire the muted player before its playlist advances.
    fun untilHandoff(remaining: Long, speed: Float): Long =
        (remaining - (100 * speed).toLong()).coerceAtLeast(0L)

    fun progress(
        previous: Float,
        elapsed: Long,
        duration: Long,
        remaining: Long,
        tempo: Float = 1f,
    ): Float {
        if (remaining <= 0) return 1f
        // Beat matching changes the incoming clock, not the length of the fade.
        val step = elapsed / tempo
        val catchUp = (1f - previous) * step / (remaining + step)
        return (previous + maxOf(step / duration, catchUp)).coerceAtMost(1f)
    }

    fun balance(a: MixMeter, b: MixMeter, normalized: Boolean): Float {
        val quietOut = a.quietMs >= 350
        val quietIn = b.quietMs >= 100
        val outLevel = a.level
        val inLevel = b.level
        return when {
            quietIn && quietOut -> 0f
            quietIn -> 0.1f
            quietOut -> -0.1f
            normalized || outLevel <= 200 || inLevel <= 200 -> 0f
            else -> ((inLevel - outLevel) / (inLevel + outLevel)).coerceIn(-0.1f, 0.1f)
        }
    }

    // Bias the overlap only. Both ends still land exactly on the selected curve.
    fun gain(base: Float, other: Float, balance: Float): Float =
        base * (1f + balance * other * other)

    fun stallMix(previous: Float, stalled: Boolean, elapsed: Long, remainingMs: Float): Float {
        if (stalled) return (previous + elapsed / 250f).coerceAtMost(1f)
        if (remainingMs <= 0f) return 0f
        val catchUp = previous * elapsed / (remainingMs + elapsed)
        return (previous - maxOf(elapsed / 250f, catchUp)).coerceAtLeast(0f)
    }

    fun beatSpeed(a: Beat?, b: Beat?): Float {
        if (a == null || b == null || abs(a.period - b.period) > a.period * 0.03f) return 1f
        val phase = (a.age - b.age + a.period * 2.5f) % a.period - a.period / 2f
        return (b.period.toFloat() / a.period + phase / 2500f).coerceIn(0.97f, 1.03f)
    }

    /** Projects an offline [TrackAnalysis] BPM/offset into a live [Beat] at [positionMs]. */
    fun beatFromAnalysis(
        analysis: TrackAnalysis?,
        positionMs: Long,
        minConfidence: Float = 0.35f,
    ): Beat? {
        val bpm = analysis?.bpm ?: return null
        if (bpm <= 0f || analysis.bpmConfidence < minConfidence) return null
        val period = (60_000f / bpm).toLong().coerceAtLeast(1L)
        val offset = (analysis.firstBeatOffsetMs ?: 0L).coerceAtLeast(0L)
        val age = ((positionMs - offset) % period + period) % period
        return Beat(period = period, age = age)
    }

    /**
     * Phase 2 beat-matching speed target. Prefers live [MixMeter] beats when both are locked;
     * otherwise anchors to high-confidence offline BPM/offset metadata with a ±6% pitch-preserved
     * nudge (including half/double-time octave folding).
     */
    fun beatSpeedWithAnalysis(
        liveOut: Beat?,
        liveIn: Beat?,
        outAnalysis: TrackAnalysis?,
        outPositionMs: Long,
        inAnalysis: TrackAnalysis?,
        inPositionMs: Long,
    ): Float {
        if (liveOut != null && liveIn != null) return beatSpeed(liveOut, liveIn)
        val a = liveOut ?: beatFromAnalysis(outAnalysis, outPositionMs) ?: return 1f
        val rawB = liveIn ?: beatFromAnalysis(inAnalysis, inPositionMs) ?: return 1f
        // Fold half/double-time period differences into the nearest octave relative to outgoing.
        val b =
            when {
                rawB.period > a.period * 1.8f ->
                    rawB.copy(
                        period = rawB.period / 2,
                        age = rawB.age % (rawB.period / 2).coerceAtLeast(1L),
                    )
                rawB.period < a.period * 0.55f -> rawB.copy(period = rawB.period * 2)
                else -> rawB
            }
        if (abs(a.period - b.period) > a.period * 0.06f) return 1f
        val phase = (a.age - b.age + a.period * 2.5f) % a.period - a.period / 2f
        return (b.period.toFloat() / a.period + phase / 2500f).coerceIn(0.94f, 1.06f)
    }

    /**
     * Beat matching is derived from the transition mode, not a separate setting: it is on for
     * [TransitionMode.SMART], [TransitionMode.ADAPTIVE] and [TransitionMode.AUTOMIX], and off
     * for [TransitionMode.STANDARD].
     */
    fun beatMatchingEnabled(mode: TransitionMode): Boolean = mode != TransitionMode.STANDARD

    /**
     * Beat-matching speed target for [mode]. In [TransitionMode.STANDARD] the incoming player is
     * never nudged off the user's base speed. In the other modes, live beats are limited to ±3%
     * ([beatSpeed]) and analysis-anchored matching to ±6% ([beatSpeedWithAnalysis], gated by
     * `bpmConfidence` in [beatFromAnalysis]); both are applied pitch-preserved by the caller via
     * `PlaybackParameters.withSpeed`.
     */
    fun beatMatchingTarget(
        mode: TransitionMode,
        liveOut: Beat?,
        liveIn: Beat?,
        outAnalysis: TrackAnalysis?,
        outPositionMs: Long,
        inAnalysis: TrackAnalysis?,
        inPositionMs: Long,
    ): Float =
        if (!beatMatchingEnabled(mode)) 1f
        else
            beatSpeedWithAnalysis(
                liveOut,
                liveIn,
                outAnalysis,
                outPositionMs,
                inAnalysis,
                inPositionMs,
            )

    /**
     * Resolves the effective join for a transition. [TransitionStyle] only applies under
     * [TransitionMode.AUTOMIX]: every other mode always blends, whatever style was saved while
     * Automix was selected. Under Automix, explicit [TransitionStyle.BLEND] and
     * [TransitionStyle.CUT] are honored as-is. [TransitionStyle.AUTO] uses cached analysis:
     * a clean cut when both tracks have hard edges (the outgoing track ends at full level with no
     * fade-out or outro tail and the incoming track starts at full level with no quiet intro),
     * or when confidently detected tempos are too far apart to blend and the incoming track
     * starts hard. Everything else — including unanalyzed tracks — blends.
     */
    fun resolveTransitionStyle(
        mode: TransitionMode,
        style: TransitionStyle,
        outAnalysis: TrackAnalysis?,
        inAnalysis: TrackAnalysis?,
    ): TransitionStyle {
        if (mode != TransitionMode.AUTOMIX) return TransitionStyle.BLEND
        if (style != TransitionStyle.AUTO) return style
        if (outAnalysis == null || inAnalysis == null) return TransitionStyle.BLEND

        val outroTailMs =
            outAnalysis.outroStartMs?.let { (outAnalysis.durationMs - it).coerceAtLeast(0L) }
        val hardEnd = outAnalysis.fadeOutMs < 400L && (outroTailMs == null || outroTailMs < 1_500L)
        val hardStart = inAnalysis.quietIntroMs < 400L && inAnalysis.firstSoundMs < 1_000L
        if (hardEnd && hardStart) return TransitionStyle.CUT

        val outBpm = outAnalysis.bpm
        val inBpm = inAnalysis.bpm
        if (
            hardStart &&
                outBpm != null &&
                inBpm != null &&
                outBpm > 0f &&
                inBpm > 0f &&
                outAnalysis.bpmConfidence >= 0.35f &&
                inAnalysis.bpmConfidence >= 0.35f
        ) {
            // Fold half/double-time so octave-related tempos still count as close.
            var ratio = inBpm / outBpm
            while (ratio > 1.414f) ratio /= 2f
            while (ratio < 0.707f) ratio *= 2f
            if (abs(ratio - 1f) > 0.12f) return TransitionStyle.CUT
        }
        return TransitionStyle.BLEND
    }

    /**
     * Style for a manual skip: a clean cut only when Automix is set to [TransitionStyle.CUT];
     * every other mode/style combination blends, so a saved Cut never leaks into other modes.
     */
    fun manualTransitionStyle(mode: TransitionMode, style: TransitionStyle): TransitionStyle =
        if (mode == TransitionMode.AUTOMIX && style == TransitionStyle.CUT) TransitionStyle.CUT
        else TransitionStyle.BLEND

    /**
     * Moves a beat-matching [correction] factor smoothly back toward `1f` (the user's base
     * speed) at the same gentle rate used to apply it: at most 1% per 150 ms. Used to settle
     * playback speed after handoff and on every interrupted-transition path so the incoming
     * player never stays off-speed.
     */
    fun settleCorrection(correction: Float, elapsedMs: Long): Float {
        if (correction == 1f || elapsedMs <= 0L) return correction
        val step = elapsedMs / 15_000f
        return when {
            correction > 1f -> maxOf(1f, correction - step)
            else -> minOf(1f, correction + step)
        }
    }
}

internal data class Beat(val period: Long, val age: Long)

// Single audio-thread writer. Only publish measurements at 10 ms boundaries.
internal class MixMeter {
    @Volatile
    var quietMs = 0L
        private set

    @Volatile
    var level = 0f
        private set

    @Volatile
    var beat: Beat? = null
        private set

    private var time = 0L
    private var lastOnset = -1000L
    private var period = 0L
    private var matches = 0
    private var count = 0
    private var energy = 0L
    private var previous = 0f

    fun sample(value: Int, rate: Int) {
        energy += value.toLong() * value
        if (++count < rate / 100) return
        val rms = kotlin.math.sqrt(energy.toFloat() / count)
        count = 0
        energy = 0
        time += 10
        quietMs = if (rms < 100f) quietMs + 10 else 0
        val interval = time - lastOnset
        if (interval >= 280 && rms > maxOf(900f, previous * 2f, level * 1.5f)) {
            matches = if (interval in 300L..850L && abs(interval - period) <= 20) matches + 1 else 0
            period = interval
            lastOnset = time
        }
        beat =
            if (matches >= 2 && time - lastOnset <= period) Beat(period, time - lastOnset) else null
        level += (rms - level) * 0.05f
        previous = rms
    }
}
