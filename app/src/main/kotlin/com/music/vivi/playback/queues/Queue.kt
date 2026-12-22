/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.playback.queues

import androidx.media3.common.MediaItem
import com.music.innertube.models.AiChannelFilter
import com.music.innertube.pages.RadioChip
import com.music.vivi.extensions.metadata
import com.music.vivi.models.MediaMetadata
import com.music.vivi.utils.MusicBlocks
import com.music.vivi.utils.PersonalMusicBlocks
import kotlinx.coroutines.flow.StateFlow

interface Queue {
    val preloadItem: MediaMetadata?
    val radioChips: StateFlow<List<RadioChip>>?
        get() = null

    suspend fun getInitialStatus(): Status

    fun hasNextPage(): Boolean

    suspend fun nextPage(): List<MediaItem>

    data class Status(
        val title: String?,
        val items: List<MediaItem>,
        val mediaItemIndex: Int,
        val position: Long = 0L,
    ) {
        private fun retain(visible: List<MediaItem>): Status {
            if (visible.size == items.size) return this
            val selected = items.getOrNull(mediaItemIndex)
            val index = visible.indexOfFirst { it === selected }
            // Keep the selected song and offset, or advance to the next eligible song.
            val next =
                if (index >= 0) index
                else {
                    val kept = visible.toHashSet()
                    items
                        .take(mediaItemIndex.coerceAtLeast(0))
                        .count { it in kept }
                        .takeIf { it < visible.size } ?: 0
                }
            return copy(
                items = visible,
                mediaItemIndex = next,
                position = if (index >= 0) position else 0L,
            )
        }

        fun filterExplicit(enabled: Boolean = true) = retain(items.filterExplicit(enabled))

        fun filterVideoSongs(disableVideos: Boolean = false) =
            retain(items.filterVideoSongs(disableVideos))
    }
}

fun MediaMetadata.isAiBlocked(filter: AiChannelFilter? = AiChannelFilter.active.value) =
    filter != null && artists.any { filter.matches(it.id, it.name) }

fun MediaItem.isPersonallyBlocked(blocks: MusicBlocks = PersonalMusicBlocks.active.value): Boolean =
    blocks.blocksSong(metadata?.id ?: mediaId, metadata?.artists?.map { it.id }.orEmpty())

fun List<MediaItem>.filterExplicit(enabled: Boolean = true): List<MediaItem> {
    val filter = AiChannelFilter.active.value
    val personal = PersonalMusicBlocks.active.value
    if (!enabled && filter == null && personal.songs.isEmpty() && personal.artists.isEmpty())
        return this
    return filterNot { item ->
        item.isPersonallyBlocked(personal) ||
            item.metadata?.let { (enabled && it.explicit) || it.isAiBlocked(filter) } == true
    }
}

fun List<MediaItem>.filterVideoSongs(disableVideos: Boolean = false) =
    if (disableVideos) filterNot { it.metadata?.isVideoSong == true } else this
