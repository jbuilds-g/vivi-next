package com.music.vivi.models

import com.music.vivi.db.entities.Song
import com.music.vivi.db.entities.SongEntity
import com.music.vivi.utils.asPlaylist
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class SmartPlaylistTest {
    private val now = 1_800_000_000_000L
    private val day = 86400000L
    private val track =
        SmartPlaylistTrack("Song", listOf("Artist"), true, true, now - day, now - day, 5, true)

    @Test
    fun existingPlaylistsLoadWithoutLibraryDates() {
        val definition =
            Json.decodeFromString<SmartPlaylistDefinition>(
                """{"id":"existing","name":"Favorites","likedOnly":true}""",
            )
        assertTrue(definition.valid())
        assertTrue(definition.likedOnly)
        assertNull(definition.createdAt)
        assertNull(definition.updatedAt)
    }

    @Test
    fun playlistLibraryDatesSurviveStorage() {
        val definition =
            SmartPlaylistDefinition("id", "Favorites", createdAt = now - day, updatedAt = now)
        assertEquals(
            definition,
            Json.decodeFromString<SmartPlaylistDefinition>(Json.encodeToString(definition)),
        )
    }

    @Test
    fun combinesAllRules() {
        val rules =
            SmartPlaylistDefinition(
                "id",
                "Favorites",
                likedOnly = true,
                downloadedOnly = true,
                addedWithinDays = 3,
                listeningRule = SmartListeningRule.RECENT,
                listeningDays = 3,
                minPlays = 3,
                artist = "ART",
            )
        assertTrue(rules.matches(track, now))
        assertFalse(rules.matches(track.copy(downloaded = false), now))
        assertFalse(rules.matches(track.copy(lastPlayed = now - day * 4), now))
        assertFalse(rules.matches(track.copy(plays = 2), now))
        assertFalse(rules.matches(track.copy(artists = listOf("Other")), now))
    }

    @Test
    fun notRecentlyPlayedIncludesUnplayedLibraryTracks() {
        val rules =
            SmartPlaylistDefinition(
                "id",
                "Rediscover",
                listeningRule = SmartListeningRule.NOT_RECENT,
            )
        assertFalse(rules.matches(track, now))
        assertTrue(rules.matches(track.copy(lastPlayed = null), now))
        assertFalse(rules.matches(track.copy(lastPlayed = null, known = false), now))
    }

    @Test
    fun sortsAndValidatesLimits() {
        val rules = SmartPlaylistDefinition("id", "Top", order = SmartPlaylistOrder.MOST_PLAYED)
        assertTrue(rules.valid())
        assertFalse(rules.copy(limit = 0).valid())
        assertFalse(rules.copy(name = " ").valid())
        assertEquals(
            listOf(8, 5, 1),
            listOf(track.copy(plays = 1), track, track.copy(plays = 8))
                .sortedWith(rules.sortComparator())
                .map { it.plays },
        )
    }

    @Test
    fun aiLikedSelectionUsesRealUniqueSongsAndRespectsCount() {
        val definition =
            parseAiPlaylistPlan(
                    """{"name":"Liked picks","limit":2,"likedOnly":true,"randomize":true}""",
                )
                .definition("2 unique songs from my liked songs")
                .copy(randomSeed = 42)
        val tracks =
            listOf(
                "a" to track,
                "a" to track,
                "b" to track.copy(liked = false),
                "c" to track,
                "d" to track,
                "e" to track.copy(known = false),
            )
        val selected = definition.selectIds(tracks, now)
        assertEquals(2, selected.size)
        assertEquals(2, selected.distinct().size)
        assertTrue(selected.all { it in setOf("a", "c", "d") })
        assertEquals(selected, definition.selectIds(tracks.reversed(), now))
    }

    @Test
    fun explicitLikedCountOverridesIncorrectModelRules() {
        val plan =
            AiSmartPlaylistPlan("Picks", 99, artist = "Wrong")
                .enforceExplicitLikedCount("10 unique songs from my liked songs")
        assertEquals(10, plan.limit)
        assertTrue(plan.likedOnly)
        assertTrue(plan.randomize)
        assertTrue(plan.artist.isEmpty())
        assertFalse(plan.distinctArtists)
    }

    @Test
    fun semanticRankingOnlyResolvesEligibleCandidates() {
        val ids = resolveAiPlaylistRanking("""{"tracks":[3,2,2,0,99,1]}""", listOf("a", "b", "c"))
        assertEquals(listOf("c", "b", "a"), ids)
        val rules = SmartPlaylistDefinition("id", "AI picks", likedOnly = true, rankedSongIds = ids)
        assertEquals(
            listOf("c", "a"),
            rules.selectIds(
                listOf("a" to track, "b" to track.copy(liked = false), "c" to track, "d" to track),
                now,
            ),
        )
    }

    @Test
    fun distinctArtistsDoesNotRepeatAnArtist() {
        val rules = SmartPlaylistDefinition("id", "Variety", distinctArtists = true)
        assertEquals(
            listOf("a", "c"),
            rules.selectIds(
                listOf("a" to track, "b" to track, "c" to track.copy(artists = listOf("Other"))),
                now,
            ),
        )
    }

    @Test
    fun linkedAiPlaylistRoundTrips() {
        val definition =
            SmartPlaylistDefinition(
                "id",
                "AI",
                aiPrompt = "Liked songs",
                randomSeed = 42,
                rankedSongIds = listOf("a"),
                remotePlaylistId = "PL123",
                remoteManagedEntries = mapOf("a" to "set1"),
            )
        assertEquals(
            definition,
            Json.decodeFromString<SmartPlaylistDefinition>(Json.encodeToString(definition)),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun aiPlanRejectsInvalidCount() {
        parseAiPlaylistPlan("""{"name":"Invalid","limit":1001}""").definition("Too many")
    }

    @Test
    fun smartPlaylistPresentationUsesRealArtworkWithoutDatabaseMembership() {
        val definition =
            SmartPlaylistDefinition("smart", "Favorites", remotePlaylistId = "PL_remote")
        val songs =
            (1..5).map { i ->
                Song(SongEntity("song$i", "Song $i", thumbnailUrl = "cover$i"), emptyList())
            }
        val playlist = definition.asPlaylist(songs)
        assertEquals("smart", playlist.id)
        assertEquals("Favorites", playlist.title)
        assertEquals(5, playlist.songCount)
        assertEquals(listOf("cover1", "cover2", "cover3", "cover4"), playlist.thumbnails)
        assertFalse(playlist.playlist.isEditable)
        assertNull(playlist.playlist.browseId)
        assertTrue(definition.asPlaylist(emptyList()).thumbnails.isEmpty())
    }
}
