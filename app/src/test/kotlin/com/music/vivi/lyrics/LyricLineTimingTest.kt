package com.music.vivi.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LyricLineTimingTest {
    @Test
    fun activeIntervalsKeepOverlapsAndResolveBackwardSeeks() {
        val lines =
            listOf(
                LyricsEntry.HEAD_LYRICS_ENTRY,
                LyricsEntry(1000, "lead", listOf(WordTimestamp("lead", 1.0, 2.0))),
                LyricsEntry(
                    1500,
                    "background",
                    listOf(WordTimestamp("background", 1.5, 2.8)),
                    isBackground = true,
                ),
                LyricsEntry(2400, "second lead", listOf(WordTimestamp("second lead", 2.4, 3.0))),
            )
        val cursor = LyricLineTiming(lines).ActiveLines()
        assertEquals(emptySet<Int>(), cursor.at(500))
        assertEquals(setOf(1), cursor.at(1200))
        val overlap = cursor.at(1600)
        assertEquals(setOf(1, 2), overlap)
        assertSame(overlap, cursor.at(1700))
        assertEquals(setOf(1, 2), cursor.at(2100))
        assertEquals(setOf(1, 2, 3), cursor.at(2500))
        assertEquals(setOf(3), cursor.at(2801))
        assertEquals(emptySet<Int>(), cursor.at(3001))
        assertEquals(setOf(1, 2), cursor.at(1700))
    }

    @Test
    fun plainLinesPreferTheLatestLeadAndKeepThePreviousLookahead() {
        val index =
            LyricLineTiming(
                listOf(
                    LyricsEntry.HEAD_LYRICS_ENTRY,
                    LyricsEntry(1000, "first"),
                    LyricsEntry(3000, "second"),
                    LyricsEntry(3000, "same start"),
                ),
            )
        val active = index.ActiveLines()
        assertEquals(setOf(1), active.at(2999))
        assertEquals(setOf(2, 3), active.at(3000))
        assertEquals(setOf(3), active.at(3001))
        assertEquals(0, index.currentLineAt(700))
        assertEquals(1, index.currentLineAt(701))
        assertEquals(1, index.currentLineAt(2700))
        assertEquals(3, index.currentLineAt(2701))
    }

    @Test
    fun anOutOfOrderTimestampDoesNotHideAnEarlierVisibleLine() {
        val timing =
            LyricLineTiming(
                listOf(
                    LyricsEntry(3000, "first", listOf(WordTimestamp("first", 3.0, 4.0))),
                    LyricsEntry(1000, "second", listOf(WordTimestamp("second", 1.0, 4.0))),
                ),
            )
        val active = timing.ActiveLines()
        assertEquals(emptySet<Int>(), active.at(2000))
        assertEquals(setOf(0, 1), active.at(3000))
        assertEquals(-1, timing.currentLineAt(2500))
    }
}
