package com.music.lrclib

internal fun levenshteinDistance(first: String, second: String): Int {
    val shorter = if (first.length <= second.length) first else second
    val longer = if (first.length <= second.length) second else first
    if (shorter.isEmpty()) return longer.length

    var previous = IntArray(shorter.length + 1) { it }
    var current = IntArray(shorter.length + 1)
    for (row in longer.indices) {
        current[0] = row + 1
        for (column in shorter.indices) {
            val replacement = if (longer[row] == shorter[column]) 0 else 1
            current[column + 1] =
                minOf(previous[column + 1] + 1, current[column] + 1, previous[column] + replacement)
        }
        val swap = previous
        previous = current
        current = swap
    }
    return previous[shorter.length]
}
