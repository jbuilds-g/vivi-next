/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.menu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalListenTogetherManager
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.LocalSyncUtils
import com.music.vivi.R
import com.music.vivi.constants.ListItemHeight
import com.music.vivi.constants.ListThumbnailSize
import com.music.vivi.db.entities.ArtistEntity
import com.music.vivi.db.entities.Event
import com.music.vivi.db.entities.PlaylistSong
import com.music.vivi.db.entities.Song
import com.music.vivi.db.entities.SpeedDialItem
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.ExoDownloadService
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.ListDialog
import com.music.vivi.ui.component.LocalBottomSheetPageState
import com.music.vivi.ui.component.Material3MenuGroup
import com.music.vivi.ui.component.Material3MenuItemData
import com.music.vivi.ui.component.SongListItem
import com.music.vivi.ui.component.TextFieldDialog
import com.music.vivi.ui.utils.ShowMediaInfo
import com.music.vivi.utils.joinByBullet
import com.music.vivi.utils.makeTimeString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SongMenu(
    originalSong: Song,
    event: Event? = null,
    navController: NavController,
    playlistSong: PlaylistSong? = null,
    playlistBrowseId: String? = null,
    onDismiss: () -> Unit,
    isFromCache: Boolean = false,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val songState = database.song(originalSong.id).collectAsState(initial = originalSong)
    val song = songState.value ?: originalSong
    val downloadUtil = LocalDownloadUtil.current
    val download by downloadUtil.getDownload(originalSong.id).collectAsState(initial = null)
    val coroutineScope = rememberCoroutineScope()
    val syncUtils = LocalSyncUtils.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val scope = rememberCoroutineScope()
    var refetchIconDegree by remember { mutableFloatStateOf(0f) }

    val rotationAnimation by
        animateFloatAsState(
            targetValue = refetchIconDegree,
            animationSpec = tween(durationMillis = 800),
            label = "",
        )

    val isPinned by database.speedDialDao.isPinned(song.id).collectAsState(initial = false)

    val orderedArtists by
        produceState(initialValue = emptyList<ArtistEntity>(), song) {
            withContext(Dispatchers.IO) {
                val artistMaps = database.songArtistMap(song.id).sortedBy { it.position }
                val sorted = artistMaps.mapNotNull { map ->
                    song.artists.firstOrNull { it.id == map.artistId }
                }
                value = sorted
            }
        }

    var showEditDialog by rememberSaveable {
        mutableStateOf(false)
    }

    val TextFieldValueSaver: Saver<TextFieldValue, *> =
        Saver(
            save = { it.text },
            restore = { text -> TextFieldValue(text, TextRange(text.length)) },
        )

    var titleField by
        rememberSaveable(stateSaver = TextFieldValueSaver) {
            mutableStateOf(TextFieldValue(song.song.title))
        }

    var artistField by
        rememberSaveable(stateSaver = TextFieldValueSaver) {
            mutableStateOf(TextFieldValue(song.artists.firstOrNull()?.name.orEmpty()))
        }

    if (showEditDialog) {
        TextFieldDialog(
            icon = {
                Icon(
                    painter = painterResource(R.drawable.edit),
                    contentDescription = null,
                )
            },
            title = {
                Text(text = stringResource(R.string.edit_song))
            },
            textFields =
                listOf(
                    stringResource(R.string.song_title) to titleField,
                    stringResource(R.string.artist_name) to artistField,
                ),
            onTextFieldsChange = { index, newValue ->
                if (index == 0) titleField = newValue else artistField = newValue
            },
            onDoneMultiple = { values ->
                val newTitle = values[0]
                val newArtist = values[1]

                coroutineScope.launch {
                    database.query {
                        update(song.song.copy(title = newTitle))
                        val artist = song.artists.firstOrNull()
                        if (artist != null) {
                            update(artist.copy(name = newArtist))
                        }
                    }

                    showEditDialog = false
                    onDismiss()
                }
            },
            onDismiss = { showEditDialog = false },
        )
    }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var showErrorPlaylistAddDialog by rememberSaveable {
        mutableStateOf(false)
    }

    AddToPlaylistDialog(
        isVisible = showChoosePlaylistDialog,
        onGetSong = { playlist ->
            coroutineScope.launch(Dispatchers.IO) {
                playlist.playlist.browseId?.let { browseId ->
                    YouTube.addToPlaylist(browseId, song.id)
                }
            }
            listOf(song.id)
        },
        onDismiss = {
            showChoosePlaylistDialog = false
        },
    )

    if (showErrorPlaylistAddDialog) {
        ListDialog(
            onDismiss = {
                showErrorPlaylistAddDialog = false
                onDismiss()
            },
        ) {
            item {
                ListItem(
                    headlineContent = { Text(text = stringResource(R.string.already_in_playlist)) },
                    leadingContent = {
                        Image(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
                            modifier = Modifier.size(ListThumbnailSize),
                        )
                    },
                    modifier = Modifier.clickable { showErrorPlaylistAddDialog = false },
                )
            }

            items(listOf(song)) { song ->
                SongListItem(song = song)
            }
        }
    }

    var showSelectArtistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    if (showSelectArtistDialog) {
        ListDialog(
            onDismiss = { showSelectArtistDialog = false },
        ) {
            items(
                items = song.artists.distinctBy { it.id },
                key = { it.id },
            ) { artist ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier.height(ListItemHeight)
                            .clickable {
                                navController.navigate("artist/${artist.id}")
                                showSelectArtistDialog = false
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = artist.thumbnailUrl,
                            contentDescription = null,
                            modifier = Modifier.size(ListThumbnailSize).clip(CircleShape),
                        )
                    }
                    Text(
                        text = artist.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }

    val bottomSheetPageState = LocalBottomSheetPageState.current
    val isGuest = listenTogetherManager?.isInRoom == true && !listenTogetherManager.isHost
    val isInLibrary = song.song.inLibrary != null
    var showAddMenu by remember { mutableStateOf(false) }
    val shareUrl = "https://music.youtube.com/watch?v=${song.id}"
    val linkCopiedText = stringResource(R.string.link_copied)
    val albumId =
        song.song.albumId?.takeIf { it.isNotBlank() } ?: song.album?.id?.takeIf { it.isNotBlank() }
    val albumName = song.song.albumName ?: song.album?.title

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp)
                .padding(
                    top = 8.dp,
                    bottom =
                        12.dp + WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SongMenuHeader(
            title = song.song.title,
            subtitle =
                joinByBullet(
                    song.artists.joinToString { it.name },
                    albumName,
                    makeTimeString(song.song.duration * 1000L),
                ),
            thumbnailUrl = song.song.thumbnailUrl,
            liked = song.song.liked,
            onToggleLike = {
                val s = song.song.toggleLike()
                database.query {
                    update(s)
                }
                syncUtils.likeSong(s)
            },
            onShowDetails = {
                onDismiss()
                bottomSheetPageState.show {
                    ShowMediaInfo(song.id)
                }
            },
        )

        // Row 1: primary quick actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isGuest) {
                ExpressiveActionButton(
                    icon = R.drawable.radio,
                    label = stringResource(R.string.start_radio),
                    modifier = Modifier.weight(1f),
                    height = 56.dp,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        onDismiss()
                        playerConnection.playQueue(
                            YouTubeQueue.radio(song.toMediaMetadata()),
                        )
                    },
                )
            }
            Box(Modifier.weight(1f)) {
                ExpressiveActionButton(
                    icon = R.drawable.add,
                    label = stringResource(R.string.player_menu_library_playlists),
                    height = 56.dp,
                    selected = isInLibrary,
                    color =
                        if (isInLibrary) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer,
                    contentColor =
                        if (isInLibrary) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { showAddMenu = true },
                )
                ExpressiveActionPopup(
                    expanded = showAddMenu,
                    onDismiss = { showAddMenu = false },
                ) {
                    if (
                        listenTogetherManager != null &&
                            listenTogetherManager.isInRoom &&
                            !listenTogetherManager.isHost
                    ) {
                        ExpressivePopupItem(
                            icon = R.drawable.queue_music,
                            label = stringResource(R.string.suggest_to_host),
                            onClick = {
                                showAddMenu = false
                                val durationMs =
                                    if (song.song.duration > 0)
                                        song.song.duration.toLong() * 1000
                                    else 180000L
                                val trackInfo =
                                    com.music.vivi.listentogether.TrackInfo(
                                        id = song.id,
                                        title = song.song.title,
                                        artist = orderedArtists.joinToString(", ") { it.name },
                                        album = song.song.albumName,
                                        duration = durationMs,
                                        thumbnail = song.thumbnailUrl,
                                    )
                                listenTogetherManager.suggestTrack(trackInfo)
                                onDismiss()
                            },
                        )
                    }
                    ExpressivePopupItem(
                        icon =
                            if (isInLibrary) R.drawable.library_add_check
                            else R.drawable.library_add,
                        label =
                            stringResource(
                                if (isInLibrary) R.string.remove_from_library
                                else R.string.add_to_library
                            ),
                        color =
                            if (isInLibrary) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent,
                        contentColor =
                            if (isInLibrary) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            showAddMenu = false
                            val currentSong = song.song
                            val token =
                                if (isInLibrary) currentSong.libraryRemoveToken
                                else currentSong.libraryAddToken
                            token?.let {
                                coroutineScope.launch {
                                    YouTube.feedback(listOf(it))
                                }
                            }
                            database.query {
                                update(song.song.toggleLibrary())
                            }
                        },
                    )
                    ExpressivePopupItem(
                        icon = R.drawable.playlist_add,
                        label = stringResource(R.string.add_to_playlist),
                        onClick = {
                            showAddMenu = false
                            showChoosePlaylistDialog = true
                        },
                    )
                    if (!isGuest) {
                        ExpressivePopupItem(
                            icon = R.drawable.playlist_play,
                            label = stringResource(R.string.play_next),
                            onClick = {
                                showAddMenu = false
                                onDismiss()
                                playerConnection.playNext(song.toMediaItem())
                            },
                        )
                        ExpressivePopupItem(
                            icon = R.drawable.queue_music,
                            label = stringResource(R.string.add_to_queue),
                            onClick = {
                                showAddMenu = false
                                onDismiss()
                                playerConnection.addToQueue(song.toMediaItem())
                            },
                        )
                    }
                }
            }
            SongMenuDownloadButton(
                downloadState = download?.state,
                modifier = Modifier.weight(1f),
                onClick = {
                    when (download?.state) {
                        Download.STATE_COMPLETED,
                        Download.STATE_QUEUED,
                        Download.STATE_DOWNLOADING ->
                            DownloadService.sendRemoveDownload(
                                context,
                                ExoDownloadService::class.java,
                                song.id,
                                false,
                            )
                        else -> {
                            val downloadRequest =
                                DownloadRequest.Builder(song.id, song.id.toUri())
                                    .setCustomCacheKey(song.id)
                                    .setData(song.song.title.toByteArray())
                                    .build()
                            DownloadService.sendAddDownload(
                                context,
                                ExoDownloadService::class.java,
                                downloadRequest,
                                false,
                            )
                        }
                    }
                },
            )
            SongMenuShareCopyButtons(
                modifier = Modifier.weight(2f),
                onShare = {
                    onDismiss()
                    val intent =
                        Intent().apply {
                            action = Intent.ACTION_SEND
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareUrl)
                        }
                    context.startActivity(Intent.createChooser(intent, null))
                },
                onCopy = {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(song.song.title, shareUrl))
                    Toast.makeText(context, linkCopiedText, Toast.LENGTH_SHORT).show()
                    onDismiss()
                },
            )
        }

        // Row 2: management and safety
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveActionButton(
                icon = R.drawable.edit,
                label = stringResource(R.string.edit),
                modifier = Modifier.weight(1f),
                onClick = { showEditDialog = true },
            )
            Box(Modifier.weight(1f)) {
                ExpressiveActionButton(
                    icon = R.drawable.sync,
                    label = stringResource(R.string.refetch),
                    contentColor = Color.Transparent,
                    onClick = {
                        refetchIconDegree -= 360
                        scope.launch(Dispatchers.IO) {
                            YouTube.queue(listOf(song.id)).onSuccess {
                                val newSong = it.firstOrNull()
                                if (newSong != null) {
                                    database.transaction {
                                        update(song, newSong.toMediaMetadata())
                                    }
                                }
                            }
                        }
                    },
                )
                Icon(
                    painter = painterResource(R.drawable.sync),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier =
                        Modifier.align(Alignment.Center)
                            .size(22.dp)
                            .graphicsLayer(rotationZ = rotationAnimation),
                )
            }
            ExpressiveActionButton(
                icon = R.drawable.pin,
                label =
                    stringResource(
                        if (isPinned) R.string.unpin_from_speed_dial
                        else R.string.pin_to_speed_dial
                    ),
                modifier = Modifier.weight(1f),
                selected = isPinned,
                color =
                    if (isPinned) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.secondaryContainer,
                contentColor =
                    if (isPinned) MaterialTheme.colorScheme.onSecondary
                    else MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = {
                    coroutineScope.launch(Dispatchers.IO) {
                        if (isPinned) {
                            database.speedDialDao.delete(song.id)
                        } else {
                            database.speedDialDao.insert(
                                SpeedDialItem(
                                    id = song.id,
                                    title = song.song.title,
                                    subtitle = song.artists.joinToString(", ") { it.name },
                                    thumbnailUrl = song.song.thumbnailUrl,
                                    type = "SONG",
                                    explicit = song.song.explicit,
                                ),
                            )
                        }
                    }
                    onDismiss()
                },
            )
            if (playlistSong != null) {
                ExpressiveActionButton(
                    icon = R.drawable.delete,
                    label = stringResource(R.string.remove_from_playlist),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = {
                        database.transaction {
                            coroutineScope.launch {
                                playlistBrowseId?.let { playlistId ->
                                    if (playlistSong.map.setVideoId != null) {
                                        YouTube.removeFromPlaylist(
                                            playlistId,
                                            playlistSong.map.songId,
                                            playlistSong.map.setVideoId,
                                        )
                                    }
                                }
                            }
                            move(
                                playlistSong.map.playlistId,
                                playlistSong.map.position,
                                Int.MAX_VALUE,
                            )
                            delete(playlistSong.map.copy(position = Int.MAX_VALUE))
                        }
                        onDismiss()
                    },
                )
            }
            AiReportActions(
                videoId = song.id,
                channelName = song.artists.firstOrNull()?.name.orEmpty(),
                onDismiss = onDismiss,
                pill = true,
                modifier = Modifier.weight(1f),
            )
            MusicBlockActions(
                metadata = song.toMediaMetadata(),
                onDismiss = onDismiss,
                popup = true,
                modifier = Modifier.weight(1f),
            )
        }

        if (event != null || isFromCache) {
            Material3MenuGroup(
                expressive = true,
                items =
                    buildList {
                        if (event != null) {
                            add(
                                Material3MenuItemData(
                                    title = {
                                        Text(text = stringResource(R.string.remove_from_history))
                                    },
                                    icon = {
                                        Icon(
                                            painter = painterResource(R.drawable.delete),
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        onDismiss()
                                        database.query {
                                            delete(event)
                                        }
                                    },
                                ),
                            )
                        }
                        if (isFromCache) {
                            add(
                                Material3MenuItemData(
                                    title = {
                                        Text(text = stringResource(R.string.remove_from_cache))
                                    },
                                    icon = {
                                        Icon(
                                            painter = painterResource(R.drawable.delete),
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        onDismiss()
                                        downloadUtil.removeSongFromCache(song.id)
                                    },
                                ),
                            )
                        }
                    },
            )
        }

        // Row 3: navigation chips
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AssistChip(
                onClick = {
                    if (song.artists.size == 1) {
                        navController.navigate("artist/${song.artists[0].id}")
                        onDismiss()
                    } else {
                        showSelectArtistDialog = true
                    }
                },
                label = { Text(stringResource(R.string.view_artist)) },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.artist),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
            if (!albumId.isNullOrBlank()) {
                AssistChip(
                    onClick = {
                        onDismiss()
                        navController.navigate("album/$albumId")
                    },
                    label = { Text(stringResource(R.string.view_album)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.album),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}
