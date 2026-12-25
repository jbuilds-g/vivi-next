/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.menu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import com.music.innertube.YouTube
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalListenTogetherManager
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.EnableSaavnStreamingKey
import com.music.vivi.constants.ListItemHeight
import com.music.vivi.constants.PlaybackPitchKey
import com.music.vivi.constants.PlaybackTempoKey
import com.music.vivi.constants.PlayerMenuTooltipHintShownKey
import com.music.vivi.listentogether.ConnectionState
import com.music.vivi.listentogether.ListenTogetherEvent
import com.music.vivi.models.MediaMetadata
import com.music.vivi.playback.ExoDownloadService
import com.music.vivi.ui.component.BottomSheetState
import com.music.vivi.ui.component.ListDialog
import com.music.vivi.ui.theme.rememberReducedMotion
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.getAsync
import com.music.vivi.utils.rememberPreference
import java.io.IOException
import kotlin.math.pow
import kotlin.math.round
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun PlayerMenu(
    mediaMetadata: MediaMetadata?,
    navController: NavController,
    playerBottomSheetState: BottomSheetState,
    isQueueTrigger: Boolean? = false,
    onShowDetailsDialog: () -> Unit,
    onDismiss: () -> Unit,
) {
    mediaMetadata ?: return
    val context = LocalContext.current
    val database = LocalDatabase.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val playerVolume = playerConnection.service.playerVolume.collectAsState()

    // Cast state for volume control - safely access castConnectionHandler to prevent crashes
    val castHandler =
        remember(playerConnection) {
            try {
                playerConnection.service.castConnectionHandler
            } catch (e: Exception) {
                null
            }
        }
    val isCasting by castHandler?.isCasting?.collectAsState() ?: remember { mutableStateOf(false) }
    val castVolume by
        castHandler?.castVolume?.collectAsState() ?: remember { mutableFloatStateOf(1f) }
    val castDeviceName by
        castHandler?.castDeviceName?.collectAsState() ?: remember { mutableStateOf<String?>(null) }

    val librarySong by database.song(mediaMetadata.id).collectAsState(initial = null)
    val coroutineScope = rememberCoroutineScope()
    val (saavnEnabled) = rememberPreference(EnableSaavnStreamingKey, defaultValue = false)
    val (playbackTempo) = rememberPreference(PlaybackTempoKey, defaultValue = 1.0f)
    val (playbackPitch) = rememberPreference(PlaybackPitchKey, defaultValue = 0)
    val isInLibrary = librarySong?.song?.inLibrary != null
    val isTempoPitchModified = playbackTempo != 1.0f || playbackPitch != 0
    var lastVolumeBeforeMute by rememberSaveable { mutableFloatStateOf(1f) }
    val shareUrl = "https://music.youtube.com/watch?v=${mediaMetadata.id}"
    val startingRadioText = stringResource(R.string.starting_radio)
    val linkCopiedText = stringResource(R.string.link_copied)

    val download by
        LocalDownloadUtil.current.getDownload(mediaMetadata.id).collectAsState(initial = null)

    val artists =
        remember(mediaMetadata.artists) {
            mediaMetadata.artists.filter { it.id != null }
        }

    var showChoosePlaylistDialog by rememberSaveable {
        mutableStateOf(false)
    }
    var showAddMenu by remember {
        mutableStateOf(false)
    }

    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRoleState =
        listenTogetherManager
            ?.role
            ?.collectAsState(initial = com.music.vivi.listentogether.RoomRole.NONE)
    val isListenTogetherGuest =
        listenTogetherRoleState?.value == com.music.vivi.listentogether.RoomRole.GUEST

    var discoveryHint by remember { mutableStateOf<Boolean?>(null) }
    val discoveryState = rememberTooltipState(isPersistent = true)
    val discoveryLabel = stringResource(R.string.player_menu_tooltip_hint)

    LaunchedEffect(Unit) {
        val alreadyShown =
            try {
                context.dataStore.getAsync(PlayerMenuTooltipHintShownKey, defaultValue = false)
            } catch (_: IOException) {
                true
            }
        if (discoveryHint == null) discoveryHint = !alreadyShown
    }

    LaunchedEffect(discoveryHint) {
        if (discoveryHint != true) return@LaunchedEffect
        coroutineScope {
            val showJob = launch(start = CoroutineStart.UNDISPATCHED) { discoveryState.show() }
            try {
                snapshotFlow { discoveryState.isVisible }.first { it }
                // Finish saving even if the user immediately taps or closes the sheet.
                withContext(NonCancellable) {
                    try {
                        context.dataStore.edit { it[PlayerMenuTooltipHintShownKey] = true }
                    } catch (_: IOException) {
                        // A failed write can retry the hint on a later open.
                    }
                }
                delay(3500)
            } finally {
                discoveryState.dismiss()
                showJob.cancel()
                discoveryHint = false
            }
        }
    }

    AddToPlaylistDialog(
        isVisible = showChoosePlaylistDialog,
        onGetSong = { playlist ->
            database.transaction {
                insert(mediaMetadata)
            }
            coroutineScope.launch(Dispatchers.IO) {
                playlist.playlist.browseId?.let { YouTube.addToPlaylist(it, mediaMetadata.id) }
            }
            listOf(mediaMetadata.id)
        },
        onDismiss = {
            showChoosePlaylistDialog = false
        },
    )

    var showSelectArtistDialog by rememberSaveable {
        mutableStateOf(false)
    }

    if (showSelectArtistDialog) {
        ListDialog(
            onDismiss = { showSelectArtistDialog = false },
        ) {
            items(artists) { artist ->
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier =
                        Modifier.fillParentMaxWidth()
                            .height(ListItemHeight)
                            .clickable {
                                navController.navigate("artist/${artist.id}")
                                showSelectArtistDialog = false
                                playerBottomSheetState.collapseSoft()
                                onDismiss()
                            }
                            .padding(horizontal = 24.dp),
                ) {
                    Text(
                        text = artist.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    var showPitchTempoDialog by rememberSaveable {
        mutableStateOf(false)
    }

    if (showPitchTempoDialog) {
        TempoPitchDialog(
            onDismiss = { showPitchTempoDialog = false },
        )
    }

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .pointerInput(discoveryHint) {
                    if (discoveryHint == false) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed && !it.previousPressed }) {
                                discoveryHint = false
                                break
                            }
                        }
                    }
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp)
                .padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Track actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isListenTogetherGuest) {
                ExpressiveActionButton(
                    icon = R.drawable.radio,
                    label = stringResource(R.string.start_radio),
                    modifier = Modifier.weight(1f),
                    height = 56.dp,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    discoveryState = discoveryState.takeIf { discoveryHint == true },
                    discoveryLabel = discoveryLabel,
                    onDismissDiscovery = { discoveryHint = false },
                    onClick = {
                        Toast.makeText(context, startingRadioText, Toast.LENGTH_SHORT).show()
                        playerConnection.startRadioSeamlessly()
                        onDismiss()
                    },
                )
            }

            Box(Modifier.weight(1f)) {
                ExpressiveActionButton(
                    icon = R.drawable.add,
                    label = stringResource(R.string.player_menu_library_playlists),
                    height = 56.dp,
                    selected = isInLibrary,
                    discoveryState =
                        discoveryState.takeIf { discoveryHint == true && isListenTogetherGuest },
                    discoveryLabel = discoveryLabel,
                    onDismissDiscovery = { discoveryHint = false },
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
                    ExpressivePopupItem(
                        icon =
                            if (isInLibrary) R.drawable.library_add_check
                            else R.drawable.library_add,
                        label =
                            stringResource(
                                if (isInLibrary) R.string.remove_from_library
                                else R.string.add_to_library,
                            ),
                        color =
                            if (isInLibrary) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent,
                        contentColor =
                            if (isInLibrary) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                        onClick = {
                            showAddMenu = false
                            playerConnection.toggleLibrary()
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
                }
            }

            val isDownloaded = download?.state == Download.STATE_COMPLETED
            val isDownloading =
                download?.state == Download.STATE_QUEUED ||
                    download?.state == Download.STATE_DOWNLOADING
            ExpressiveActionButton(
                icon = if (isDownloaded) R.drawable.offline else R.drawable.download,
                label =
                    stringResource(
                        if (isDownloaded || isDownloading) R.string.remove_download
                        else R.string.action_download,
                    ),
                modifier = Modifier.weight(1f),
                height = 56.dp,
                selected = isDownloaded,
                loading = isDownloading,
                color =
                    if (isDownloaded) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.primaryContainer,
                contentColor =
                    if (isDownloaded) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = {
                    if (isDownloaded || isDownloading) {
                        DownloadService.sendRemoveDownload(
                            context,
                            ExoDownloadService::class.java,
                            mediaMetadata.id,
                            false,
                        )
                    } else {
                        database.transaction { insert(mediaMetadata) }
                        val downloadRequest =
                            DownloadRequest.Builder(mediaMetadata.id, mediaMetadata.id.toUri())
                                .setCustomCacheKey(mediaMetadata.id)
                                .setData(mediaMetadata.title.toByteArray())
                                .build()
                        DownloadService.sendAddDownload(
                            context,
                            ExoDownloadService::class.java,
                            downloadRequest,
                            false,
                        )
                    }
                },
            )

            Row(
                modifier = Modifier.weight(2f),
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
                    onClick = {
                        val intent =
                            android.content.Intent().apply {
                                action = android.content.Intent.ACTION_SEND
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, shareUrl)
                            }
                        context.startActivity(android.content.Intent.createChooser(intent, null))
                        onDismiss()
                    },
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
                    onClick = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(mediaMetadata.title, shareUrl),
                        )
                        Toast.makeText(context, linkCopiedText, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                )
            }
        }

        // Playback and stream actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isQueueTrigger != true) {
                ExpressiveActionButton(
                    icon = R.drawable.tune,
                    label = stringResource(R.string.player_menu_speed_pitch),
                    modifier = Modifier.weight(1f),
                    selected = isTempoPitchModified,
                    color =
                        if (isTempoPitchModified) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor =
                        if (isTempoPitchModified) MaterialTheme.colorScheme.onSecondary
                        else MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { showPitchTempoDialog = true },
                )
                ExpressiveActionButton(
                    icon = R.drawable.equalizer,
                    label = stringResource(R.string.equalizer),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        navController.navigate("equalizer")
                        onDismiss()
                    },
                )
            }
            ExpressiveActionButton(
                icon = R.drawable.replay,
                label = stringResource(R.string.player_menu_retry_stream),
                modifier = Modifier.weight(1f),
                onClick = {
                    playerConnection.service.retryCurrentStream()
                    onDismiss()
                },
            )
            MusicBlockActions(
                metadata = mediaMetadata,
                onDismiss = onDismiss,
                popup = true,
                modifier = Modifier.weight(1f),
            )
        }

        // 3. Navigation Chips (strictly links)
        if (artists.isNotEmpty() || mediaMetadata.album != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (artists.isNotEmpty()) {
                    AssistChip(
                        onClick = {
                            if (mediaMetadata.artists.size == 1) {
                                navController.navigate("artist/${mediaMetadata.artists[0].id}")
                                playerBottomSheetState.collapseSoft()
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
                }
                if (mediaMetadata.album != null) {
                    AssistChip(
                        onClick = {
                            navController.navigate("album/${mediaMetadata.album.id}")
                            playerBottomSheetState.collapseSoft()
                            onDismiss()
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

        // Bottom volume pill
        if (isQueueTrigger != true) {
            val currentVol = if (isCasting) castVolume else playerVolume.value
            val volumeLabel = stringResource(R.string.volume)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (isCasting && castDeviceName != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.cast),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.casting_to, castDeviceName ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = {
                                val next =
                                    if (currentVol > 0f) {
                                        lastVolumeBeforeMute = currentVol
                                        0f
                                    } else {
                                        lastVolumeBeforeMute.coerceAtLeast(0.2f)
                                    }
                                if (isCasting) castHandler?.setVolume(next)
                                else playerConnection.service.playerVolume.value = next
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                painter =
                                    painterResource(
                                        if (currentVol <= 0f) R.drawable.volume_off
                                        else R.drawable.volume_up,
                                    ),
                                contentDescription =
                                    stringResource(
                                        if (currentVol <= 0f) R.string.unmute else R.string.mute,
                                    ),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Slider(
                            value = currentVol.coerceIn(0f, 1f),
                            onValueChange = { volume ->
                                if (isCasting) castHandler?.setVolume(volume)
                                else playerConnection.service.playerVolume.value = volume
                            },
                            modifier =
                                Modifier.weight(1f).semantics { contentDescription = volumeLabel },
                        )
                        Text(
                            text = "${(currentVol * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(min = 38.dp),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("DEPRECATION")
@Composable
private fun ExpressiveActionTooltip(
    label: String,
    discoveryState: TooltipState? = null,
    discoveryLabel: String? = null,
    onDismissDiscovery: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val normalState = rememberTooltipState()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            Surface(
                modifier =
                    if (discoveryState != null) Modifier.clickable(onClick = onDismissDiscovery)
                    else Modifier,
                shape = ActionTooltipShape,
                color =
                    if (colors.surface == Color.Black) Color.Black else colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.75f)),
                shadowElevation = 8.dp,
            ) {
                Text(
                    text = if (discoveryState != null) discoveryLabel ?: label else label,
                    style = MaterialTheme.typography.labelMedium,
                    modifier =
                        Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 14.dp),
                )
            }
        },
        state = discoveryState ?: normalState,
        onDismissRequest = if (discoveryState != null) onDismissDiscovery else null,
        focusable = false,
        enableUserInput = discoveryState == null,
        content = content,
    )
}

private object ActionTooltipShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(density) {
            val width = size.width
            val height = size.height
            val bodyHeight = (height - 6.dp.toPx()).coerceAtLeast(0f)
            val radius = minOf(bodyHeight / 2f, width / 2f)
            val center = width / 2f
            val pointerHalfWidth = minOf(6.dp.toPx(), (center - radius).coerceAtLeast(0f))
            Outline.Generic(
                Path().apply {
                    moveTo(radius, 0f)
                    lineTo(width - radius, 0f)
                    quadraticTo(width, 0f, width, radius)
                    lineTo(width, bodyHeight - radius)
                    quadraticTo(width, bodyHeight, width - radius, bodyHeight)
                    lineTo(center + pointerHalfWidth, bodyHeight)
                    lineTo(center, height)
                    lineTo(center - pointerHalfWidth, bodyHeight)
                    lineTo(radius, bodyHeight)
                    quadraticTo(0f, bodyHeight, 0f, bodyHeight - radius)
                    lineTo(0f, radius)
                    quadraticTo(0f, 0f, radius, 0f)
                    close()
                },
            )
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveActionButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    selected: Boolean = false,
    loading: Boolean = false,
    color: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    shape: Shape? = null,
    discoveryState: TooltipState? = null,
    discoveryLabel: String? = null,
    onDismissDiscovery: () -> Unit = {},
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val radius by
        animateDpAsState(
            targetValue = if (pressed) 12.dp else if (selected) 16.dp else height / 2,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "player_action_corner",
        )
    Box(modifier = modifier) {
        ExpressiveActionTooltip(
            label = label,
            discoveryState = discoveryState,
            discoveryLabel = discoveryLabel,
            onDismissDiscovery = onDismissDiscovery,
        ) {
            Surface(
                onClick = onClick,
                shape = shape ?: RoundedCornerShape(radius),
                color = color,
                contentColor = contentColor,
                interactionSource = interactionSource,
                modifier = Modifier.fillMaxWidth().height(height),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp).semantics { contentDescription = label },
                            strokeWidth = 2.dp,
                            color = contentColor,
                            trackColor = Color.Transparent,
                        )
                    } else {
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = label,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExpressiveActionPopup(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val pureBlack = colors.surface == Color.Black
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = if (pureBlack) Color.Black else colors.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border =
            BorderStroke(
                1.dp,
                if (pureBlack) colors.primary.copy(alpha = 0.35f)
                else colors.outlineVariant.copy(alpha = 0.4f),
            ),
    ) {
        Column(
            modifier = Modifier.widthIn(min = 196.dp).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

@Composable
internal fun ExpressivePopupItem(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    color: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = color,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveMenuToggleIcon(
    selected: Boolean,
    @DrawableRes iconRes: Int,
    selectedContainer: Color,
    selectedContent: Color,
    reducedMotion: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by
        animateDpAsState(
            targetValue =
                when {
                    isPressed -> 8.dp
                    selected -> 12.dp
                    else -> 20.dp
                },
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "menu_toggle_corner",
        )
    val bg by
        animateColorAsState(
            targetValue =
                if (selected) selectedContainer
                else MaterialTheme.colorScheme.surfaceContainerHighest,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "menu_toggle_bg",
        )
    val fg by
        animateColorAsState(
            targetValue =
                if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "menu_toggle_fg",
        )
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier.size(40.dp)
                .clip(RoundedCornerShape(cornerRadius))
                .background(bg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveConnectedToggle(
    selected: Boolean,
    @DrawableRes iconRes: Int,
    label: String,
    shape: RoundedCornerShape,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cornerRadius by
        animateDpAsState(
            targetValue =
                when {
                    isPressed -> 8.dp
                    selected -> 12.dp
                    else -> 0.dp
                },
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "connected_toggle_corner",
        )
    val bg by
        animateColorAsState(
            targetValue =
                if (selected) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.secondaryContainer,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "connected_toggle_bg",
        )
    val fg by
        animateColorAsState(
            targetValue =
                if (selected) MaterialTheme.colorScheme.onSecondary
                else MaterialTheme.colorScheme.onSecondaryContainer,
            animationSpec =
                if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "connected_toggle_fg",
        )
    val effectiveShape = if (selected || isPressed) RoundedCornerShape(cornerRadius) else shape
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier =
            modifier
                .height(48.dp)
                .clip(effectiveShape)
                .background(bg)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 10.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TempoPitchDialog(onDismiss: () -> Unit) {
    val playerConnection = LocalPlayerConnection.current ?: return
    var tempo by rememberPreference(PlaybackTempoKey, defaultValue = 1.0f)
    var transposeValue by rememberPreference(PlaybackPitchKey, defaultValue = 0)
    val updatePlaybackParameters = { newTempo: Float, newTranspose: Int ->
        playerConnection.player.playbackParameters =
            PlaybackParameters(newTempo, 2f.pow(newTranspose.toFloat() / 12))
    }
    val listenTogetherManager = com.music.vivi.LocalListenTogetherManager.current
    val isInRoom = listenTogetherManager?.isInRoom ?: false

    AlertDialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.tempo_and_pitch))
        },
        dismissButton = {
            TextButton(
                onClick = {
                    tempo = 1f
                    transposeValue = 0
                    updatePlaybackParameters(1f, 0)
                },
            ) {
                Text(stringResource(R.string.reset))
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
            ) {
                Text(stringResource(android.R.string.ok))
            }
        },
        text = {
            Column {
                if (!isInRoom) {
                    ValueAdjuster(
                        icon = R.drawable.speed,
                        currentValue = tempo,
                        values = (0..35).map { round((0.25f + it * 0.05f) * 100) / 100 },
                        onValueUpdate = {
                            tempo = it
                            updatePlaybackParameters(it, transposeValue)
                        },
                        valueText = { "x$it" },
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                ValueAdjuster(
                    icon = R.drawable.discover_tune,
                    currentValue = transposeValue,
                    values = (-12..12).toList(),
                    onValueUpdate = {
                        transposeValue = it
                        updatePlaybackParameters(tempo, it)
                    },
                    valueText = { "${if (it > 0) "+" else ""}$it" },
                )
            }
        },
    )
}

@Composable
fun <T> ValueAdjuster(
    @DrawableRes icon: Int,
    currentValue: T,
    values: List<T>,
    onValueUpdate: (T) -> Unit,
    valueText: (T) -> String,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(28.dp),
        )

        IconButton(
            enabled = currentValue != values.first(),
            onClick = {
                onValueUpdate(values[values.indexOf(currentValue) - 1])
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.remove),
                contentDescription = null,
            )
        }

        Text(
            text = valueText(currentValue),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(80.dp),
        )

        IconButton(
            enabled = currentValue != values.last(),
            onClick = {
                onValueUpdate(values[values.indexOf(currentValue) + 1])
            },
        ) {
            Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = null,
            )
        }
    }
}

@Composable
fun ListenTogetherDialog(
    visible: Boolean,
    mediaMetadata: MediaMetadata?,
    onDismiss: () -> Unit,
) {
    if (!visible) return

    val context = LocalContext.current
    val listenTogetherManager = com.music.vivi.LocalListenTogetherManager.current

    // Handle case where manager is not available
    if (listenTogetherManager == null) {
        ListDialog(onDismiss = onDismiss) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.group),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.listen_together),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.listen_together_not_configured),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = onDismiss,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                    ) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
        return
    }

    val connectionState by listenTogetherManager.connectionState.collectAsState()
    val roomState by listenTogetherManager.roomState.collectAsState()
    val userId by listenTogetherManager.userId.collectAsState()
    val pendingJoinRequests by listenTogetherManager.pendingJoinRequests.collectAsState()
    val pendingSuggestions by listenTogetherManager.pendingSuggestions.collectAsState()

    // Load saved username
    var savedUsername by rememberPreference(com.music.vivi.constants.ListenTogetherUsernameKey, "")
    var roomCodeInput by rememberSaveable { mutableStateOf("") }
    var usernameInput by rememberSaveable { mutableStateOf(savedUsername) }

    // Local UI state for join/create actions
    var isCreatingRoom by rememberSaveable { mutableStateOf(false) }
    var isJoiningRoom by rememberSaveable { mutableStateOf(false) }
    var joinErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    // User action menu state
    var selectedUserForMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedUsername by rememberSaveable { mutableStateOf<String?>(null) }

    // Localized helper strings
    val waitingForApprovalText = stringResource(R.string.waiting_for_approval)
    val invalidRoomCodeText = stringResource(R.string.invalid_room_code)
    val joinRequestDeniedText = stringResource(R.string.join_request_denied)

    // User action menu dialog
    if (selectedUserForMenu != null && selectedUsername != null) {
        ListDialog(
            onDismiss = {
                selectedUserForMenu = null
                selectedUsername = null
            },
        ) {
            item {
                Row(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.group),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.manage_user),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = selectedUsername ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }

            // Kick button
            item {
                Surface(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
                            selectedUserForMenu?.let {
                                listenTogetherManager.kickUser(it, "Removed by host")
                            }
                            selectedUserForMenu = null
                            selectedUsername = null
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.kick_user),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = stringResource(R.string.kick_user_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Permanently kick button
            item {
                Surface(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
                            selectedUserForMenu?.let { userId ->
                                selectedUsername?.let { username ->
                                    listenTogetherManager.blockUser(username)
                                    listenTogetherManager.kickUser(
                                        userId,
                                        R.string.user_blocked_by_host.toString(),
                                    )
                                }
                            }
                            selectedUserForMenu = null
                            selectedUsername = null
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.permanently_kick_user),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.permanently_kick_user_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Transfer ownership button
            item {
                Surface(
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable {
                            selectedUserForMenu?.let {
                                listenTogetherManager.transferHost(it)
                            }
                            selectedUserForMenu = null
                            selectedUsername = null
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.crown),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.transfer_ownership),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.transfer_ownership_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
        return
    }

    // Sync usernameInput when savedUsername changes
    LaunchedEffect(savedUsername) {
        if (usernameInput.isBlank() && savedUsername.isNotBlank()) {
            usernameInput = savedUsername
        }
    }

    // Listen to low level events to update UI state (join rejected, approved, room created)
    LaunchedEffect(listenTogetherManager) {
        listenTogetherManager.events.collect { event ->
            when (event) {
                is ListenTogetherEvent.JoinRejected -> {
                    val reason = event.reason
                    joinErrorMessage =
                        when {
                            reason.isNullOrBlank() -> joinRequestDeniedText
                            reason.contains("invalid", ignoreCase = true) == true ->
                                invalidRoomCodeText
                            else -> "$joinRequestDeniedText: $reason"
                        }
                    isJoiningRoom = false
                    isCreatingRoom = false
                }

                is ListenTogetherEvent.JoinApproved -> {
                    isJoiningRoom = false
                    joinErrorMessage = null
                }

                is ListenTogetherEvent.RoomCreated -> {
                    isCreatingRoom = false
                    val clipboard =
                        context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as android.content.ClipboardManager
                    val clip =
                        android.content.ClipData.newPlainText("ListenTogetherRoom", event.roomCode)
                    clipboard.setPrimaryClip(clip)
                }

                else -> {
                    /* ignore other events here */
                }
            }
        }
    }

    // Check if already in a room
    val isInRoom = listenTogetherManager.isInRoom
    val isHost = roomState?.hostId == userId

    ListDialog(onDismiss = onDismiss) {
        // Header - Icon on left, text left-aligned
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    painter = painterResource(R.drawable.group),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text =
                        if (isInRoom) {
                            if (isHost) stringResource(R.string.hosting_room)
                            else stringResource(R.string.in_room)
                        } else {
                            stringResource(R.string.listen_together)
                        },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Connection status
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color =
                    when (connectionState) {
                        ConnectionState.CONNECTED ->
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        ConnectionState.CONNECTING,
                        ConnectionState.RECONNECTING ->
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                        ConnectionState.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                        ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant
                    },
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier.size(10.dp)
                                    .background(
                                        color =
                                            when (connectionState) {
                                                ConnectionState.CONNECTED ->
                                                    MaterialTheme.colorScheme.primary
                                                ConnectionState.CONNECTING,
                                                ConnectionState.RECONNECTING ->
                                                    MaterialTheme.colorScheme.secondary
                                                ConnectionState.ERROR ->
                                                    MaterialTheme.colorScheme.error
                                                ConnectionState.DISCONNECTED ->
                                                    MaterialTheme.colorScheme.outline
                                            },
                                        shape = RoundedCornerShape(50),
                                    ),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text =
                                when (connectionState) {
                                    ConnectionState.CONNECTED ->
                                        stringResource(R.string.listen_together_connected)
                                    ConnectionState.CONNECTING ->
                                        stringResource(R.string.listen_together_connecting)
                                    ConnectionState.RECONNECTING ->
                                        stringResource(R.string.listen_together_reconnecting)
                                    ConnectionState.ERROR ->
                                        stringResource(R.string.listen_together_error)
                                    ConnectionState.DISCONNECTED ->
                                        stringResource(R.string.listen_together_disconnected)
                                },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color =
                                when (connectionState) {
                                    ConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
                                    ConnectionState.CONNECTING,
                                    ConnectionState.RECONNECTING ->
                                        MaterialTheme.colorScheme.secondary
                                    ConnectionState.ERROR -> MaterialTheme.colorScheme.error
                                    ConnectionState.DISCONNECTED ->
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }

                    if (
                        connectionState == ConnectionState.CONNECTING ||
                            connectionState == ConnectionState.RECONNECTING
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (
                            connectionState == ConnectionState.DISCONNECTED ||
                                connectionState == ConnectionState.ERROR
                        ) {
                            Button(
                                onClick = { listenTogetherManager.connect() },
                                modifier = Modifier.weight(1f),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                            ) {
                                Text(
                                    stringResource(R.string.connect),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else {
                            Button(
                                onClick = { listenTogetherManager.disconnect() },
                                modifier = Modifier.weight(1f),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                            ) {
                                Text(
                                    stringResource(R.string.disconnect),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            FilledTonalButton(
                                onClick = { listenTogetherManager.forceReconnect() },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Reconnect", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }

        if (connectionState == ConnectionState.CONNECTED && !isInRoom) {
            item {
                Text(
                    text = stringResource(R.string.listen_together_background_disconnect_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (isInRoom) {
            // Room status card
            roomState?.let { room ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.room_code),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = room.roomCode,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 6.sp,
                                )
                            }
                            if (isHost) {
                                Spacer(modifier = Modifier.height(12.dp))
                                val inviteLink =
                                    remember(room.roomCode) {
                                        "https://vivimusic-listen-together.onrender.com/listen?code=${room.roomCode}"
                                    }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            val clipboard =
                                                context.getSystemService(Context.CLIPBOARD_SERVICE)
                                                    as android.content.ClipboardManager
                                            val clip =
                                                android.content.ClipData.newPlainText(
                                                    "Listen Together Link",
                                                    inviteLink,
                                                )
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(
                                                    context,
                                                    R.string.copied_to_clipboard,
                                                    Toast.LENGTH_SHORT,
                                                )
                                                .show()
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.link),
                                            contentDescription = stringResource(R.string.copy_link),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.copy_link))
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    FilledTonalButton(
                                        onClick = {
                                            val clipboard =
                                                context.getSystemService(Context.CLIPBOARD_SERVICE)
                                                    as android.content.ClipboardManager
                                            val clip =
                                                android.content.ClipData.newPlainText(
                                                    "Room Code",
                                                    room.roomCode,
                                                )
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(
                                                    context,
                                                    R.string.copied_to_clipboard,
                                                    Toast.LENGTH_SHORT,
                                                )
                                                .show()
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.content_copy),
                                            contentDescription = stringResource(R.string.copy_code),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.copy_code))
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }

                // Connected users - horizontal layout
                val connectedUsers = room.users.filter { it.isConnected }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.connected_users, connectedUsers.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )

                        // Horizontal scrollable row for users
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            connectedUsers.forEach { user ->
                                // User avatar card
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier =
                                        Modifier.width(72.dp)
                                            .clickable(
                                                enabled = isHost && user.userId != userId,
                                                onClick = {
                                                    selectedUserForMenu = user.userId
                                                    selectedUsername = user.username
                                                },
                                            ),
                                ) {
                                    // Circular avatar
                                    Box(
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Surface(
                                            modifier = Modifier.size(52.dp),
                                            shape = RoundedCornerShape(50),
                                            color =
                                                if (user.isHost) {
                                                    MaterialTheme.colorScheme.primary
                                                } else if (user.userId == userId) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                },
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize(),
                                            ) {
                                                Text(
                                                    text = user.username.take(1).uppercase(),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color =
                                                        if (user.isHost) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else if (user.userId == userId) {
                                                            MaterialTheme.colorScheme.onSecondary
                                                        } else {
                                                            MaterialTheme.colorScheme
                                                                .onSurfaceVariant
                                                        },
                                                )
                                            }
                                        }

                                        // Host/You badge
                                        if (user.isHost || user.userId == userId) {
                                            Surface(
                                                modifier =
                                                    Modifier.align(Alignment.BottomEnd)
                                                        .offset(x = 4.dp, y = 4.dp)
                                                        .size(18.dp),
                                                shape = RoundedCornerShape(50),
                                                color =
                                                    if (user.isHost)
                                                        MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.secondary,
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.fillMaxSize(),
                                                ) {
                                                    Icon(
                                                        painter =
                                                            painterResource(
                                                                if (user.isHost) R.drawable.crown
                                                                else R.drawable.person,
                                                            ),
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(12.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Username
                                    Text(
                                        text = user.username,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight =
                                            if (user.userId == userId) FontWeight.Bold
                                            else FontWeight.Medium,
                                        color =
                                            if (user.isHost) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )

                                    // Role label
                                    if (user.isHost) {
                                        Text(
                                            text = stringResource(R.string.host_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color =
                                                MaterialTheme.colorScheme.primary.copy(
                                                    alpha = 0.8f,
                                                ),
                                        )
                                    } else if (user.userId == userId) {
                                        Text(
                                            text = stringResource(R.string.you_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color =
                                                MaterialTheme.colorScheme.secondary.copy(
                                                    alpha = 0.8f,
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pending join requests (host only)
                if (isHost && pendingJoinRequests.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.pending_requests),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    items(pendingJoinRequests) { request ->
                        Surface(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        modifier = Modifier.size(36.dp),
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondary,
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize(),
                                        ) {
                                            Text(
                                                text = request.username.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondary,
                                            )
                                        }
                                    }
                                    Text(
                                        text = request.username,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            listenTogetherManager.approveJoin(request.userId)
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.check),
                                            contentDescription = stringResource(R.string.approve),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            listenTogetherManager.rejectJoin(
                                                request.userId,
                                                "Rejected by host",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.close),
                                            contentDescription = stringResource(R.string.reject),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pending suggestions (host only)
                if (isHost && pendingSuggestions.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.pending_suggestions),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    items(pendingSuggestions) { suggestion ->
                        Surface(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.queue_music),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = suggestion.trackInfo.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = suggestion.fromUsername,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            listenTogetherManager.approveSuggestion(
                                                suggestion.suggestionId,
                                            )
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.check),
                                            contentDescription = stringResource(R.string.approve),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            listenTogetherManager.rejectSuggestion(
                                                suggestion.suggestionId,
                                                "Rejected by host",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.close),
                                            contentDescription = stringResource(R.string.reject),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Leave room button
                item {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                stringResource(R.string.cancel),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Button(
                            onClick = {
                                listenTogetherManager.leaveRoom()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                ),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.logout),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.leave_room),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        } else {
            // Join/Create room section
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.listen_together_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text(stringResource(R.string.username)) },
                            placeholder = { Text(stringResource(R.string.enter_username)) },
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.person),
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingIcon = {
                                if (usernameInput.isNotBlank()) {
                                    IconButton(onClick = { usernameInput = "" }) {
                                        Icon(painterResource(R.drawable.close), null)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        HorizontalDivider()

                        Text(
                            text = stringResource(R.string.join_existing_room),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )

                        OutlinedTextField(
                            value = roomCodeInput,
                            onValueChange = {
                                roomCodeInput =
                                    it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8)
                            },
                            label = { Text(stringResource(R.string.room_code)) },
                            placeholder = { Text("ABCD1234") },
                            supportingText = {
                                Text(
                                    text = "${roomCodeInput.length}/8",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.token),
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Status messages
                        if (isJoiningRoom) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = waitingForApprovalText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }

                        joinErrorMessage?.let { msg ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(12.dp),
                                ) {
                                    Icon(
                                        painterResource(R.drawable.error),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action buttons
            item {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Create Room button (left side)
                        Button(
                            onClick = {
                                val username =
                                    usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                                val finalUsername = username.trim()
                                if (finalUsername.isNotBlank()) {
                                    savedUsername = finalUsername
                                    Toast.makeText(
                                            context,
                                            R.string.creating_room,
                                            Toast.LENGTH_SHORT,
                                        )
                                        .show()
                                    isCreatingRoom = true
                                    isJoiningRoom = false
                                    joinErrorMessage = null
                                    listenTogetherManager.connect()
                                    listenTogetherManager.createRoom(finalUsername)
                                } else {
                                    Toast.makeText(
                                            context,
                                            R.string.error_username_empty,
                                            Toast.LENGTH_SHORT,
                                        )
                                        .show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled =
                                (usernameInput.trim().isNotBlank() || savedUsername.isNotBlank()),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                ),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.add),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.create_room),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        // Join Room button (right side - only visible when room code is complete)
                        if (roomCodeInput.length == 8) {
                            Button(
                                onClick = {
                                    val username =
                                        usernameInput.takeIf { it.isNotBlank() } ?: savedUsername
                                    val finalUsername = username.trim()
                                    if (finalUsername.isNotBlank()) {
                                        savedUsername = finalUsername
                                        Toast.makeText(
                                                context,
                                                context.getString(
                                                    R.string.joining_room,
                                                    roomCodeInput,
                                                ),
                                                Toast.LENGTH_SHORT,
                                            )
                                            .show()
                                        isJoiningRoom = true
                                        isCreatingRoom = false
                                        joinErrorMessage = null
                                        listenTogetherManager.connect()
                                        listenTogetherManager.joinRoom(roomCodeInput, finalUsername)
                                    } else {
                                        Toast.makeText(
                                                context,
                                                R.string.error_username_empty,
                                                Toast.LENGTH_SHORT,
                                            )
                                            .show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled =
                                    (usernameInput.trim().isNotBlank() ||
                                        savedUsername.isNotBlank()),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                    ),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.login),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.join_room),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.cancel),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
