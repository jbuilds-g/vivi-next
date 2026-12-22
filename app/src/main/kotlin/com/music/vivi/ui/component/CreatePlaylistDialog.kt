/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.component

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.music.innertube.YouTube
import com.music.innertube.models.response.AddItemYouTubePlaylistResponse
import com.music.vivi.App
import com.music.vivi.LocalDatabase
import com.music.vivi.R
import com.music.vivi.constants.InnerTubeCookieKey
import com.music.vivi.db.MusicDatabase
import com.music.vivi.db.entities.PlaylistEntity
import com.music.vivi.db.entities.PlaylistSongMap
import com.music.vivi.extensions.isSyncEnabled
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.rememberPreference
import io.ktor.client.call.body
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    initialTextFieldValue: String? = null,
    allowSyncing: Boolean = true,
    onPlaylistCreated: ((String) -> Unit)? = null,
) {
    val database = LocalDatabase.current
    val coroutineScope = rememberCoroutineScope()
    var syncedPlaylist by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val isSignedIn = innerTubeCookie.isNotEmpty()

    TextFieldDialog(
        icon = { Icon(painter = painterResource(R.drawable.add), contentDescription = null) },
        title = { Text(text = stringResource(R.string.create_playlist)) },
        initialTextFieldValue = TextFieldValue(initialTextFieldValue ?: ""),
        onDismiss = { if (!creating) onDismiss() },
        autoDismiss = false,
        isInputValid = { it.isNotBlank() && !creating },
        onDone = { playlistName ->
            if (!creating && playlistName.isNotBlank()) {
                creating = true
                val playlistEntity =
                    PlaylistEntity(
                        name = playlistName.trim(),
                        bookmarkedAt = LocalDateTime.now(),
                        isEditable = true,
                    )
                val syncCookie = innerTubeCookie.takeIf { syncedPlaylist && it.isNotBlank() }
                coroutineScope.launch {
                    try {
                        database.withTransaction {
                            insert(playlistEntity)
                        }
                        // The playlist is committed before navigation. Network work outlives this
                        // dialog.
                        if (syncedPlaylist && syncCookie == null) {
                            Toast.makeText(
                                    context,
                                    R.string.vivi_playlist_created_locally_sync_failed,
                                    Toast.LENGTH_LONG,
                                )
                                .show()
                        }
                        if (syncCookie != null) {
                            App.applicationScope.launch(Dispatchers.IO) {
                                linkNewPlaylist(
                                    context.applicationContext,
                                    database,
                                    playlistEntity,
                                    syncCookie,
                                )
                            }
                        }
                        onPlaylistCreated?.invoke(playlistEntity.id)
                        onDismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(
                                context,
                                R.string.vivi_playlist_create_local_failed,
                                Toast.LENGTH_LONG,
                            )
                            .show()
                    } finally {
                        creating = false
                    }
                }
            }
        },
        extraContent = {
            if (allowSyncing) {
                Row(
                    modifier = Modifier.padding(vertical = 16.dp, horizontal = 40.dp),
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.sync_playlist),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = stringResource(R.string.allows_for_sync_witch_youtube),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth(0.7f),
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Switch(
                            checked = syncedPlaylist,
                            enabled = !creating,
                            onCheckedChange = {
                                val isYtmSyncEnabled = context.isSyncEnabled()
                                if (!isSignedIn && !syncedPlaylist) {
                                    Toast.makeText(
                                            context,
                                            context.getString(R.string.not_logged_in_youtube),
                                            Toast.LENGTH_SHORT,
                                        )
                                        .show()
                                } else if (!isYtmSyncEnabled) {
                                    Toast.makeText(
                                            context,
                                            context.getString(R.string.sync_disabled),
                                            Toast.LENGTH_SHORT,
                                        )
                                        .show()
                                } else {
                                    syncedPlaylist = !syncedPlaylist
                                }
                            },
                        )
                    }
                }
            }
        },
    )
}

private suspend fun linkNewPlaylist(
    context: Context,
    database: MusicDatabase,
    original: PlaylistEntity,
    syncCookie: String,
) {
    suspend fun checkAccount() {
        check(
            context.dataStore.data.first()[InnerTubeCookieKey] == syncCookie &&
                context.isSyncEnabled(),
        )
    }

    try {
        checkAccount()
        val beforeCreate = database.getPlaylist(original.id)?.playlist ?: return
        val remoteId = YouTube.createPlaylist(beforeCreate.name).removePrefix("VL")
        check(remoteId.isNotBlank())
        checkAccount()
        // Include tracks added while the create request was in flight.
        val snapshot = database.withTransaction {
            val current = getPlaylist(original.id)?.playlist ?: error("Playlist was deleted")
            check(current.browseId == null && current.name == beforeCreate.name)
            current to playlistSongMaps(original.id, 0)
        }
        val remoteEntries =
            snapshot.second.map { row ->
                checkAccount()
                require(Regex("[A-Za-z0-9_-]{11}").matches(row.songId))
                val result =
                    YouTube.addToPlaylist(remoteId, row.songId)
                        .getOrThrow()
                        .body<AddItemYouTubePlaylistResponse>()
                check(result.status == "STATUS_SUCCEEDED")
                val entry =
                    result.playlistEditResults
                        .map { it.playlistEditVideoAddedResultData }
                        .firstOrNull { it.videoId == row.songId } ?: error("Missing remote entry")
                row.copy(setVideoId = entry.setVideoId)
            }
        checkAccount()
        database.withTransaction {
            val current = getPlaylist(original.id)?.playlist ?: error("Playlist was deleted")
            // Never link an incomplete remote copy if local edits raced the upload.
            check(
                canLinkNewPlaylist(
                    current,
                    snapshot.first,
                    playlistSongMaps(original.id, 0),
                    snapshot.second,
                ),
            )
            check(playlistByBrowseId(remoteId).first() == null)
            remoteEntries.forEach { update(it) }
            update(current.copy(browseId = remoteId))
        }
        withContext(Dispatchers.Main) {
            Toast.makeText(context, R.string.playlist_synced, Toast.LENGTH_SHORT).show()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(
                    context,
                    R.string.vivi_playlist_created_locally_sync_failed,
                    Toast.LENGTH_LONG,
                )
                .show()
        }
    }
}

internal fun canLinkNewPlaylist(
    current: PlaylistEntity,
    snapshot: PlaylistEntity,
    currentRows: List<PlaylistSongMap>,
    snapshotRows: List<PlaylistSongMap>,
): Boolean =
    current.browseId == null &&
        current.name == snapshot.name &&
        current.bookmarkedAt != null &&
        currentRows == snapshotRows
