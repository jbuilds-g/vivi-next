package com.music.vivi.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.vivi.App
import com.music.vivi.constants.PersonalMusicBlocksKey
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.LocalItem
import com.music.vivi.db.entities.Song
import com.music.vivi.models.MediaMetadata
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MusicBlocks(
    val songs: Map<String, String> = emptyMap(),
    val artists: Map<String, String> = emptyMap(),
) {
    fun blocksSong(id: String, artistIds: Iterable<String?>) =
        id in songs || artistIds.any { it != null && it in artists }

    fun blocks(item: MediaMetadata) = blocksSong(item.id, item.artists.map { it.id })

    fun blocks(item: YTItem): Boolean =
        when (item) {
            is SongItem -> blocksSong(item.id, item.artists.map { it.id })
            is AlbumItem -> item.artists.orEmpty().any { it.id?.let(artists::containsKey) == true }
            is ArtistItem -> item.id in artists || item.channelId?.let(artists::containsKey) == true
            is PlaylistItem -> item.author?.id?.let(artists::containsKey) == true
            else -> false
        }

    fun blocks(item: LocalItem): Boolean =
        when (item) {
            is Song -> blocksSong(item.id, item.artists.flatMap { listOf(it.id, it.channelId) })
            is Album ->
                item.artists.any {
                    it.id in artists || it.channelId?.let(artists::containsKey) == true
                }
            is Artist ->
                item.id in artists || item.artist.channelId?.let(artists::containsKey) == true
            else -> false
        }
}

object PersonalMusicBlocks {
    private val json = Json { ignoreUnknownKeys = true }
    private val _active = MutableStateFlow(MusicBlocks())
    val active = _active.asStateFlow()

    fun decode(value: String?): MusicBlocks = runCatching {
        if (value.isNullOrBlank()) MusicBlocks() else json.decodeFromString<MusicBlocks>(value)
    }
        .getOrDefault(MusicBlocks())

    fun update(value: String?) {
        _active.value = decode(value)
    }

    fun set(context: Context, artist: Boolean, id: String, label: String, blocked: Boolean) {
        if (id.isBlank()) return
        val app = context.applicationContext as App
        app.applicationScope.launch {
            app.dataStore.edit { settings ->
                val old = decode(settings[PersonalMusicBlocksKey])
                val entries = (if (artist) old.artists else old.songs).toMutableMap()
                if (blocked) entries[id] = label.ifBlank { id } else entries.remove(id)
                val changed = if (artist) old.copy(artists = entries) else old.copy(songs = entries)
                settings[PersonalMusicBlocksKey] = json.encodeToString(changed)
            }
        }
    }
}

fun <T : YTItem> List<T>.filterPersonalRecommendations(
    blocks: MusicBlocks = PersonalMusicBlocks.active.value,
): List<T> =
    if (blocks.songs.isEmpty() && blocks.artists.isEmpty()) this
    else filterNot { blocks.blocks(it) }

fun <T : LocalItem> List<T>.filterPersonalLocal(
    blocks: MusicBlocks = PersonalMusicBlocks.active.value,
): List<T> =
    if (blocks.songs.isEmpty() && blocks.artists.isEmpty()) this
    else filterNot { blocks.blocks(it) }
