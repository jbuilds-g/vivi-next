package com.music.vivi.utils

import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class MusicBlocksTest {
    private val blocks =
        MusicBlocks(songs = mapOf("song" to "Title"), artists = mapOf("blocked" to "Artist"))

    @Test
    fun exactIdsAndCollaboratorsAreBlocked() {
        assertTrue(blocks.blocksSong("song", emptyList()))
        assertTrue(blocks.blocksSong("other", listOf(null, "allowed", "blocked")))
        assertFalse(blocks.blocksSong("song2", listOf("blocked2", null)))
    }

    @Test
    fun recommendationsWithMatchingArtistAreFiltered() {
        val songs =
            listOf(
                SongItem("a", "Title", listOf(Artist("Artist", "blocked")), thumbnail = ""),
                SongItem("b", "Title", listOf(Artist("Artist", "unrelated")), thumbnail = ""),
            )
        assertEquals(listOf("b"), songs.filterPersonalRecommendations(blocks).map { it.id })
    }

    @Test
    fun roundTripsAndRecoversFromInvalidData() {
        assertEquals(blocks, PersonalMusicBlocks.decode(Json.encodeToString(blocks)))
        assertEquals(MusicBlocks(), PersonalMusicBlocks.decode("not JSON"))
    }
}
