/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.screens.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.utils.YouTubeUrlParser
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.SearchListenHistoryKey
import com.music.vivi.constants.SuggestionItemHeight
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.RecentSearchGridItem
import com.music.vivi.ui.component.YouTubeListItem
import com.music.vivi.ui.menu.YouTubeAlbumMenu
import com.music.vivi.ui.menu.YouTubeArtistMenu
import com.music.vivi.ui.menu.YouTubePlaylistMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.listItemShape
import com.music.vivi.viewmodels.OnlineSearchSuggestionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalComposeUiApi::class,
    ExperimentalMaterial3Api::class,
    FlowPreview::class,
)
@Composable
fun OnlineSearchScreen(
    query: String,
    onQueryChange: (TextFieldValue) -> Unit,
    navController: NavController,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit,
    pureBlack: Boolean,
    viewModel: OnlineSearchSuggestionViewModel = hiltViewModel(),
) {
    val database = LocalDatabase.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val haptic = LocalHapticFeedback.current
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val currentState by viewModel.viewState.collectAsState()
    val viewState = currentState.takeIf { it.query == query }
    val suggestions = viewState?.suggestions.orEmpty()
    val historyItems = viewState?.history.orEmpty()
    val results = viewState?.items.orEmpty()
    val suggestionCount = suggestions.size + historyItems.size

    val lazyListState = rememberLazyListState()

    LaunchedEffect(query) {
        if (!YouTubeUrlParser.isYouTubeUrl(query)) delay(300)
        viewModel.query.value = query
    }

    LazyColumn(
        state = lazyListState,
        contentPadding =
            PaddingValues(
                top = 16.dp,
                bottom =
                    LocalPlayerAwareWindowInsets.current
                        .union(WindowInsets.ime)
                        .asPaddingValues()
                        .calculateBottomPadding() + 16.dp,
            ),
        modifier =
            Modifier.fillMaxSize()
                .background(if (pureBlack) Color.Black else MaterialTheme.colorScheme.background),
    ) {
        if (viewState?.recentEvents.orEmpty().isNotEmpty() && query.isEmpty()) {
            item(key = "recent_events_header") {
                Text(
                    text = stringResource(R.string.search_listen_history),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier =
                        Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp).animateItem(),
                )
            }
            item(key = "recent_events_row") {
                val lazyRowState = rememberLazyListState()
                LazyRow(
                    state = lazyRowState,
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    contentPadding =
                        androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp),
                ) {
                    items(
                        viewState?.recentEvents.orEmpty().distinctBy { it.song.song.id },
                        key = { "recent_${it.song.song.id}" },
                    ) { event ->
                        RecentSearchGridItem(
                            event = event,
                            isActive = event.song.song.id == mediaMetadata?.id,
                            isPlaying = event.song.song.id == mediaMetadata?.id && isPlaying,
                            modifier =
                                Modifier.combinedClickable(
                                    onClick = {
                                        if (event.song.song.id == mediaMetadata?.id) {
                                            playerConnection.togglePlayPause()
                                        } else {
                                            scope.launch(Dispatchers.IO) {
                                                val metadata = event.song.toMediaMetadata()
                                                database.query {
                                                    insert(metadata)
                                                }
                                                context.dataStore.edit { prefs ->
                                                    val current =
                                                        prefs[SearchListenHistoryKey]
                                                            ?.split(",")
                                                            ?.filter { it.isNotEmpty() }
                                                            ?: emptyList()
                                                    val newList =
                                                        (listOf(event.song.song.id) +
                                                                current.filter {
                                                                    it != event.song.song.id
                                                                })
                                                            .take(9)
                                                    prefs[SearchListenHistoryKey] =
                                                        newList.joinToString(",")
                                                }
                                            }
                                            playerConnection.playQueue(
                                                YouTubeQueue.radio(event.song.toMediaMetadata()),
                                            )
                                            onDismiss()
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menuState.show {
                                            YouTubeSongMenu(
                                                song =
                                                    SongItem(
                                                        id = event.song.song.id,
                                                        title = event.song.song.title,
                                                        artists =
                                                            event.song.artists.map {
                                                                Artist(id = it.id, name = it.name)
                                                            },
                                                        album = null,
                                                        duration = event.song.song.duration,
                                                        thumbnail =
                                                            event.song.song.thumbnailUrl ?: "",
                                                        explicit = event.song.song.explicit,
                                                        endpoint =
                                                            WatchEndpoint(
                                                                videoId = event.song.song.id,
                                                            ),
                                                    ),
                                                navController = navController,
                                                onDismiss = {
                                                    menuState.dismiss()
                                                    onDismiss()
                                                },
                                            )
                                        }
                                    },
                                ),
                        )
                    }
                }
            }
        }

        if (query.isNotBlank() || suggestionCount > 0) {
            item(key = "suggestions_header") {
                SearchSuggestionsHeader(Modifier.padding(horizontal = 16.dp))
            }
        }
        if (
            viewState == null || (suggestionCount == 0 && results.isEmpty() && query.isNotBlank())
        ) {
            item(key = "suggestions_status") {
                Box(
                    modifier =
                        Modifier.padding(horizontal = 16.dp, vertical = 1.dp)
                            .fillMaxWidth()
                            .clip(listItemShape(index = 1, count = 2))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (viewState == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        Text(stringResource(R.string.no_results_found))
                    }
                }
            }
        }

        itemsIndexed(suggestions, key = { index, it -> "suggestion_${it}_$index" }) { index, query
            ->
            SuggestionItem(
                query = query,
                online = true,
                shape = listItemShape(index + 1, suggestionCount + 1),
                onClick = {
                    onSearch(query)
                    onDismiss()
                },
                onFillTextField = {
                    onQueryChange(TextFieldValue(query, TextRange(query.length)))
                },
                modifier = Modifier.animateItem(),
                pureBlack = pureBlack,
            )
        }

        itemsIndexed(historyItems, key = { index, it -> "history_${it.id}_${it.query}_$index" }) {
            index,
            history ->
            SuggestionItem(
                query = history.query,
                online = false,
                shape = listItemShape(suggestions.size + index + 1, suggestionCount + 1),
                onClick = {
                    onSearch(history.query)
                    onDismiss()
                },
                onDelete = {
                    database.query {
                        delete(history)
                    }
                },
                onFillTextField = {
                    onQueryChange(TextFieldValue(history.query, TextRange(history.query.length)))
                },
                modifier = Modifier.animateItem(),
                pureBlack = pureBlack,
            )
        }

        if (results.isNotEmpty()) {
            item(key = "search_divider") {
                Text(
                    text =
                        stringResource(
                            if (viewState?.isFromLink == true) R.string.parsed_from_link
                            else R.string.top_result,
                        ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp).animateItem(),
                )
            }
            item(key = "search_divider_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        itemsIndexed(results, key = { index, it -> "item_${it.id}_$index" }) { index, item ->
            YouTubeListItem(
                item = item,
                isActive =
                    when (item) {
                        is SongItem -> mediaMetadata?.id == item.id
                        is AlbumItem -> mediaMetadata?.album?.id == item.id
                        else -> false
                    },
                isPlaying = isPlaying,
                shape = listItemShape(index, results.size),
                trailingContent = {
                    IconButton(
                        onClick = {
                            menuState.show {
                                when (item) {
                                    is SongItem ->
                                        YouTubeSongMenu(
                                            song = item,
                                            navController = navController,
                                            onDismiss = {
                                                menuState.dismiss()
                                                onDismiss()
                                            },
                                        )
                                    is AlbumItem ->
                                        YouTubeAlbumMenu(
                                            albumItem = item,
                                            navController = navController,
                                            onDismiss = {
                                                menuState.dismiss()
                                                onDismiss()
                                            },
                                        )
                                    is ArtistItem ->
                                        YouTubeArtistMenu(
                                            artist = item,
                                            onDismiss = {
                                                menuState.dismiss()
                                                onDismiss()
                                            },
                                        )
                                    is PlaylistItem ->
                                        YouTubePlaylistMenu(
                                            playlist = item,
                                            coroutineScope = scope,
                                            onDismiss = {
                                                menuState.dismiss()
                                                onDismiss()
                                            },
                                        )
                                }
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_vert),
                            contentDescription = null,
                        )
                    }
                },
                modifier =
                    Modifier.combinedClickable(
                            onClick = {
                                when (item) {
                                    is SongItem -> {
                                        if (item.id == mediaMetadata?.id) {
                                            playerConnection.togglePlayPause()
                                        } else {
                                            scope.launch(Dispatchers.IO) {
                                                val metadata = item.toMediaMetadata()
                                                database.query {
                                                    insert(metadata)
                                                }
                                                context.dataStore.edit { prefs ->
                                                    val current =
                                                        prefs[SearchListenHistoryKey]
                                                            ?.split(",")
                                                            ?.filter { it.isNotEmpty() }
                                                            ?: emptyList()
                                                    val newList =
                                                        (listOf(item.id) +
                                                                current.filter { it != item.id })
                                                            .take(9)
                                                    prefs[SearchListenHistoryKey] =
                                                        newList.joinToString(",")
                                                }
                                            }
                                            playerConnection.playQueue(
                                                YouTubeQueue.radio(item.toMediaMetadata()),
                                            )
                                            onDismiss()
                                        }
                                    }
                                    is AlbumItem -> {
                                        navController.navigate("album/${item.id}")
                                        onDismiss()
                                    }
                                    is ArtistItem -> {
                                        navController.navigate("artist/${item.id}")
                                        onDismiss()
                                    }
                                    is PlaylistItem -> {
                                        navController.navigate("online_playlist/${item.id}")
                                        onDismiss()
                                    }
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show {
                                    when (item) {
                                        is SongItem ->
                                            YouTubeSongMenu(
                                                song = item,
                                                navController = navController,
                                                onDismiss = {
                                                    menuState.dismiss()
                                                    onDismiss()
                                                },
                                            )
                                        is AlbumItem ->
                                            YouTubeAlbumMenu(
                                                albumItem = item,
                                                navController = navController,
                                                onDismiss = {
                                                    menuState.dismiss()
                                                    onDismiss()
                                                },
                                            )
                                        is ArtistItem ->
                                            YouTubeArtistMenu(
                                                artist = item,
                                                onDismiss = {
                                                    menuState.dismiss()
                                                    onDismiss()
                                                },
                                            )
                                        is PlaylistItem ->
                                            YouTubePlaylistMenu(
                                                playlist = item,
                                                coroutineScope = coroutineScope,
                                                onDismiss = {
                                                    menuState.dismiss()
                                                    onDismiss()
                                                },
                                            )
                                    }
                                }
                            },
                        )
                        .background(
                            if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface,
                        )
                        .animateItem(),
            )
        }
    }
}

@Composable
fun SuggestionItem(
    modifier: Modifier = Modifier,
    query: String,
    online: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    onDelete: () -> Unit = {},
    onFillTextField: () -> Unit,
    pureBlack: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .padding(horizontal = 16.dp, vertical = 1.dp)
                .fillMaxWidth()
                .height(SuggestionItemHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onClick)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)),
    ) {
        Icon(
            painterResource(if (online) R.drawable.search else R.drawable.history),
            contentDescription = null,
            modifier = Modifier.padding(horizontal = 16.dp).alpha(0.5f),
        )

        Text(
            text = query,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (!online) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.alpha(0.5f),
            ) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = null,
                )
            }
        }

        IconButton(
            onClick = onFillTextField,
            modifier = Modifier.alpha(0.5f),
        ) {
            Icon(
                painter = painterResource(R.drawable.arrow_top_left),
                contentDescription = null,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchSuggestionsHeader(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.suggestions),
        style = MaterialTheme.typography.headlineSmallEmphasized,
        modifier =
            modifier
                .fillMaxWidth()
                .clip(listItemShape(index = 0, count = 2))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(16.dp),
    )
}
