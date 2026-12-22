package com.music.vivi.models

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SmartPlaylistTest {
    private val now = 1_800_000_000_000L
    private val day = 86400000L
    private val track = SmartPlaylistTrack("Song", listOf("Artist"), true, true, now - day, now - day, 5, true)

    @Test fun existingPlaylistsLoadWithoutLibraryDates() {
        val definition = Json.decodeFromString<SmartPlaylistDefinition>(
            """{"id":"existing","name":"Favorites","likedOnly":true}"""
        )
        assertTrue(definition.valid())
        assertTrue(definition.likedOnly)
        assertNull(definition.createdAt)
        assertNull(definition.updatedAt)
    }

    @Test fun playlistLibraryDatesSurviveStorage() {
        val definition = SmartPlaylistDefinition("id", "Favorites", createdAt = now - day, updatedAt = now)
        assertEquals(definition, Json.decodeFromString<SmartPlaylistDefinition>(Json.encodeToString(definition)))
    }

    @Test fun combinesAllRules() {
        val rules = SmartPlaylistDefinition("id", "Favorites", likedOnly = true, downloadedOnly = true,
            addedWithinDays = 3, listeningRule = SmartListeningRule.RECENT, listeningDays = 3,
            minPlays = 3, artist = "ART")
        assertTrue(rules.matches(track, now))
        assertFalse(rules.matches(track.copy(downloaded = false), now))
        assertFalse(rules.matches(track.copy(lastPlayed = now - day * 4), now))
        assertFalse(rules.matches(track.copy(plays = 2), now))
        assertFalse(rules.matches(track.copy(artists = listOf("Other")), now))
    }

    @Test fun notRecentlyPlayedIncludesUnplayedLibraryTracks() {
        val rules = SmartPlaylistDefinition("id", "Rediscover", listeningRule = SmartListeningRule.NOT_RECENT)
        assertFalse(rules.matches(track, now))
        assertTrue(rules.matches(track.copy(lastPlayed = null), now))
        assertFalse(rules.matches(track.copy(lastPlayed = null, known = false), now))
    }

    @Test fun sortsAndValidatesLimits() {
        val rules = SmartPlaylistDefinition("id", "Top", order = SmartPlaylistOrder.MOST_PLAYED)
        assertTrue(rules.valid())
        assertFalse(rules.copy(limit = 0).valid())
        assertFalse(rules.copy(name = " ").valid())
        assertEquals(listOf(8, 5, 1), listOf(track.copy(plays = 1), track, track.copy(plays = 8))
            .sortedWith(rules.sortComparator()).map { it.plays })
    }
}
