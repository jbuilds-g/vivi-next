package com.music.vivi.utils

import androidx.media3.exoplayer.offline.Download
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.Playlist
import com.music.vivi.db.entities.PlaylistEntity
import com.music.vivi.db.entities.Song
import com.music.vivi.extensions.filterExplicit
import com.music.vivi.extensions.filterVideoSongs
import com.music.vivi.models.SmartPlaylistDefinition
import com.music.vivi.models.SmartPlaylistTrack
import com.music.vivi.models.selectIds
import com.music.vivi.models.smartTimestamp
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

internal fun smartPlaylistSongs(
    database: MusicDatabase,
    downloads: Flow<Map<String, Download>>,
    definition: SmartPlaylistDefinition,
    hideExplicit: Boolean,
    hideVideo: Boolean,
): Flow<List<Song>> =
    combine(
            database.allSongs(),
            database.smartPlaylistStats(),
            PersonalMusicBlocks.active,
            downloads,
        ) { songs, stats, blocks, downloadMap ->
            val byId = stats.associateBy { it.songId }
            val now = requireNotNull(LocalDateTime.now().smartTimestamp())
            val eligible =
                songs.filterExplicit(hideExplicit).filterVideoSongs(hideVideo).filterNot {
                    blocks.blocks(it)
                }
            val tracks = eligible.map { song ->
                val stat = byId[song.id]
                val added = song.song.inLibrary.smartTimestamp()
                val downloaded = downloadMap[song.id]?.state == Download.STATE_COMPLETED
                song.id to
                    SmartPlaylistTrack(
                        title = song.title,
                        artists = song.artists.map { it.name },
                        liked = song.song.liked,
                        downloaded = downloaded,
                        added = added,
                        lastPlayed = stat?.lastPlayed,
                        plays = stat?.playCount ?: 0,
                        known =
                            added != null ||
                                downloaded ||
                                song.song.liked ||
                                song.song.totalPlayTime > 0 ||
                                stat?.lastPlayed != null ||
                                (stat?.playCount ?: 0) > 0,
                    )
            }
            val songsById = eligible.associateBy { it.id }
            definition.selectIds(tracks, now).mapNotNull(songsById::get)
        }
        .flowOn(Dispatchers.Default)

internal fun SmartPlaylistDefinition.asPlaylist(songs: List<Song>): Playlist =
    Playlist(
        playlist =
            PlaylistEntity(
                id = id,
                name = name,
                createdAt = null,
                lastUpdateTime = null,
                isEditable = false,
            ),
        songCount = songs.size,
        songThumbnails = songs.take(4).map { it.thumbnailUrl },
    )
