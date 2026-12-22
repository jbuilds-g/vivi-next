package com.music.vivi.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavController
import com.music.vivi.R
import com.music.vivi.constants.ListThumbnailSize
import com.music.vivi.constants.ThumbnailCornerRadius
import com.music.vivi.models.SmartPlaylistDefinition

@Composable
fun SmartPlaylistLibraryItem(
    playlist: SmartPlaylistDefinition,
    navController: NavController,
    modifier: Modifier = Modifier,
    grid: Boolean = true,
    shape: Shape = RectangleShape,
) {
    val clickableModifier = modifier.clickable { navController.navigate("smart_playlist/${playlist.id}") }
    val subtitle = stringResource(if (playlist.aiPrompt != null) R.string.ai_playlist_label else R.string.smart_playlist_label)
    if (grid) {
        GridItem(
            title = playlist.name,
            subtitle = subtitle,
            modifier = clickableModifier,
            fillMaxWidth = true,
            thumbnailContent = { SmartPlaylistThumbnail(maxWidth, playlist.aiPrompt != null) },
        )
    } else {
        ListItem(
            title = playlist.name,
            subtitle = subtitle,
            modifier = clickableModifier,
            shape = shape,
            thumbnailContent = { SmartPlaylistThumbnail(ListThumbnailSize, playlist.aiPrompt != null) },
            trailingContent = {
                Icon(painterResource(R.drawable.arrow_forward), contentDescription = null)
            },
        )
    }
}

@Composable
private fun SmartPlaylistThumbnail(size: Dp, ai: Boolean) {
    Box(
        modifier = Modifier.size(size)
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(if (ai) R.drawable.sparks else R.drawable.auto_play),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(size / 2),
        )
    }
}
