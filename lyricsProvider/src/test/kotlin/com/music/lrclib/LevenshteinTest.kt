package com.music.lrclib

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class LevenshteinTest {
    @Test
    fun rollingRowsMatchTheMatrixForMultilingualMetadata() {
        val fixtures =
            listOf(
                "",
                "東京",
                "Á",
                "Á",
                "موسيقى",
                "เพลง",
                "ночь",
                "old recording",
                "🎵",
                "track".repeat(200),
            )
        for (first in fixtures) for (second in fixtures) {
            assertEquals(matrixDistance(first, second), levenshteinDistance(first, second))
        }
        val random = Random(47)
        repeat(500) {
            val alphabet = "abéक字ع"
            val first = CharArray(random.nextInt(30)) { alphabet.random(random) }.concatToString()
            val second = CharArray(random.nextInt(30)) { alphabet.random(random) }.concatToString()
            assertEquals(matrixDistance(first, second), levenshteinDistance(first, second))
        }
    }

    private fun matrixDistance(first: String, second: String): Int {
        val cells =
            Array(first.length + 1) { row -> IntArray(second.length + 1).also { it[0] = row } }
        cells[0].indices.forEach { cells[0][it] = it }
        for (i in first.indices) for (j in second.indices) {
            cells[i + 1][j + 1] =
                minOf(
                    cells[i][j + 1] + 1,
                    cells[i + 1][j] + 1,
                    cells[i][j] + if (first[i] == second[j]) 0 else 1,
                )
        }
        return cells[first.length][second.length]
    }
}
