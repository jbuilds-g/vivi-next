package com.music.vivi.utils

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.response.AddItemYouTubePlaylistResponse
import com.music.vivi.constants.InnerTubeCookieKey
import com.music.vivi.constants.SmartPlaylistsKey
import com.music.vivi.constants.YtmSyncKey
import com.music.vivi.db.entities.Song
import io.ktor.client.call.body
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal object SmartPlaylistSync {
    private val mutex = Mutex()
    private val videoIdPattern = Regex("[A-Za-z0-9_-]{11}")

    suspend fun sync(context: Context, id: String, songs: List<Song>): Int = mutex.withLock {
        val prefs = context.dataStore.data.first()
        check(prefs[YtmSyncKey] != false && !prefs[InnerTubeCookieKey].isNullOrBlank())
        val definition = SmartPlaylistStore.decode(prefs[SmartPlaylistsKey]).first { it.id == id }
        val desired =
            songs
                .filter {
                    !it.song.isLocal &&
                        videoIdPattern.matches(it.id) &&
                        !PersonalMusicBlocks.active.value.blocks(it)
                }
                .map { it.id }
                .distinct()
        // Never clear a remote playlist from an empty or not-yet-loaded preview.
        require(desired.isNotEmpty())
        val remoteId =
            definition.remotePlaylistId
                ?: YouTube.createPlaylist(definition.name).removePrefix("VL").also {
                    require(it.isNotBlank())
                    withContext(NonCancellable) {
                        SmartPlaylistStore.updateRemote(context, id, it, emptyMap())
                    }
                }
        val page = YouTube.playlist(remoteId).getOrThrow()
        check(page.playlist.isEditable)
        val remoteSongs = page.songs.toMutableList()
        var continuation = page.songsContinuation
        val visited = mutableSetOf<String>()
        while (continuation != null) {
            check(visited.size < 50 && visited.add(continuation))
            val next = YouTube.playlistContinuation(continuation).getOrThrow()
            remoteSongs.addAll(next.songs)
            continuation = next.continuation
        }

        // Only entries whose exact setVideoId VIVIN owns can be removed.
        val managed =
            definition.remoteManagedEntries
                .filter { (songId, setId) ->
                    remoteSongs.any { it.id == songId && it.setVideoId == setId }
                }
                .toMutableMap()
        suspend fun persist() =
            withContext(NonCancellable) {
                SmartPlaylistStore.updateRemote(context, id, remoteId, managed)
            }
        val existingIds = remoteSongs.map { it.id }.toMutableSet()
        for (songId in desired) {
            if (songId in existingIds) continue
            check(!PersonalMusicBlocks.active.value.blocks(songs.first { it.id == songId }))
            val response =
                YouTube.addToPlaylist(remoteId, songId)
                    .getOrThrow()
                    .body<AddItemYouTubePlaylistResponse>()
            check(response.status == "STATUS_SUCCEEDED")
            val entry =
                response.playlistEditResults
                    .map { it.playlistEditVideoAddedResultData }
                    .firstOrNull { it.videoId == songId } ?: error("Missing playlist entry")
            managed[songId] = entry.setVideoId
            existingIds.add(songId)
            persist()
        }

        val desiredSet = desired.toSet()
        for ((songId, setId) in managed.toMap()) {
            if (songId in desiredSet) continue
            val response = YouTube.removeFromPlaylist(remoteId, songId, setId).getOrThrow()
            check(JSONObject(response.bodyAsText()).optString("status") == "STATUS_SUCCEEDED")
            managed.remove(songId)
            persist()
        }
        persist()
        desired.size
    }
}
