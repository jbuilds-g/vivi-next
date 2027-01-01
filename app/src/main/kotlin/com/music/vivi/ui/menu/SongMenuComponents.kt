/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.offline.Download
import coil3.compose.AsyncImage
import com.music.vivi.R

/** Compact song header shared by [SongMenu] and [YouTubeSongMenu], matching PlayerMenu spacing. */
@Composable
internal fun SongMenuHeader(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    liked: Boolean,
    onToggleLike: () -> Unit,
    onShowDetails: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onToggleLike) {
            Icon(
                painter =
                    painterResource(
                        if (liked) R.drawable.favorite else R.drawable.favorite_border
                    ),
                tint =
                    if (liked) MaterialTheme.colorScheme.error else LocalContentColor.current,
                contentDescription = null,
            )
        }
        IconButton(onClick = onShowDetails) {
            Icon(
                painter = painterResource(R.drawable.info),
                contentDescription = stringResource(R.string.details),
            )
        }
    }
}

/** Download pill for the primary row, preserving the completed/downloading/download states. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongMenuDownloadButton(
    downloadState: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val downloading =
        downloadState == Download.STATE_QUEUED || downloadState == Download.STATE_DOWNLOADING
    val completed = downloadState == Download.STATE_COMPLETED
    Box(modifier = modifier) {
        ExpressiveActionButton(
            icon = if (completed) R.drawable.offline else R.drawable.download,
            label =
                stringResource(
                    when {
                        completed -> R.string.remove_download
                        downloading -> R.string.downloading
                        else -> R.string.action_download
                    }
                ),
            height = 56.dp,
            selected = completed || downloading,
            color =
                if (completed) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primaryContainer,
            contentColor =
                if (completed) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = onClick,
        )
        if (downloading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp),
                strokeWidth = 2.dp,
            )
        }
    }
}

/** Share | Copy split pill, matching PlayerMenu's connected shapes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SongMenuShareCopyButtons(
    onShare: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveActionButton(
            icon = R.drawable.share,
            label = stringResource(R.string.player_menu_share_link),
            modifier = Modifier.weight(1f),
            height = 56.dp,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape =
                RoundedCornerShape(
                    topStart = 28.dp,
                    bottomStart = 28.dp,
                    topEnd = 4.dp,
                    bottomEnd = 4.dp,
                ),
            onClick = onShare,
        )
        ExpressiveActionButton(
            icon = R.drawable.content_copy,
            label = stringResource(R.string.copy_link),
            modifier = Modifier.weight(1f),
            height = 56.dp,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape =
                RoundedCornerShape(
                    topStart = 4.dp,
                    bottomStart = 4.dp,
                    topEnd = 28.dp,
                    bottomEnd = 28.dp,
                ),
            onClick = onCopy,
        )
    }
}
