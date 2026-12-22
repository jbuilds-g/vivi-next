package com.music.vivi.playback

import android.content.Context
import androidx.media3.datasource.cache.SimpleCache
import com.music.vivi.constants.HideExplicitKey
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.db.MusicDatabase
import com.music.vivi.di.ApplicationScope
import com.music.vivi.di.DownloadCache
import com.music.vivi.di.PlayerCache
import com.music.vivi.extensions.filterExplicit
import com.music.vivi.extensions.filterVideoSongs
import com.music.vivi.utils.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@Singleton
class CachedSongs
@Inject
constructor(
    @ApplicationContext context: Context,
    database: MusicDatabase,
    @PlayerCache playerCache: SimpleCache,
    @DownloadCache downloadCache: SimpleCache,
    changes: AudioCacheChanges,
    @ApplicationScope scope: CoroutineScope,
) {
    val songs =
        combine(
                database.cachedSongIds(),
                context.dataStore.data
                    .map {
                        (it[HideExplicitKey] ?: false) to (it[HideVideoSongsKey] ?: false)
                    }
                    .distinctUntilChanged(),
                changes.updates.debounce(350).onStart { emit(Unit) },
            ) { ids, filters, _ ->
                ids to filters
            }
            .mapLatest { (ids, filters) ->
                if (ids.isEmpty()) return@mapLatest emptyList()
                val keys = playerCache.keys + downloadCache.keys
                val (hideExplicit, hideVideoSongs) = filters
                ids.filter { it in keys }
                    .chunked(900)
                    .flatMap { database.getSongsByIds(it) }
                    .filter { song ->
                        val length = song.format?.contentLength
                        song.song.isDownloaded ||
                            (length != null &&
                                length > 0 &&
                                (downloadCache.isCached(song.id, 0, length) ||
                                    playerCache.isCached(song.id, 0, length)))
                    }
                    .sortedByDescending { it.song.dateDownload }
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
            }
            .flowOn(Dispatchers.IO)
            .stateIn(scope, SharingStarted.WhileSubscribed(), emptyList())
}
