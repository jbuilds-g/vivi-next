package com.music.vivi.playback

import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.vivi.playback.queues.homeShuffleEndpoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeShuffleTest {
    @Test
    fun skipsUnplayableRecommendationsAndUsesFallbackEndpoints() {
        val radio = WatchEndpoint(playlistId = "radio")
        val artist =
            ArtistItem(
                id = "artist",
                title = "Artist",
                thumbnail = null,
                shuffleEndpoint = radio,
                radioEndpoint = WatchEndpoint(),
            )
        assertEquals(radio, artist.homeShuffleEndpoint())
        assertNull(artist.copy(shuffleEndpoint = null).homeShuffleEndpoint())
        val playlist =
            PlaylistItem(
                id = "list",
                title = "List",
                author = null,
                songCountText = null,
                thumbnail = null,
                playEndpoint = null,
                shuffleEndpoint = radio,
                radioEndpoint = null,
            )
        assertEquals(radio, playlist.homeShuffleEndpoint())
        assertNull(playlist.copy(shuffleEndpoint = null).homeShuffleEndpoint())
    }

    @Test
    fun songsAndAlbumsRequireNonemptyIds() {
        val song = SongItem(id = "song", title = "Song", artists = emptyList(), thumbnail = "")
        val album =
            AlbumItem(
                browseId = "album",
                playlistId = "playlist",
                title = "Album",
                artists = emptyList(),
                thumbnail = "",
            )
        assertEquals(WatchEndpoint(videoId = "song"), song.homeShuffleEndpoint())
        assertNull(song.copy(id = "").homeShuffleEndpoint())
        assertEquals(WatchEndpoint(playlistId = "playlist"), album.homeShuffleEndpoint())
        assertNull(album.copy(playlistId = "").homeShuffleEndpoint())
    }
}
