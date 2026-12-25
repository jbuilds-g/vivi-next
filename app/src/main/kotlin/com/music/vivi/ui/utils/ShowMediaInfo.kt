/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.MediaInfo
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.db.entities.FormatEntity
import com.music.vivi.db.entities.Song
import java.text.NumberFormat
import kotlinx.coroutines.CancellationException

private data class MediaInfoField(val label: String, val value: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ShowMediaInfo(videoId: String) {
    if (videoId.isBlank()) return

    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val playbackMetadata = playerConnection?.mediaMetadata?.collectAsState()?.value
        ?.takeIf { it.id == videoId }
    val context = LocalContext.current
    var info by remember(videoId) { mutableStateOf<MediaInfo?>(null) }
    var song by remember(videoId) { mutableStateOf<Song?>(null) }
    var currentFormat by remember(videoId) { mutableStateOf<FormatEntity?>(null) }
    var selectedTab by remember(videoId) { mutableIntStateOf(0) }
    var selectedField by remember(videoId) { mutableStateOf<MediaInfoField?>(null) }
    var request by remember(videoId) { mutableIntStateOf(0) }
    var loading by remember(videoId) { mutableStateOf(true) }

    LaunchedEffect(videoId, request) {
        loading = true
        try {
            info = YouTube.getMediaInfo(videoId).getOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            info = null
        } finally {
            loading = false
        }
    }
    LaunchedEffect(database, videoId) {
        database.song(videoId).collect { song = it }
    }
    LaunchedEffect(database, videoId) {
        database.format(videoId).collect { currentFormat = it }
    }

    val title = song?.title ?: playbackMetadata?.title ?: info?.title
    val artist = song?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() }
        ?: playbackMetadata?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() }
        ?: info?.author?.takeIf { it.isNotBlank() }
    val album = song?.album?.title ?: song?.song?.albumName ?: playbackMetadata?.album?.title
    val duration = song?.song?.duration?.takeIf { it > 0 }
        ?: playbackMetadata?.duration?.takeIf { it > 0 }
    val format = currentFormat
    val codec = format?.codecs?.takeIf { it.isNotBlank() }
    val bitrate = format?.bitrate?.takeIf { it > 0 }?.let { "${it / 1000} kbps" }
    val sampleRate = format?.sampleRate?.takeIf { it > 0 }?.let { "$it Hz" }
    val mimeType = format?.mimeType?.substringBefore(";")?.takeIf { it.isNotBlank() }

    val onFieldClick: (MediaInfoField) -> Unit = { selectedField = it }
    val copied = stringResource(R.string.copied)
    val copyField: (MediaInfoField) -> Unit = { field ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(field.label, field.value))
        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .padding(bottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.song_info),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        val tabs = listOf(R.string.song_info_overview, R.string.song_info_audio, R.string.details)
        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
        ) {
            tabs.forEachIndexed { index, label ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(stringResource(label)) },
                )
            }
        }

        key(selectedTab) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AsyncImage(
                                            model = song?.thumbnailUrl ?: playbackMetadata?.thumbnailUrl
                                                ?: "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
                                            contentDescription = null,
                                            modifier = Modifier.size(96.dp)
                                                .clip(MaterialTheme.shapes.medium)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                            contentScale = ContentScale.Crop,
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            val titleLabel = stringResource(R.string.song_info_title_label)
                                            val artistLabel = stringResource(R.string.artist)
                                            Text(
                                                text = title ?: stringResource(R.string.unknown),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                modifier = if (title != null) {
                                                    Modifier.clickable { onFieldClick(MediaInfoField(titleLabel, title)) }
                                                } else Modifier,
                                            )
                                            artist?.let {
                                                Text(
                                                    text = it,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.clickable {
                                                        onFieldClick(MediaInfoField(artistLabel, it))
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    val badges = listOfNotNull(
                                        codec?.let { MediaInfoField(stringResource(R.string.codecs), it) },
                                        bitrate?.let { MediaInfoField(stringResource(R.string.bitrate), it) },
                                        sampleRate?.let { MediaInfoField(stringResource(R.string.sample_rate), it) },
                                    )
                                    if (badges.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            badges.forEach { badge ->
                                                Surface(
                                                    onClick = { onFieldClick(badge) },
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                                    shape = RoundedCornerShape(50),
                                                ) {
                                                    Text(
                                                        text = badge.value,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                        style = MaterialTheme.typography.labelLarge,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (!album.isNullOrBlank() || duration != null) item {
                            MediaInfoGrid(
                                fields = listOfNotNull(
                                    album?.takeIf { it.isNotBlank() }?.let {
                                        MediaInfoField(stringResource(R.string.album), it)
                                    },
                                    duration?.let {
                                        MediaInfoField(
                                            stringResource(R.string.song_info_duration_label),
                                            DateUtils.formatElapsedTime(it.toLong()),
                                        )
                                    },
                                ),
                                onClick = onFieldClick,
                            )
                        }
                        if (title == null) {
                            item {
                                MediaInfoStatus(loading = loading, onRetry = { request++ })
                            }
                        }
                    }
                    1 -> {
                        item {
                            if (format != null) {
                                Text(
                                    text = stringResource(R.string.song_info_cached_format),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                MediaInfoNote(stringResource(R.string.song_info_audio_unavailable))
                            }
                        }
                        if (format != null) item {
                            MediaInfoGrid(
                                fields = listOfNotNull(
                                    codec?.let { MediaInfoField(stringResource(R.string.codecs), it) },
                                    bitrate?.let { MediaInfoField(stringResource(R.string.bitrate), it) },
                                    sampleRate?.let { MediaInfoField(stringResource(R.string.sample_rate), it) },
                                    mimeType?.let { MediaInfoField(stringResource(R.string.mime_type), it) },
                                    format?.contentLength?.takeIf { it > 0 }?.let {
                                        MediaInfoField(
                                            stringResource(R.string.file_size),
                                            Formatter.formatShortFileSize(context, it),
                                        )
                                    },
                                    format?.itag?.takeIf { it > 0 }?.let {
                                        MediaInfoField(stringResource(R.string.song_info_itag_label), it.toString())
                                    },
                                    format?.loudnessDb?.let {
                                        MediaInfoField(stringResource(R.string.loudness), "$it dB")
                                    },
                                    format?.perceptualLoudnessDb?.let {
                                        MediaInfoField(stringResource(R.string.song_info_perceptual_loudness), "$it dB")
                                    },
                                ),
                                onClick = onFieldClick,
                            )
                        }
                        if (playbackMetadata != null && playerConnection != null) {
                            item {
                                MediaInfoGrid(
                                    fields = listOf(
                                        MediaInfoField(
                                            stringResource(R.string.volume),
                                            "${(playerConnection.player.volume * 100).toInt()}%",
                                        ),
                                    ),
                                    onClick = onFieldClick,
                                )
                            }
                        }
                    }
                    2 -> {
                        item {
                            val numbers = NumberFormat.getIntegerInstance()
                            MediaInfoGrid(
                                fields = listOfNotNull(
                                    info?.viewCount?.let {
                                        MediaInfoField(stringResource(R.string.views), numbers.format(it))
                                    },
                                    info?.like?.let {
                                        MediaInfoField(stringResource(R.string.likes), numbers.format(it))
                                    },
                                    info?.dislike?.let {
                                        MediaInfoField(stringResource(R.string.dislikes), numbers.format(it))
                                    },
                                    info?.subscribers?.takeIf { it.isNotBlank() }?.let {
                                        MediaInfoField(stringResource(R.string.subscribers), it)
                                    },
                                    info?.uploadDate?.takeIf { it.isNotBlank() }?.let {
                                        MediaInfoField(stringResource(R.string.song_info_upload_date), it)
                                    },
                                    MediaInfoField(stringResource(R.string.media_id), videoId),
                                ),
                                onClick = onFieldClick,
                            )
                        }
                        if (info == null) {
                            item {
                                MediaInfoStatus(loading = loading, onRetry = { request++ })
                            }
                        } else {
                            info?.description?.takeIf { it.isNotBlank() }?.let { description ->
                                item {
                                    val label = stringResource(R.string.description)
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(label, style = MaterialTheme.typography.titleMedium)
                                            Text(description, style = MaterialTheme.typography.bodyMedium)
                                            TextButton(onClick = { copyField(MediaInfoField(label, description)) }) {
                                                Text(stringResource(R.string.copy))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedField?.let { field ->
        AlertDialog(
            onDismissRequest = { selectedField = null },
            title = { Text(field.label) },
            text = {
                SelectionContainer {
                    Text(
                        text = field.value,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyField(field)
                        selectedField = null
                    },
                ) { Text(stringResource(R.string.copy)) }
            },
            dismissButton = {
                TextButton(onClick = { selectedField = null }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun MediaInfoGrid(
    fields: List<MediaInfoField>,
    onClick: (MediaInfoField) -> Unit,
) {
    if (fields.isEmpty()) return
    val rows = fields.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                row.forEachIndexed { columnIndex, field ->
                    val firstRow = rowIndex == 0
                    val lastRow = rowIndex == rows.lastIndex
                    val firstColumn = columnIndex == 0
                    val lastColumn = columnIndex == row.lastIndex
                    Surface(
                        onClick = { onClick(field) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(
                            topStart = if (firstRow && firstColumn) 20.dp else 4.dp,
                            topEnd = if (firstRow && lastColumn) 20.dp else 4.dp,
                            bottomStart = if (lastRow && firstColumn) 20.dp else 4.dp,
                            bottomEnd = if (lastRow && lastColumn) 20.dp else 4.dp,
                        ),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Column(
                            modifier = Modifier.heightIn(min = 72.dp).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        ) {
                            Text(
                                text = field.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = field.value,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaInfoNote(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaInfoStatus(loading: Boolean, onRetry: () -> Unit) {
    if (loading) {
        Box(
            modifier = Modifier.fillMaxWidth().height(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator()
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.song_info_online_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
fun InfoItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable {
                    val cm =
                        context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(label, value))
                    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style =
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

fun shortNumberFormatter(count: Int): String {
    return when {
        count < 1000 -> count.toString()
        count < 1_000_000 -> String.format("%.1fk", count / 1000.0)
        else -> String.format("%.1fM", count / 1_000_000.0)
    }
}
