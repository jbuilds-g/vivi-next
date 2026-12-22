package com.music.vivi.ui.menu

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.models.MediaMetadata
import com.music.vivi.ui.component.Material3MenuGroup
import com.music.vivi.ui.component.Material3MenuItemData
import com.music.vivi.ui.component.snackbar.SnackbarManager
import com.music.vivi.utils.PersonalMusicBlocks

private fun changeBlock(
    context: Context,
    artist: Boolean,
    id: String,
    title: String,
    blocked: Boolean,
) {
    PersonalMusicBlocks.set(context, artist, id, title, blocked)
    SnackbarManager.show(
        messageResource =
            if (blocked) R.string.music_blocked_feedback else R.string.music_unblocked_feedback,
        actionLabel = R.string.music_block_undo,
        messageArgs = title,
        onAction = { PersonalMusicBlocks.set(context, artist, id, title, !blocked) },
    )
}

@Composable
fun ArtistBlockButton(id: String, title: String) {
    val context = LocalContext.current
    val blocks by PersonalMusicBlocks.active.collectAsState()
    val blocked = id in blocks.artists
    IconButton(onClick = { changeBlock(context, true, id, title, !blocked) }) {
        Icon(
            painterResource(R.drawable.block),
            contentDescription =
                stringResource(
                    if (blocked) R.string.unblock_artist_action else R.string.block_artist_action,
                ),
            tint =
                if (blocked) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun MusicBlockActions(metadata: MediaMetadata, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val blocks by PersonalMusicBlocks.active.collectAsState()
    val artists = metadata.artists.filter { !it.id.isNullOrBlank() }.distinctBy { it.id }
    val songBlocked = metadata.id in blocks.songs
    var chooseArtist by remember { mutableStateOf(false) }

    fun toggleArtist(artist: MediaMetadata.Artist) {
        val id = artist.id ?: return
        changeBlock(context, true, id, artist.name, id !in blocks.artists)
        chooseArtist = false
        onDismiss()
    }

    if (chooseArtist) {
        AlertDialog(
            onDismissRequest = { chooseArtist = false },
            title = { Text(stringResource(R.string.choose_artist_to_block)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    artists.forEach { artist ->
                        val blocked = artist.id?.let(blocks.artists::containsKey) == true
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable { toggleArtist(artist) }
                                .padding(vertical = 12.dp),
                        ) {
                            Text(artist.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(
                                    if (blocked) R.string.unblock_artist_action
                                    else R.string.block_artist_action,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { chooseArtist = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
    Material3MenuGroup(
        expressive = true,
        items =
            listOfNotNull(
                Material3MenuItemData(
                    title = {
                        Text(
                            stringResource(
                                if (songBlocked) R.string.unblock_song_action
                                else R.string.block_song_action,
                            ),
                        )
                    },
                    icon = { Icon(painterResource(R.drawable.block), contentDescription = null) },
                    onClick = {
                        changeBlock(context, false, metadata.id, metadata.title, !songBlocked)
                        onDismiss()
                    },
                ),
                if (artists.isNotEmpty())
                    Material3MenuItemData(
                        title = {
                            Text(
                                stringResource(
                                    if (
                                        artists.size == 1 &&
                                            artists.first().id?.let(blocks.artists::containsKey) ==
                                                true
                                    )
                                        R.string.unblock_artist_action
                                    else R.string.block_artist_action,
                                ),
                            )
                        },
                        icon = {
                            Icon(
                                painterResource(R.drawable.blocked_person),
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            if (artists.size == 1) toggleArtist(artists.single())
                            else chooseArtist = true
                        },
                    )
                else null,
            ),
    )
}
