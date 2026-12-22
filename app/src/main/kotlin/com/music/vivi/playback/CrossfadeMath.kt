package com.music.vivi.playback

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
