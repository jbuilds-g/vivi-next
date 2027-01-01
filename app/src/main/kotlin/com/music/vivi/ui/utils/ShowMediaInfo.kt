/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.MediaInfo
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.db.entities.FormatEntity
import com.music.vivi.db.entities.Song
import com.music.vivi.models.MediaMetadata
import com.music.vivi.utils.makeTimeString
import java.text.DecimalFormat
import java.text.NumberFormat
import kotlinx.coroutines.CancellationException

private data class MediaInfoField(
    val label: String,
    val value: String,
    val icon: Int,
    val rotation: Float = 0f,
    val navigation: (() -> Unit)? = null,
    val fullWidth: Boolean = false,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ShowMediaInfo(
    videoId: String,
    onAlbumClick: ((String) -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null,
    providedMetadata: MediaMetadata? = null,
) {
    if (videoId.isBlank()) return

    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current
    val playbackMetadata =
        playerConnection?.mediaMetadata?.collectAsState()?.value?.takeIf { it.id == videoId }
    val songMetadata = providedMetadata?.takeIf { it.id == videoId } ?: playbackMetadata
    val context = LocalContext.current
    var info by remember(videoId) { mutableStateOf<MediaInfo?>(null) }
    var song by remember(videoId) { mutableStateOf<Song?>(null) }
    var currentFormat by remember(videoId) { mutableStateOf<FormatEntity?>(null) }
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

    val description = info?.description?.takeIf { it.isNotBlank() }
    val parsed = remember(description) { description?.let(::parseAutoSongDescription) }
    val title =
        song?.title?.takeIf { it.isNotBlank() }
            ?: songMetadata?.title?.takeIf { it.isNotBlank() }
            ?: info?.title?.takeIf { it.isNotBlank() }
            ?: parsed?.title
    val knownArtists =
        song?.artists?.map { it.name }?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
            ?: songMetadata
                ?.artists
                ?.map { it.name }
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
            ?: if (parsed?.artists.isNullOrEmpty()) listOfNotNull(info?.author) else emptyList()
    val artists = mergeMetadataNames(knownArtists, parsed?.artists.orEmpty())
    val releaseDate =
        parsed?.release?.firstOrNull { (kind, _) -> kind == ReleaseInfoKind.ReleaseDate }?.second
    val release =
        parsed?.release.orEmpty().filter { (kind, value) ->
            kind != ReleaseInfoKind.ReleaseDate &&
                (kind != ReleaseInfoKind.UploadDate || !sameMetadataDate(value, info?.uploadDate))
        }
    val album =
        song?.album?.title?.takeIf { it.isNotBlank() }
            ?: song?.song?.albumName?.takeIf { it.isNotBlank() }
            ?: songMetadata?.album?.title?.takeIf { it.isNotBlank() }
            ?: parsed?.album
    val albumId =
        song?.album?.id?.takeIf { it.isNotBlank() }
            ?: song?.song?.albumId?.takeIf { it.isNotBlank() }
            ?: songMetadata?.album?.id?.takeIf { it.isNotBlank() }
    val albumForDisplay = album?.takeUnless {
        title != null && metadataKey(it) == metadataKey(title)
    }
    val listedTitle =
        parsed?.title?.takeUnless { title != null && metadataKey(it) == metadataKey(title) }
    val listedAlbum =
        parsed?.album?.takeUnless {
            (title != null && metadataKey(it) == metadataKey(title)) ||
                (albumForDisplay != null && metadataKey(it) == metadataKey(albumForDisplay))
        }
    val duration =
        (song?.song?.duration ?: songMetadata?.duration)
            ?.takeIf { it > 0 }
            ?.let { makeTimeString(it * 1000L) }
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

    LazyColumn(
        modifier =
            Modifier.fillMaxSize()
                .padding(
                    bottom = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding(),
                ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.song_info),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model =
                            song?.thumbnailUrl
                                ?: songMetadata?.thumbnailUrl
                                ?: "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
                        contentDescription = null,
                        modifier =
                            Modifier.size(96.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentScale = ContentScale.Crop,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val titleLabel = stringResource(R.string.song_info_title_label)
                        Row(
                            modifier =
                                if (title != null) {
                                    Modifier.clickable {
                                        onFieldClick(
                                            MediaInfoField(
                                                titleLabel,
                                                title,
                                                R.drawable.music_note,
                                            ),
                                        )
                                    }
                                } else Modifier,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                painterResource(R.drawable.music_note),
                                contentDescription = null,
                                modifier = Modifier.padding(top = 3.dp).size(18.dp),
                            )
                            Text(
                                text = title ?: stringResource(R.string.unknown),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        if (
            duration != null ||
                releaseDate != null ||
                info?.viewCount != null ||
                info?.like != null ||
                info?.dislike != null
        ) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    duration?.let {
                        MediaInfoQuickPill(
                            label = stringResource(R.string.song_info_duration_label),
                            value = it,
                            icon = R.drawable.timer,
                        )
                    }
                    releaseDate?.let {
                        MediaInfoQuickPill(
                            label = stringResource(R.string.song_info_release_date),
                            value = it,
                            icon = R.drawable.ic_calendar_month,
                        )
                    }
                    info?.viewCount?.let {
                        MediaInfoQuickPill(
                            label = stringResource(R.string.views),
                            value = formatCompactCount(it),
                            icon = R.drawable.stats,
                        )
                    }
                    info?.like?.let {
                        MediaInfoQuickPill(
                            label = stringResource(R.string.likes),
                            value = formatCompactCount(it),
                            icon = R.drawable.thumb_up_like,
                        )
                    }
                    info?.dislike?.let {
                        MediaInfoQuickPill(
                            label = stringResource(R.string.dislikes),
                            value = formatCompactCount(it),
                            icon = R.drawable.thumb_up_like,
                            rotation = 180f,
                        )
                    }
                }
            }
        }
        if (
            artists.isNotEmpty() ||
                !albumForDisplay.isNullOrBlank() ||
                listedTitle != null ||
                listedAlbum != null
        ) {
            item {
                MediaInfoCards(
                    fields =
                        artists.map { artistName ->
                            val artistId =
                                song
                                    ?.artists
                                    ?.firstOrNull {
                                        metadataKey(it.name) == metadataKey(artistName)
                                    }
                                    ?.id
                                    ?: songMetadata
                                        ?.artists
                                        ?.firstOrNull {
                                            metadataKey(it.name) == metadataKey(artistName)
                                        }
                                        ?.id
                            MediaInfoField(
                                stringResource(R.string.artist).trim(),
                                artistName,
                                R.drawable.artist,
                                navigation =
                                    artistId?.let { id ->
                                        onArtistClick?.let { navigate -> { navigate(id) } }
                                    },
                            )
                        } +
                            listOfNotNull(
                                listedTitle?.let {
                                    MediaInfoField(
                                        stringResource(R.string.song_info_listed_title),
                                        it,
                                        R.drawable.library_music,
                                    )
                                },
                                albumForDisplay?.let {
                                    MediaInfoField(
                                        stringResource(R.string.album),
                                        it,
                                        R.drawable.album,
                                        navigation =
                                            albumId?.let { id ->
                                                onAlbumClick?.let { navigate -> { navigate(id) } }
                                            },
                                        fullWidth = true,
                                    )
                                },
                                listedAlbum?.let {
                                    MediaInfoField(
                                        stringResource(R.string.song_info_listed_album),
                                        it,
                                        R.drawable.list_artwork,
                                    )
                                },
                            ),
                    onClick = onFieldClick,
                )
            }
        }
        if (parsed != null) {
            if (release.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.song_info_release),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        MediaInfoCards(
                            fields =
                                release.map { (kind, value) ->
                                    if (
                                        kind == ReleaseInfoKind.UploadDate &&
                                            !info?.uploadDate.isNullOrBlank()
                                    ) {
                                        MediaInfoField(
                                            stringResource(R.string.song_info_listed_upload_date),
                                            value,
                                            R.drawable.upload,
                                        )
                                    } else {
                                        releaseField(kind, value)
                                    }
                                },
                            onClick = onFieldClick,
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.song_info_audio),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (format != null) {
                    Text(
                        text = stringResource(R.string.song_info_cached_format),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MediaInfoCards(
                        fields =
                            listOfNotNull(
                                codec?.let {
                                    MediaInfoField(
                                        stringResource(R.string.codecs),
                                        it,
                                        R.drawable.audio_chip,
                                    )
                                },
                                bitrate?.let {
                                    MediaInfoField(
                                        stringResource(R.string.bitrate),
                                        it,
                                        R.drawable.speed,
                                    )
                                },
                                sampleRate?.let {
                                    MediaInfoField(
                                        stringResource(R.string.sample_rate),
                                        it,
                                        R.drawable.graphic_eq,
                                    )
                                },
                                mimeType?.let {
                                    MediaInfoField(
                                        stringResource(R.string.mime_type),
                                        it,
                                        R.drawable.label,
                                    )
                                },
                                format.contentLength
                                    .takeIf { it > 0 }
                                    ?.let {
                                        MediaInfoField(
                                            stringResource(R.string.file_size),
                                            Formatter.formatShortFileSize(context, it),
                                            R.drawable.storage,
                                        )
                                    },
                                format.itag
                                    .takeIf { it > 0 }
                                    ?.let {
                                        MediaInfoField(
                                            stringResource(R.string.song_info_itag_label),
                                            it.toString(),
                                            R.drawable.token,
                                        )
                                    },
                                format.loudnessDb?.let {
                                    MediaInfoField(
                                        stringResource(R.string.loudness),
                                        "$it dB",
                                        R.drawable.equalizer,
                                    )
                                },
                                format.perceptualLoudnessDb?.let {
                                    MediaInfoField(
                                        stringResource(R.string.song_info_perceptual_loudness),
                                        "$it dB",
                                        R.drawable.hearing,
                                    )
                                },
                                if (playbackMetadata != null && playerConnection != null) {
                                    MediaInfoField(
                                        stringResource(R.string.volume),
                                        "${(playerConnection.player.volume * 100).toInt()}%",
                                        R.drawable.volume_up,
                                    )
                                } else null,
                            ),
                        onClick = onFieldClick,
                    )
                } else {
                    MediaInfoNote(stringResource(R.string.song_info_audio_unavailable))
                    if (playbackMetadata != null && playerConnection != null) {
                        MediaInfoCards(
                            fields =
                                listOf(
                                    MediaInfoField(
                                        stringResource(R.string.volume),
                                        "${(playerConnection.player.volume * 100).toInt()}%",
                                        R.drawable.volume_up,
                                    ),
                                ),
                            onClick = onFieldClick,
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.details),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MediaInfoCards(
                    fields =
                        listOfNotNull(
                            info
                                ?.subscribers
                                ?.takeIf { it.isNotBlank() }
                                ?.let {
                                    MediaInfoField(
                                        stringResource(R.string.subscribers),
                                        it,
                                        R.drawable.group,
                                    )
                                },
                            info
                                ?.uploadDate
                                ?.takeIf { it.isNotBlank() }
                                ?.let {
                                    MediaInfoField(
                                        stringResource(R.string.song_info_upload_date),
                                        it,
                                        R.drawable.calendar_today,
                                    )
                                },
                            MediaInfoField(
                                stringResource(R.string.media_id),
                                videoId,
                                R.drawable.key,
                            ),
                        ),
                    onClick = onFieldClick,
                )
            }
        }
        if (info == null) {
            item { MediaInfoStatus(loading = loading, onRetry = { request++ }) }
        } else if (description != null) {
            val remaining = parsed?.remaining ?: description
            if (remaining.isNotBlank()) {
                item {
                    val label = stringResource(R.string.description)
                    MediaInfoCards(
                        fields =
                            listOf(
                                MediaInfoField(label, remaining, R.drawable.artist_description),
                            ),
                        onClick = onFieldClick,
                    )
                }
            }
        }
        val credits = parsed?.credits.orEmpty()
        if (credits.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.song_info_credits),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    MediaInfoCards(
                        fields =
                            credits.map { (role, name) ->
                                MediaInfoField(role, name, creditIcon(role))
                            },
                        onClick = onFieldClick,
                    )
                }
            }
        }
        if (description != null && parsed != null) {
            item {
                val originalLabel = stringResource(R.string.song_info_original_description)
                FilledTonalButton(
                    onClick = {
                        onFieldClick(
                            MediaInfoField(
                                originalLabel,
                                description,
                                R.drawable.artist_description,
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.artist_description),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = originalLabel,
                        modifier = Modifier.padding(start = 8.dp),
                    )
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
                Row(horizontalArrangement = Arrangement.End) {
                    TextButton(
                        onClick = {
                            copyField(field)
                            selectedField = null
                        },
                    ) {
                        Text(stringResource(R.string.copy))
                    }
                    field.navigation?.let { navigate ->
                        TextButton(
                            onClick = {
                                navigate()
                                selectedField = null
                            },
                        ) {
                            Text(stringResource(R.string.open))
                        }
                    }
                }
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
private fun MediaInfoCards(
    fields: List<MediaInfoField>,
    onClick: (MediaInfoField) -> Unit,
) {
    if (fields.isEmpty()) return
    val labelStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    val valueStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val gap = 4.dp

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val textWidth = (maxWidth - gap) / 2 - infoPadding * 2 - infoIconSize - infoIconGap
        val widthPx = with(LocalDensity.current) { textWidth.roundToPx() }
        fun fits(field: MediaInfoField): Boolean {
            if (widthPx < 1 || field.icon == R.drawable.artist_description || field.fullWidth) {
                return false
            }
            val bounds = Constraints(maxWidth = widthPx)
            return !measurer
                .measure(field.label, labelStyle, maxLines = 2, constraints = bounds)
                .hasVisualOverflow &&
                !measurer
                    .measure(field.value, valueStyle, maxLines = 2, constraints = bounds)
                    .hasVisualOverflow
        }

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            var index = 0
            while (index < fields.size) {
                val count =
                    if (index < fields.lastIndex && fits(fields[index]) && fits(fields[index + 1]))
                        2
                    else 1
                val first = index == 0
                val last = index + count == fields.size
                val row = fields.subList(index, index + count)
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    row.forEachIndexed { column, field ->
                        val start = column == 0
                        val end = column == row.lastIndex
                        MediaInfoCard(
                            field = field,
                            onClick = onClick,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            shape =
                                RoundedCornerShape(
                                    topStart = if (first && start) 24.dp else 6.dp,
                                    topEnd = if (first && end) 24.dp else 6.dp,
                                    bottomStart = if (last && start) 24.dp else 6.dp,
                                    bottomEnd = if (last && end) 24.dp else 6.dp,
                                ),
                        )
                    }
                }
                index += count
            }
        }
    }
}

private val infoPadding = 12.dp
private val infoIconSize = 36.dp
private val infoIconGap = 10.dp

private fun formatCompactCount(value: Int): String {
    val units = listOf(1_000_000_000 to "B", 1_000_000 to "M", 1_000 to "K")
    val (divisor, suffix) =
        units.firstOrNull { value >= it.first }
            ?: return NumberFormat.getIntegerInstance().format(value)
    return "${DecimalFormat("0.#").format(value.toDouble() / divisor)}$suffix"
}

@Composable
private fun MediaInfoQuickPill(
    label: String,
    value: String,
    icon: Int,
    rotation: Float = 0f,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(14.dp).rotate(rotation),
                tint = colors.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MediaInfoCard(
    field: MediaInfoField,
    onClick: (MediaInfoField) -> Unit,
    modifier: Modifier,
    shape: RoundedCornerShape,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { onClick(field) },
        modifier = modifier,
        shape = shape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 68.dp).padding(infoPadding),
            horizontalArrangement = Arrangement.spacedBy(infoIconGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val accent =
                when (field.icon) {
                    R.drawable.timer,
                    R.drawable.calendar_today,
                    R.drawable.ic_calendar_month -> colors.secondary
                    R.drawable.speed,
                    R.drawable.graphic_eq,
                    R.drawable.equalizer -> colors.tertiary
                    else -> colors.primary
                }
            Box(
                modifier =
                    Modifier.size(infoIconSize)
                        .background(
                            accent.copy(alpha = 0.12f),
                            MaterialTheme.shapes.medium,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(field.icon),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp).rotate(field.rotation),
                    tint = accent,
                )
            }
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    field.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
                Text(
                    field.value,
                    style =
                        if (field.icon == R.drawable.artist_description)
                            MaterialTheme.typography.bodyMedium
                        else MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
            }
            if (field.navigation != null) {
                Icon(
                    painter = painterResource(R.drawable.arrow_forward),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun releaseField(kind: ReleaseInfoKind, value: String): MediaInfoField {
    val (label, icon) =
        when (kind) {
            ReleaseInfoKind.Distributor -> R.string.song_info_distributor to R.drawable.cloud
            ReleaseInfoKind.ReleaseDate ->
                R.string.song_info_release_date to R.drawable.ic_calendar_month
            ReleaseInfoKind.UploadDate ->
                R.string.song_info_upload_date to R.drawable.calendar_today
            ReleaseInfoKind.RecordingCopyright ->
                R.string.song_info_recording_copyright to R.drawable.font_license
            ReleaseInfoKind.Copyright -> R.string.song_info_copyright to R.drawable.gavel
            ReleaseInfoKind.RecordLabel ->
                R.string.song_info_record_label to R.drawable.new_releases
            ReleaseInfoKind.Isrc -> R.string.song_info_isrc to R.drawable.link
        }
    return MediaInfoField(stringResource(label), value, icon)
}

private fun creditIcon(role: String): Int {
    val key = role.lowercase()
    return when {
        "producer" in key -> R.drawable.tune
        "composer" in key -> R.drawable.queue_music
        "lyricist" in key || "writer" in key -> R.drawable.edit
        "engineer" in key -> R.drawable.handyman
        "vocal" in key -> R.drawable.mic
        "arranger" in key || "conductor" in key -> R.drawable.linear_scale
        "performer" in key || "musician" in key || "instrumentalist" in key -> R.drawable.play_audio
        "programmer" in key || "programming" in key -> R.drawable.integration
        "remixer" in key -> R.drawable.audio_speed
        "publisher" in key -> R.drawable.changelog_paper
        else -> R.drawable.person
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
