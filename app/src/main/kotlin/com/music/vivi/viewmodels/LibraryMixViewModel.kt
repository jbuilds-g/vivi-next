/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.vivi.constants.AlbumSortType
import com.music.vivi.constants.ArtistSortType
import com.music.vivi.constants.HideExplicitKey
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.constants.MixSortDescendingKey
import com.music.vivi.constants.MixSortType
import com.music.vivi.constants.MixSortTypeKey
import com.music.vivi.constants.MyTopFilter
import com.music.vivi.constants.PinnedLibraryItemsKey
import com.music.vivi.constants.PlaylistSortType
import com.music.vivi.constants.SmartPlaylistsKey
import com.music.vivi.constants.TopSize
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.Playlist
import com.music.vivi.extensions.filterExplicitAlbums
import com.music.vivi.extensions.toEnum
import com.music.vivi.models.SmartPlaylistDefinition
import com.music.vivi.models.smartTimestamp
import com.music.vivi.playback.CachedSongs
import com.music.vivi.utils.PlaylistLinkImporter
import com.music.vivi.utils.SmartPlaylistStore
import com.music.vivi.utils.SyncUtils
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.get
import com.music.vivi.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryMixViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    private val syncUtils: SyncUtils,
    cachedSongs: CachedSongs,
) : ViewModel() {
    val syncAllLibrary = {
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.tryAutoSync()
        }
    }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    val cachedCount =
        cachedSongs.songs
            .map { it.size }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)

    fun forceRefresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            try {
                syncUtils.forceSyncAll()
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            syncUtils.performFullSyncSuspend()
        }
    }

    val searchQuery = MutableStateFlow("")
    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val debouncedSearchQuery = searchQuery.debounce(250)

    val topValue = context.dataStore.data.map { it[TopSize] ?: "50" }.distinctUntilChanged()

    val recentLikedThumbnails =
        database
            .recentLikedThumbnails(limit = 5)
            .map { it.filterNotNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val likedCount =
        database.likedSongsCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val recentDownloadedThumbnails =
        database
            .recentDownloadedThumbnails(limit = 3)
            .map { it.filterNotNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloadedCount =
        database
            .downloadedSongsCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val topCount =
        combine(
                topValue,
                context.dataStore.data
                    .map { it[HideVideoSongsKey] ?: false }
                    .distinctUntilChanged(),
            ) { top, hideVideoSongs ->
                (top.toIntOrNull() ?: 50) to hideVideoSongs
            }
            .flatMapLatest { (limit, hideVideoSongs) ->
                database.mostPlayedSongs(MyTopFilter.ALL_TIME.toTimeMillis(), limit).map { songs ->
                    if (hideVideoSongs) songs.count { !it.song.isVideo } else songs.size
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    var artists =
        database
            .artistsBookmarked(
                ArtistSortType.CREATE_DATE,
                true,
            )
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    var albums =
        context.dataStore.data
            .map { it[HideExplicitKey] ?: false }
            .distinctUntilChanged()
            .flatMapLatest { hideExplicit ->
                database.albumsLiked(AlbumSortType.CREATE_DATE, true).map {
                    it.filterExplicitAlbums(hideExplicit)
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentAlbumsThumbnails =
        context.dataStore.data
            .map { it[HideExplicitKey] ?: false }
            .distinctUntilChanged()
            .flatMapLatest { hideExplicit ->
                database.albumsLiked(AlbumSortType.CREATE_DATE, true).map { albums ->
                    albums
                        .filter { !hideExplicit || it.album.explicit != true }
                        .take(3)
                        .mapNotNull { it.album.thumbnailUrl }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val recentArtistsThumbnails =
        database
            .artistsBookmarked(ArtistSortType.CREATE_DATE, true)
            .map { artists ->
                artists.take(3).mapNotNull { it.artist.thumbnailUrl }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val playlists =
        database
            .playlists(PlaylistSortType.CREATE_DATE, true)
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val sortSettings =
        context.dataStore.data
            .map {
                Pair(
                    it[MixSortTypeKey].toEnum(MixSortType.CREATE_DATE),
                    it[MixSortDescendingKey] ?: true,
                )
            }
            .distinctUntilChanged()

    val pinnedUiItems =
        context.dataStore.data
            .map { it[PinnedLibraryItemsKey] ?: emptySet() }
            .distinctUntilChanged()
            .flatMapLatest { pinnedSet ->
                val albumIds =
                    pinnedSet.filter { it.startsWith("album:") }.map { it.removePrefix("album:") }
                val artistIds =
                    pinnedSet.filter { it.startsWith("artist:") }.map { it.removePrefix("artist:") }
                val playlistIds =
                    pinnedSet
                        .filter { it.startsWith("playlist:") }
                        .map { it.removePrefix("playlist:") }

                val albumFlows = albumIds.map { database.album(it) }
                val artistFlows = artistIds.map { database.artist(it) }
                val playlistFlows = playlistIds.map { database.playlist(it) }

                val allFlows = albumFlows + artistFlows + playlistFlows
                if (allFlows.isEmpty()) {
                    kotlinx.coroutines.flow.flowOf(emptyList<Any>())
                } else {
                    combine(allFlows) { items ->
                        items.filterNotNull().toList()
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val libraryPlaylists =
        combine(
            playlists,
            context.dataStore.data
                .map { it[SmartPlaylistsKey] }
                .distinctUntilChanged()
                .map(SmartPlaylistStore::decode),
        ) { regular, smart ->
            val linked = smart.mapNotNull { it.remotePlaylistId?.removePrefix("VL") }.toSet()
            val items: List<Any> = regular.filterNot {
                it.playlist.browseId?.removePrefix("VL") in linked
            }
            items + smart
        }

    val filteredUiItems =
        combine(
                artists,
                albums,
                libraryPlaylists,
                debouncedSearchQuery,
                sortSettings,
            ) { arts, albs, plists, query, sortSet ->
                val (sortType, descending) = sortSet

                val mergedList: List<Any> = arts + albs + plists
                val collator = Collator.getInstance(Locale.getDefault())
                collator.strength = Collator.PRIMARY

                val sortedListResult =
                    when (sortType) {
                        MixSortType.CREATE_DATE ->
                            mergedList.sortedBy { item ->
                                when (item) {
                                    is Album -> item.album.bookmarkedAt.smartTimestamp()
                                    is Artist -> item.artist.bookmarkedAt.smartTimestamp()
                                    is Playlist -> item.playlist.createdAt.smartTimestamp()
                                    is SmartPlaylistDefinition -> item.createdAt
                                    else -> null
                                }
                            }

                        MixSortType.NAME ->
                            mergedList.sortedWith(
                                compareBy(collator) { item ->
                                    when (item) {
                                        is Album -> item.album.title
                                        is Artist -> item.artist.name
                                        is Playlist -> item.playlist.name
                                        is SmartPlaylistDefinition -> item.name
                                        else -> ""
                                    }
                                },
                            )

                        MixSortType.LAST_UPDATED ->
                            mergedList.sortedBy { item ->
                                when (item) {
                                    is Album -> item.album.lastUpdateTime.smartTimestamp()
                                    is Artist -> item.artist.lastUpdateTime.smartTimestamp()
                                    is Playlist -> item.playlist.lastUpdateTime.smartTimestamp()
                                    is SmartPlaylistDefinition -> item.updatedAt
                                    else -> null
                                }
                            }
                    }

                val sortedList = if (descending) sortedListResult.reversed() else sortedListResult

                val finalQuery = query.trim()
                val filteredList =
                    if (finalQuery.isBlank()) {
                        sortedList
                    } else {
                        sortedList.filter { item ->
                            when (item) {
                                is Playlist ->
                                    item.playlist.name.contains(finalQuery, ignoreCase = true)
                                is SmartPlaylistDefinition ->
                                    item.name.contains(finalQuery, ignoreCase = true)
                                is Artist ->
                                    item.artist.name.contains(finalQuery, ignoreCase = true)
                                is Album -> item.album.title.contains(finalQuery, ignoreCase = true)
                                else -> false
                            }
                        }
                    }

                val distinctIds = mutableSetOf<String>()
                val result = mutableListOf<Any>()
                for (item in filteredList) {
                    val id =
                        when (item) {
                            is Playlist -> item.id
                            is SmartPlaylistDefinition -> "smart:${item.id}"
                            is Artist -> item.id
                            is Album -> item.id
                            else -> item.hashCode().toString()
                        }
                    if (distinctIds.add(id)) {
                        result.add(item)
                    }
                }
                result
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            albums.collect { albumsList ->
                albumsList
                    .filter {
                        it.album.songCount == 0
                    }
                    .forEach { album ->
                        YouTube.album(album.id)
                            .onSuccess { albumPage ->
                                database.query {
                                    update(album.album, albumPage, album.artists)
                                }
                            }
                            .onFailure {
                                reportException(it)
                                if (it.message?.contains("NOT_FOUND") == true) {
                                    database.query {
                                        delete(album.album)
                                    }
                                }
                            }
                        delay(1000)
                    }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            artists.collect { artistsList ->
                artistsList
                    .map { it.artist }
                    .filter {
                        it.thumbnailUrl == null ||
                            Duration.between(
                                it.lastUpdateTime,
                                LocalDateTime.now(),
                            ) > Duration.ofDays(10)
                    }
                    .forEach { artist ->
                        YouTube.artist(artist.id).onSuccess { artistPage ->
                            database.query {
                                update(artist, artistPage)
                            }
                        }
                        delay(1000)
                    }
            }
        }
    }

    // Fetches playlist metadata and tracks from a public YouTube Music, Spotify, or Apple Music
    // link.
    suspend fun fetchPlaylistFromUrl(
        rawUrl: String,
    ): Result<PlaylistLinkImporter.ImportedPlaylistPreview> =
        PlaylistLinkImporter.fetchFromUrl(rawUrl)

    // Creates a local bookmarked playlist from the fetched preview and reports import progress
    // (0-100).
    suspend fun importPlaylistPreview(
        preview: PlaylistLinkImporter.ImportedPlaylistPreview,
        onProgress: (Int) -> Unit,
    ): String = PlaylistLinkImporter.importPreview(database, preview, onProgress)
}
