/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.extensions

import com.music.innertube.models.AiChannelFilter
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.ArtistEntity
import com.music.vivi.db.entities.LocalItem
import com.music.vivi.db.entities.Playlist
import com.music.vivi.db.entities.Song

fun <T> List<T>.reversed(reversed: Boolean) = if (reversed) asReversed() else this

fun <T> MutableList<T>.move(
    fromIndex: Int,
    toIndex: Int,
): MutableList<T> {
    add(toIndex, removeAt(fromIndex))
    return this
}

fun <T : Any> List<T>.mergeNearbyElements(
    key: (T) -> Any = { it },
    merge: (first: T, second: T) -> T = { first, _ -> first },
): List<T> {
    if (isEmpty()) return emptyList()

    val mergedList = mutableListOf<T>()
    var currentItem = this[0]

    for (i in 1 until size) {
        val nextItem = this[i]
        if (key(currentItem) == key(nextItem)) {
            currentItem = merge(currentItem, nextItem)
        } else {
            mergedList.add(currentItem)
            currentItem = nextItem
        }
    }
    mergedList.add(currentItem)

    return mergedList
}

fun AiChannelFilter.blocks(artist: ArtistEntity) =
    matches(artist.id, artist.name) || matches(artist.channelId, "")

fun List<Song>.filterExplicit(enabled: Boolean = true): List<Song> {
    val ai = AiChannelFilter.active.value
    if (!enabled && ai == null) return this
    return filterNot { (enabled && it.song.explicit) || (ai != null && it.artists.any(ai::blocks)) }
}

// Extension function to filter video songs for local Song entities
fun List<Song>.filterVideoSongs(enabled: Boolean = true) =
    if (enabled) {
        filter { !it.song.isVideo }
    } else {
        this
    }

// Extension function to filter explicit content for local Album entities
fun List<Album>.filterExplicitAlbums(enabled: Boolean = true): List<Album> {
    val ai = AiChannelFilter.active.value
    if (!enabled && ai == null) return this
    return filterNot {
        (enabled && it.album.explicit) || (ai != null && it.artists.any(ai::blocks))
    }
}

// Extension function to filter YouTube Shorts playlist
fun List<Playlist>.filterYoutubeShorts(enabled: Boolean = false) =
    if (enabled) {
        filterNot { it.playlist.browseId?.startsWith("SS") == true }
    } else {
        this
    }

fun <T : LocalItem> List<T>.filterAi(ai: AiChannelFilter? = AiChannelFilter.active.value): List<T> {
    if (ai == null) return this
    return filterNot {
        when (it) {
            is Song -> it.artists.any(ai::blocks)
            is Album -> it.artists.any(ai::blocks)
            is Artist -> ai.blocks(it.artist)
            else -> false
        }
    }
}
