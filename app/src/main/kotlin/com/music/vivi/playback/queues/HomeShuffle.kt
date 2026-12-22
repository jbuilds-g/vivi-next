package com.music.vivi.playback.queues

import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem

internal fun YTItem.homeShuffleEndpoint(): WatchEndpoint? =
    when (this) {
        is SongItem -> WatchEndpoint(videoId = id)
        is AlbumItem -> WatchEndpoint(playlistId = playlistId)
        is ArtistItem ->
            listOf(radioEndpoint, shuffleEndpoint, playEndpoint).firstOrNull { it.isPlayable() }
        is PlaylistItem ->
            listOf(playEndpoint, shuffleEndpoint, radioEndpoint).firstOrNull { it.isPlayable() }
    }?.takeIf { it.isPlayable() }

private fun WatchEndpoint?.isPlayable() =
    this != null && (!videoId.isNullOrBlank() || !playlistId.isNullOrBlank())
