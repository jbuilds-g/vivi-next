package com.music.vivi.ui.screens.library

import com.music.vivi.constants.PlaylistSortType
import com.music.vivi.db.entities.Playlist
import com.music.vivi.db.entities.PlaylistEntity
import com.music.vivi.models.SmartPlaylistDefinition
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySmartPlaylistFilterTest {
    private val regular =
        Playlist(
            playlist = PlaylistEntity(id = "regular", name = "Mix", browseId = "PLregular"),
            songCount = 4,
            songThumbnails = emptyList(),
        )
    private val linked =
        Playlist(
            playlist = PlaylistEntity(id = "linked", name = "Mix", browseId = "VLPLlinked"),
            songCount = 99,
            songThumbnails = emptyList(),
        )
    private val smartA =
        SmartPlaylistDefinition(
            id = "a",
            name = "Mix A",
            createdAt = 100,
            updatedAt = 300,
            remotePlaylistId = "PLlinked",
        )
    private val smartB =
        SmartPlaylistDefinition(
            id = "b",
            name = "Mix B",
            createdAt = 200,
            updatedAt = 100,
        )
    private val counts = mapOf("a" to 9, "b" to 2)

    private fun filter(
        type: PlaylistSortType,
        descending: Boolean = false,
        smartOnly: Boolean = false,
        query: String = "mix",
    ) =
        filterLibraryPlaylists(
            listOf(regular, linked),
            listOf(smartA, smartB),
            counts,
            query,
            type,
            descending,
            smartOnly,
        )

    @Test
    fun smartOnlyRespectsSearchAndNameSort() {
        assertEquals(listOf(smartB, smartA), filter(PlaylistSortType.NAME, true, true))
        assertEquals(
            listOf(smartA),
            filter(PlaylistSortType.NAME, smartOnly = true, query = " MIX A "),
        )
        assertEquals(
            emptyList<Any>(),
            filter(PlaylistSortType.NAME, smartOnly = true, query = "missing"),
        )
    }

    @Test
    fun smartOnlyRespectsDateSorts() {
        assertEquals(listOf(smartB, smartA), filter(PlaylistSortType.CREATE_DATE, true, true))
        assertEquals(
            listOf(smartB, smartA),
            filter(PlaylistSortType.LAST_UPDATED, smartOnly = true),
        )
    }

    @Test
    fun countSortUsesMatchingTracksAndHidesLinkedCopies() {
        assertEquals(listOf(smartB, regular, smartA), filter(PlaylistSortType.SONG_COUNT))
        assertEquals(listOf(smartA, regular, smartB), filter(PlaylistSortType.SONG_COUNT, true))
        assertEquals(listOf(smartA, smartB), filter(PlaylistSortType.SONG_COUNT, true, true))
    }
}
