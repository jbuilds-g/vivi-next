package com.music.vivi.ui.screens.playlist

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalDownloadUtil
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.*
import com.music.vivi.models.SmartListeningRule
import com.music.vivi.models.SmartPlaylistDefinition
import com.music.vivi.models.SmartPlaylistOrder
import com.music.vivi.ui.component.SongListItem
import com.music.vivi.ui.component.snackbar.SnackbarManager
import com.music.vivi.utils.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSmartPlaylistScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    playlistId: String?,
    syncOnCreate: Boolean = false,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val downloads = LocalDownloadUtil.current.downloads
    val scope = rememberCoroutineScope()
    val stored by rememberPreference(SmartPlaylistsKey, "")
    val initial =
        remember(stored, playlistId) {
            SmartPlaylistStore.decode(stored).firstOrNull { it.id == playlistId }
        }
    val hideExplicit by rememberPreference(HideExplicitKey, false)
    val hideVideo by rememberPreference(HideVideoSongsKey, false)
    val provider by rememberPreference(AiProviderKey, "OpenRouter")
    val apiKey by rememberPreference(OpenRouterApiKey, "")
    val baseUrl by
        rememberPreference(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
    val model by rememberPreference(OpenRouterModelKey, "qwen/qwen3.7-flash")
    val cookie by rememberPreference(InnerTubeCookieKey, "")
    val syncEnabled by rememberPreference(YtmSyncKey, true)
    val canSync = cookie.isNotBlank() && syncEnabled
    val configured =
        provider != "DeepL" &&
            apiKey.isNotBlank() &&
            baseUrl.startsWith("https://", ignoreCase = true) &&
            model.isNotBlank()

    var prompt by rememberSaveable(playlistId) { mutableStateOf(initial?.aiPrompt.orEmpty()) }
    var allowMetadata by rememberSaveable { mutableStateOf(false) }
    var syncSelected by
        rememberSaveable(playlistId) {
            mutableStateOf(syncOnCreate && playlistId == null)
        }
    var name by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<AiPlaylistPreview?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var generating by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val busy = generating || saving

    LaunchedEffect(initial?.id) {
        if (prompt.isBlank()) prompt = initial?.aiPrompt.orEmpty()
    }

    LazyColumn(
        contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Icon(
                                painterResource(R.drawable.sparks),
                                contentDescription = null,
                                modifier = Modifier.padding(12.dp).size(28.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.ai_playlist_describe),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                provider,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = {
                            prompt = it.take(1500)
                            preview = null
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        minLines = 3,
                        maxLines = 6,
                        label = { Text(stringResource(R.string.ai_playlist_prompt)) },
                        placeholder = { Text(stringResource(R.string.ai_playlist_example)) },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.ai_playlist_metadata),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                stringResource(R.string.ai_playlist_privacy),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = allowMetadata,
                            onCheckedChange = {
                                allowMetadata = it
                                preview = null
                                error = null
                            },
                            enabled = !busy,
                        )
                    }
                    if (!configured) {
                        Text(
                            stringResource(R.string.ai_playlist_config_required),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(
                            onClick = { navController.navigate("settings/ai") },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.ai_playlist_open_settings))
                        }
                    }
                    Button(
                        enabled =
                            configured &&
                                !busy &&
                                prompt.isNotBlank() &&
                                (playlistId == null || initial != null),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            generating = true
                            error = null
                            preview = null
                            scope.launch {
                                try {
                                    val result =
                                        AiSmartPlaylistGenerator.generate(
                                            context,
                                            database,
                                            downloads,
                                            prompt.trim(),
                                            allowMetadata,
                                            hideExplicit,
                                            hideVideo,
                                            initial,
                                        )
                                    name = result.definition.name
                                    preview = result
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (failure: AiPlaylistException) {
                                    error =
                                        when (failure.problem) {
                                            AiPlaylistProblem.CONFIGURATION ->
                                                R.string.ai_playlist_config_required
                                            AiPlaylistProblem.CONSENT ->
                                                R.string.ai_playlist_consent_required
                                            AiPlaylistProblem.UNSUPPORTED ->
                                                R.string.ai_playlist_unsupported
                                            AiPlaylistProblem.EMPTY ->
                                                R.string.smart_playlist_no_matches
                                        }
                                } catch (_: Exception) {
                                    error = R.string.ai_playlist_generation_failed
                                } finally {
                                    generating = false
                                }
                            }
                        },
                    ) {
                        if (generating)
                            CircularProgressIndicator(
                                Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        else Icon(painterResource(R.drawable.sparks), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                if (generating) R.string.ai_playlist_generating
                                else if (preview != null) R.string.ai_playlist_regenerate
                                else R.string.ai_playlist_generate,
                            ),
                        )
                    }
                    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            }
        }

        val result = preview
        if (result != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            stringResource(
                                R.string.ai_playlist_preview_count,
                                result.songs.size,
                                result.definition.limit,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (result.songs.size < result.definition.limit) {
                            Text(
                                stringResource(R.string.ai_playlist_shortfall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AiPlaylistRuleSummary(result.definition)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(120) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.smart_playlist_name)) },
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.ai_playlist_sync_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    stringResource(
                                        if (canSync) R.string.ai_playlist_sync_description
                                        else R.string.ai_playlist_sync_unavailable,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(
                                checked = syncSelected && canSync,
                                onCheckedChange = { syncSelected = it },
                                enabled = canSync && !busy,
                            )
                        }
                        Button(
                            enabled = !busy && name.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                saving = true
                                scope.launch {
                                    val definition = result.definition.copy(name = name.trim())
                                    try {
                                        val latest =
                                            smartPlaylistSongs(
                                                    database,
                                                    downloads,
                                                    definition,
                                                    hideExplicit,
                                                    hideVideo,
                                                )
                                                .first()
                                        if (latest.isEmpty()) {
                                            preview = null
                                            error = R.string.smart_playlist_no_matches
                                            return@launch
                                        }
                                        if (latest.map { it.id } != result.songs.map { it.id }) {
                                            preview = result.copy(songs = latest)
                                            SnackbarManager.show(
                                                R.string.ai_playlist_preview_changed,
                                            )
                                            return@launch
                                        }
                                        SmartPlaylistStore.save(context, definition)
                                        if (syncSelected) {
                                            try {
                                                val count =
                                                    SmartPlaylistSync.sync(
                                                        context,
                                                        definition.id,
                                                        latest,
                                                    )
                                                SnackbarManager.show(
                                                    R.string.ai_playlist_sync_success,
                                                    messageArgs = count,
                                                )
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                SnackbarManager.show(
                                                    R.string.ai_playlist_sync_failed,
                                                )
                                            }
                                        }
                                        if (initial != null) navController.navigateUp()
                                        else {
                                            navController.navigateUp()
                                            navController.navigate(
                                                "smart_playlist/${definition.id}",
                                            )
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        SnackbarManager.show(R.string.smart_playlist_save_error)
                                    } finally {
                                        saving = false
                                    }
                                }
                            },
                        ) {
                            if (saving)
                                CircularProgressIndicator(
                                    Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            else Icon(painterResource(R.drawable.check), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.smart_playlist_save))
                        }
                    }
                }
            }
            itemsIndexed(result.songs, key = { _, song -> song.id }) { index, song ->
                SongListItem(
                    song = song,
                    isSwipeable = false,
                    shape = listItemShape(index, result.songs.size),
                )
            }
        }
    }

    TopAppBar(
        title = { Text(stringResource(R.string.ai_playlist_create)) },
        navigationIcon = {
            IconButton(onClick = { navController.navigateUp() }, enabled = !saving) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = stringResource(R.string.music_navigate_back),
                )
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

@Composable
private fun AiPlaylistRuleSummary(definition: SmartPlaylistDefinition) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.smart_playlist_rules),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            stringResource(
                if (definition.likedOnly) R.string.smart_playlist_liked_only
                else R.string.ai_playlist_library_source,
            ),
        )
        if (definition.downloadedOnly) Text(stringResource(R.string.smart_playlist_downloaded_only))
        if (definition.addedWithinDays > 0)
            Text(stringResource(R.string.ai_playlist_added_within, definition.addedWithinDays))
        when (definition.listeningRule) {
            SmartListeningRule.ANY -> Unit
            SmartListeningRule.RECENT ->
                Text(stringResource(R.string.ai_playlist_played_within, definition.listeningDays))
            SmartListeningRule.NOT_RECENT ->
                Text(
                    stringResource(
                        R.string.ai_playlist_not_played_within,
                        definition.listeningDays,
                    ),
                )
        }
        if (definition.minPlays > 0)
            Text(stringResource(R.string.ai_playlist_min_plays, definition.minPlays))
        if (definition.artist.isNotBlank())
            Text(stringResource(R.string.ai_playlist_artist, definition.artist))
        if (definition.distinctArtists) Text(stringResource(R.string.ai_playlist_distinct_artists))
        Text(
            stringResource(
                when {
                    definition.rankedSongIds != null -> R.string.ai_playlist_saved_selection
                    definition.randomSeed != null -> R.string.ai_playlist_random
                    else ->
                        when (definition.order) {
                            SmartPlaylistOrder.RECENTLY_ADDED -> R.string.smart_playlist_order_added
                            SmartPlaylistOrder.RECENTLY_PLAYED ->
                                R.string.smart_playlist_order_recent
                            SmartPlaylistOrder.MOST_PLAYED -> R.string.smart_playlist_order_plays
                            SmartPlaylistOrder.TITLE -> R.string.smart_playlist_order_title
                        }
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
