package com.music.vivi.playback.queues

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartShuffleTest {
    @Test
    fun preservesEveryTrackAndSpreadsArtists() {
        val tracks = (0..8).map { ShuffleTrack(it, "song$it", listOf("a", "b", "c")[it % 3]) }
        val result = smartShuffle(tracks, "a", emptySet(), Random(41))
        assertEquals(tracks.map { it.index }.sorted(), result.map { it.index }.sorted())
        assertTrue(result.first().artist != "a")
        assertTrue(result.zipWithNext().all { (a, b) -> a.artist != b.artist })
    }

    @Test
    fun prioritizesUnplayedTracksWhenPossible() {
        val tracks =
            listOf(
                ShuffleTrack(0, "recent", "a"),
                ShuffleTrack(1, "fresh1", "b"),
                ShuffleTrack(2, "fresh2", "c"),
            )
        val result = smartShuffle(tracks, null, setOf("recent"), Random(2))
        assertEquals("recent", result.last().id)
    }

    @Test
    fun handlesEmptyAndSingleArtistQueuesWithoutLosingDuplicates() {
        assertTrue(smartShuffle(emptyList(), null, emptySet()).isEmpty())
        val tracks = (0..4).map { ShuffleTrack(it, "same", "artist") }
        val result = smartShuffle(tracks, "artist", setOf("same"), Random(3))
        assertEquals((0..4).toList(), result.map { it.index }.sorted())
    }
}
