package com.music.vivi.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryBackupTest {
    @Test
    fun restoreQuotesReservedAlbumColumnsAndBindsEveryValue() {
        assertEquals(
            """INSERT OR ABORT INTO "song_album_map" ("songId", "albumId", "index") VALUES (?, ?, ?)""",
            LibraryBackup.insertSql("song_album_map", arrayOf("songId", "albumId", "index")),
        )
        assertEquals(
            """INSERT OR ABORT INTO "album_artist_map" ("albumId", "artistId", "order") VALUES (?, ?, ?)""",
            LibraryBackup.insertSql("album_artist_map", arrayOf("albumId", "artistId", "order")),
        )
    }

    @Test
    fun restoreEscapesEmbeddedIdentifierQuotes() {
        assertEquals(
            """INSERT OR ABORT INTO "tracks" ("a""b") VALUES (?)""",
            LibraryBackup.insertSql("tracks", arrayOf("a\"b")),
        )
    }
}
