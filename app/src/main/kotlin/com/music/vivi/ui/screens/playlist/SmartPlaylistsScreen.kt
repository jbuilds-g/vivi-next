package com.music.vivi.ui.screens.playlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.HideExplicitKey
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.constants.SmartPlaylistsKey
import com.music.vivi.db.entities.Song
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.*
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.playback.queues.shuffledForPlayback
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.SongListItem
import com.music.vivi.ui.menu.SongMenu
import com.music.vivi.ui.component.snackbar.SnackbarManager
import kotlinx.coroutines.CancellationException
import com.music.vivi.utils.SmartPlaylistSync
import com.music.vivi.utils.smartPlaylistSongs
import com.music.vivi.constants.InnerTubeCookieKey
import com.music.vivi.constants.YtmSyncKey
import com.music.vivi.utils.SmartPlaylistStore
import com.music.vivi.utils.listItemShape
import com.music.vivi.utils.rememberPreference
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    playlistId: String? = null,
    create: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stored by rememberPreference(SmartPlaylistsKey, "")
    val playlists = remember(stored) { SmartPlaylistStore.decode(stored) }
    val selected = playlists.firstOrNull { it.id == playlistId }
    var editing by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(create && playlistId == null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    if (choosing) {
        AlertDialog(
            onDismissRequest = { choosing = false },
            title = { Text(stringResource(R.string.smart_playlist_choose_creation)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmartPlaylistCreationChoices(
                        manual = { choosing = false; editing = true },
                        ai = { choosing = false; navController.navigate("smart_ai_playlist") },
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosing = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (editing) {
        SmartPlaylistEditor(
            initial = selected,
            saving = saving,
            onDismiss = { if (!saving) editing = false },
            onSave = { definition ->
                saving = true
                scope.launch {
                    try {
                        SmartPlaylistStore.save(context, definition)
                        editing = false
                        if (selected == null) navController.navigate("smart_playlist/${definition.id}")
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        SnackbarManager.show(R.string.smart_playlist_save_error)
                    } finally {
                        saving = false
                    }
                }
            },
        )
    }

    if (deleting && selected != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.smart_playlist_delete)) },
            text = { Text(stringResource(if (selected.remotePlaylistId != null) R.string.ai_playlist_delete_linked else R.string.smart_playlist_delete_description)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch {
                        try {
                            SmartPlaylistStore.remove(context, selected.id)
                            navController.navigateUp()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            SnackbarManager.show(R.string.smart_playlist_delete_error)
                        }
                    }
                }) { Text(stringResource(R.string.smart_playlist_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    if (playlistId == null) {
        LazyColumn(contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmartPlaylistCreationChoices(
                        manual = { editing = true },
                        ai = { navController.navigate("smart_ai_playlist") },
                    )
                }
            }
            if (playlists.isEmpty()) {
                item { Text(stringResource(R.string.smart_playlist_empty_list), modifier = Modifier.padding(16.dp)) }
            }
            items(playlists, key = { it.id }) { playlist ->
                ListItem(
                    headlineContent = { Text(playlist.name) },
                    supportingContent = { Text(stringResource(if (playlist.rankedSongIds != null) R.string.ai_playlist_saved_selection else R.string.smart_playlist_auto_updates)) },
                    leadingContent = { Icon(painterResource(if (playlist.aiPrompt != null) R.drawable.sparks else R.drawable.auto_play), contentDescription = null) },
                    trailingContent = { Icon(painterResource(R.drawable.arrow_forward), contentDescription = null) },
                    modifier = Modifier.clickable { navController.navigate("smart_playlist/${playlist.id}") },
                )
            }
        }
    } else if (selected != null) {
        SmartPlaylistSongs(navController, selected)
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.smart_playlist_not_found))
        }
    }

    TopAppBar(
        title = { Text(selected?.name ?: stringResource(R.string.smart_playlists)) },
        navigationIcon = {
            IconButton(onClick = { navController.navigateUp() }) {
                Icon(painterResource(R.drawable.arrow_back), contentDescription = stringResource(R.string.music_navigate_back))
            }
        },
        actions = {
            if (selected != null) {
                IconButton(onClick = {
                    if (selected.aiPrompt != null) navController.navigate("smart_ai_playlist?playlistId=${selected.id}")
                    else editing = true
                }) {
                    Icon(painterResource(R.drawable.edit), contentDescription = stringResource(R.string.smart_playlist_edit))
                }
                IconButton(onClick = { deleting = true }) {
                    Icon(painterResource(R.drawable.delete), contentDescription = stringResource(R.string.smart_playlist_delete))
                }
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun SmartPlaylistSongs(navController: NavController, definition: SmartPlaylistDefinition) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cookie by rememberPreference(InnerTubeCookieKey, "")
    val syncEnabled by rememberPreference(YtmSyncKey, true)
    var syncing by remember { mutableStateOf(false) }
    var confirmSync by remember { mutableStateOf(false) }
    val database = LocalDatabase.current
    val downloads = LocalDownloadUtil.current.downloads
    val connection = LocalPlayerConnection.current ?: return
    val menu = LocalMenuState.current
    val current by connection.mediaMetadata.collectAsState()
    val playing by connection.isEffectivelyPlaying.collectAsState()
    val hideExplicit by rememberPreference(HideExplicitKey, false)
    val hideVideo by rememberPreference(HideVideoSongsKey, false)
    val matches by remember(database, downloads, definition, hideExplicit, hideVideo) {
        smartPlaylistSongs(database, downloads, definition, hideExplicit, hideVideo)
    }.collectAsState(initial = emptyList<Song>())

    if (confirmSync) {
        AlertDialog(
            onDismissRequest = { confirmSync = false },
            title = { Text(stringResource(R.string.ai_playlist_sync_title)) },
            text = { Text(stringResource(R.string.ai_playlist_sync_description)) },
            confirmButton = {
                Button(onClick = {
                    confirmSync = false
                    syncing = true
                    scope.launch {
                        try {
                            val count = SmartPlaylistSync.sync(context, definition.id, matches)
                            SnackbarManager.show(R.string.ai_playlist_sync_success, messageArgs = count)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            SnackbarManager.show(R.string.ai_playlist_sync_failed)
                        } finally {
                            syncing = false
                        }
                    }
                }) { Text(stringResource(R.string.ai_playlist_sync_now)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSync = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    LazyColumn(contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()) {
        item {
            Text(stringResource(if (definition.rankedSongIds != null) R.string.ai_playlist_saved_selection else R.string.smart_playlist_auto_updates), modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = matches.isNotEmpty(),
                    onClick = { connection.playQueue(ListQueue(definition.name, matches.map { it.toMediaItem() })) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(painterResource(R.drawable.play), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.smart_playlist_play))
                }
                FilledTonalButton(
                    enabled = matches.isNotEmpty(),
                    onClick = { connection.playQueue(ListQueue(definition.name, matches.shuffledForPlayback().map { it.toMediaItem() })) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(painterResource(R.drawable.shuffle), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.smart_playlist_shuffle))
                }
            }
        }
        item {
            if (cookie.isNotBlank() && syncEnabled) {
                OutlinedButton(
                    onClick = { confirmSync = true },
                    enabled = !syncing && matches.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    if (syncing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Icon(painterResource(R.drawable.cloud_sync), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (definition.remotePlaylistId == null) R.string.ai_playlist_sync_title else R.string.ai_playlist_sync_now))
                }
            }
        }
        if (matches.isEmpty()) item {
            Text(stringResource(R.string.smart_playlist_no_matches), modifier = Modifier.padding(16.dp))
        }
        itemsIndexed(matches, key = { _, song -> song.id }) { index, song ->
            SongListItem(
                song = song,
                isActive = current?.id == song.id,
                isPlaying = playing,
                showInLibraryIcon = true,
                shape = listItemShape(index, matches.size),
                trailingContent = {
                    IconButton(onClick = {
                        menu.show { SongMenu(originalSong = song, navController = navController, onDismiss = menu::dismiss) }
                    }) { Icon(painterResource(R.drawable.more_vert), contentDescription = stringResource(R.string.smart_playlist_song_options)) }
                },
                modifier = Modifier.fillMaxWidth().clickable {
                    if (current?.id == song.id) connection.togglePlayPause()
                    else connection.playQueue(ListQueue(definition.name, matches.map { it.toMediaItem() }, index))
                }
            )
        }
    }
}

@Composable
private fun SmartPlaylistEditor(
    initial: SmartPlaylistDefinition?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (SmartPlaylistDefinition) -> Unit,
) {
    val id = rememberSaveable { initial?.id ?: UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var liked by rememberSaveable { mutableStateOf(initial?.likedOnly ?: false) }
    var downloaded by rememberSaveable { mutableStateOf(initial?.downloadedOnly ?: false) }
    var added by rememberSaveable { mutableStateOf(initial?.addedWithinDays?.toString() ?: "0") }
    var listening by rememberSaveable { mutableStateOf(initial?.listeningRule ?: SmartListeningRule.ANY) }
    var days by rememberSaveable { mutableStateOf(initial?.listeningDays?.toString() ?: "30") }
    var minPlays by rememberSaveable { mutableStateOf(initial?.minPlays?.toString() ?: "0") }
    var artist by rememberSaveable { mutableStateOf(initial?.artist.orEmpty()) }
    var order by rememberSaveable { mutableStateOf(initial?.order ?: SmartPlaylistOrder.RECENTLY_ADDED) }
    var limit by rememberSaveable { mutableStateOf(initial?.limit?.toString() ?: "100") }
    val definition = SmartPlaylistDefinition(
        id, name.trim(), liked, downloaded, added.toIntOrNull() ?: -1, listening,
        days.toIntOrNull() ?: -1, minPlays.toIntOrNull() ?: -1, artist.trim(), order, limit.toIntOrNull() ?: -1,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.create_smart_playlist else R.string.smart_playlist_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.smart_playlist_name)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.smart_playlist_rules), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth().clickable { liked = !liked }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(liked, { liked = it })
                    Text(stringResource(R.string.smart_playlist_liked_only))
                }
                Row(Modifier.fillMaxWidth().clickable { downloaded = !downloaded }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(downloaded, { downloaded = it })
                    Text(stringResource(R.string.smart_playlist_downloaded_only))
                }
                SmartNumberField(added, { added = it }, R.string.smart_playlist_added_days)
                Text(stringResource(R.string.smart_playlist_listening), style = MaterialTheme.typography.titleSmall)
                SmartListeningRule.entries.forEach { rule ->
                    Row(Modifier.fillMaxWidth().clickable { listening = rule }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(listening == rule, { listening = rule })
                        Text(stringResource(when (rule) {
                            SmartListeningRule.ANY -> R.string.smart_playlist_any_history
                            SmartListeningRule.RECENT -> R.string.smart_playlist_recent_history
                            SmartListeningRule.NOT_RECENT -> R.string.smart_playlist_not_recent_history
                        }))
                    }
                }
                if (listening != SmartListeningRule.ANY) SmartNumberField(days, { days = it }, R.string.smart_playlist_history_days)
                SmartNumberField(minPlays, { minPlays = it }, R.string.smart_playlist_min_plays)
                OutlinedTextField(artist, { artist = it.take(120) }, label = { Text(stringResource(R.string.smart_playlist_artist_filter)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.smart_playlist_order), style = MaterialTheme.typography.titleSmall)
                SmartPlaylistOrder.entries.forEach { sort ->
                    Row(Modifier.fillMaxWidth().clickable { order = sort }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(order == sort, { order = sort })
                        Text(stringResource(when (sort) {
                            SmartPlaylistOrder.RECENTLY_ADDED -> R.string.smart_playlist_order_added
                            SmartPlaylistOrder.RECENTLY_PLAYED -> R.string.smart_playlist_order_recent
                            SmartPlaylistOrder.MOST_PLAYED -> R.string.smart_playlist_order_plays
                            SmartPlaylistOrder.TITLE -> R.string.smart_playlist_order_title
                        }))
                    }
                }
                SmartNumberField(limit, { limit = it }, R.string.smart_playlist_limit)
            }
        },
        confirmButton = { TextButton(enabled = definition.valid() && !saving, onClick = { onSave(definition) }) { Text(stringResource(R.string.smart_playlist_save)) } },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun SmartNumberField(value: String, change: (String) -> Unit, label: Int) {
    OutlinedTextField(value, { change(it.filter(Char::isDigit).take(6)) },
        label = { Text(stringResource(label)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun SmartPlaylistCreationChoices(manual: () -> Unit, ai: () -> Unit) {
    FilledTonalButton(onClick = manual, modifier = Modifier.fillMaxWidth()) {
        Icon(painterResource(R.drawable.playlist_add), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.create_smart_playlist))
    }
    Button(onClick = ai, modifier = Modifier.fillMaxWidth()) {
        Icon(painterResource(R.drawable.sparks), contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.ai_playlist_create))
    }
}
