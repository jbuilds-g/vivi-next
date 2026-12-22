package com.music.vivi.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.R
import com.music.vivi.constants.HideExplicitKey
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.db.entities.Song
import com.music.vivi.models.SmartPlaylistDefinition
import com.music.vivi.utils.asPlaylist
import com.music.vivi.utils.rememberPreference
import com.music.vivi.utils.smartPlaylistSongs

@Composable
fun SmartPlaylistLibraryItem(
    playlist: SmartPlaylistDefinition,
    navController: NavController,
    modifier: Modifier = Modifier,
    grid: Boolean = true,
    shape: Shape = RectangleShape,
) {
    val database = LocalDatabase.current
    val downloads = LocalDownloadUtil.current.downloads
    val hideExplicit by rememberPreference(HideExplicitKey, false)
    val hideVideo by rememberPreference(HideVideoSongsKey, false)
    val matches by
        remember(database, downloads, playlist, hideExplicit, hideVideo) {
                smartPlaylistSongs(database, downloads, playlist, hideExplicit, hideVideo)
            }
            .collectAsState(initial = emptyList<Song>())
    val presentation = remember(playlist, matches) { playlist.asPlaylist(matches) }
    val clickableModifier = modifier.clickable {
        navController.navigate("smart_playlist/${playlist.id}")
    }
    val badge: @Composable RowScope.() -> Unit = {
        Icon(
            painter =
                painterResource(
                    if (playlist.aiPrompt != null) R.drawable.sparks else R.drawable.auto_play,
                ),
            contentDescription =
                stringResource(
                    if (playlist.aiPrompt != null) R.string.ai_playlist_label
                    else R.string.smart_playlist_label,
                ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
    if (grid) {
        PlaylistGridItem(
            playlist = presentation,
            modifier = clickableModifier,
            badges = badge,
            fillMaxWidth = true,
        )
    } else {
        PlaylistListItem(
            playlist = presentation,
            modifier = clickableModifier,
            badges = badge,
            shape = shape,
        )
    }
}
