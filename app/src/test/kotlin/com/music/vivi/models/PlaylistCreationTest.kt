package com.music.vivi.models

import com.music.vivi.db.entities.PlaylistEntity
import com.music.vivi.db.entities.PlaylistSongMap
import com.music.vivi.ui.component.canLinkNewPlaylist
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class PlaylistCreationTest {
    private val original =
        PlaylistEntity(id = "local", name = "New playlist", bookmarkedAt = LocalDateTime.now())
    private val row =
        PlaylistSongMap(id = 1, playlistId = original.id, songId = "track", position = 0)

    @Test
    fun backgroundLinkDoesNotOverwriteLocalEdits() {
        val rows = listOf(row)
        assertTrue(canLinkNewPlaylist(original, original, rows, rows))
        assertFalse(canLinkNewPlaylist(original.copy(name = "New name"), original, rows, rows))
        assertFalse(canLinkNewPlaylist(original.copy(browseId = "other"), original, rows, rows))
        assertFalse(canLinkNewPlaylist(original, original, emptyList(), rows))
        assertFalse(canLinkNewPlaylist(original, original, rows + row.copy(id = 2), rows))
    }
}
