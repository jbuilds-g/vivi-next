package com.music.vivi.lyrics

/** Indexes line boundaries once per lyrics result, including overlapping background vocals. */
internal class LyricLineTiming(private val lines: List<LyricsEntry>) {
    val hasWordTimings = lines.any { !it.words.isNullOrEmpty() }
    private val starts = LongArray(lines.size)
    private val ends = LongArray(lines.size)
    private val longestEnd = LongArray(lines.size)
    private val leadLine = IntArray(lines.size)
    private val boundaries: LongArray

    init {
        var priorStart = Long.MIN_VALUE
        var maxEnd = Long.MIN_VALUE
        var mainLine = -1
        val changes = ArrayList<Long>(lines.size * 2)
        lines.forEachIndexed { i, line ->
            priorStart = maxOf(priorStart, line.time)
            starts[i] = priorStart
            val end =
                line.words?.lastOrNull()?.let { (it.endTime * 1000).toLong() }
                    ?: lines.getOrNull(i + 1)?.time
                    ?: Long.MAX_VALUE
            ends[i] =
                if ((line.time == 0L && line.text.isEmpty()) || end < starts[i]) Long.MIN_VALUE
                else end
            maxEnd = maxOf(maxEnd, ends[i])
            longestEnd[i] = maxEnd
            leadLine[i] = if (line.isBackground) mainLine else -1
            if (!line.isBackground) mainLine = i
            if (ends[i] != Long.MIN_VALUE) {
                changes += starts[i]
                if (end != Long.MAX_VALUE) changes += end + 1
            }
        }
        boundaries = changes.distinct().sorted().toLongArray()
    }

    fun currentLineAt(position: Long): Int =
        insertionIndex(
            starts,
            position.coerceAtMost(Long.MAX_VALUE - 300) + 300,
            inclusive = false,
        ) - 1

    inner class ActiveLines {
        private var lastWindow = -1
        private var active: Set<Int> = emptySet()

        fun at(position: Long): Set<Int> {
            val window = insertionIndex(boundaries, position)
            if (window == lastWindow) return active
            lastWindow = window

            val matches = mutableSetOf<Int>()
            var i = insertionIndex(starts, position) - 1
            while (i >= 0 && longestEnd[i] >= position) {
                if (ends[i] != Long.MIN_VALUE && ends[i] >= position) matches += i
                i--
            }
            if (!hasWordTimings) {
                val latestMainStart =
                    matches
                        .asSequence()
                        .filterNot { lines[it].isBackground }
                        .maxOfOrNull { lines[it].time }
                if (latestMainStart != null) {
                    matches.removeAll {
                        !lines[it].isBackground && lines[it].time < latestMainStart
                    }
                }
            }
            val leadLines = matches.mapNotNull { leadLine[it].takeIf { lead -> lead >= 0 } }
            matches.addAll(leadLines)
            active = matches
            return active
        }
    }

    private fun insertionIndex(values: LongArray, value: Long, inclusive: Boolean = true): Int {
        var low = 0
        var high = values.size
        while (low < high) {
            val middle = low + (high - low) / 2
            if (values[middle] < value || (inclusive && values[middle] == value)) low = middle + 1
            else high = middle
        }
        return low
    }
}
