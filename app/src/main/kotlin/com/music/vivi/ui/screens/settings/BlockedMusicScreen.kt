package com.music.vivi.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.utils.PersonalMusicBlocks

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedMusicScreen(navController: NavController, scrollBehavior: TopAppBarScrollBehavior) {
    val context = LocalContext.current
    val blocks by PersonalMusicBlocks.active.collectAsState()
    LazyColumn(contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()) {
        item {
            Text(
                stringResource(R.string.blocked_music_description),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
        }
        if (blocks.songs.isEmpty() && blocks.artists.isEmpty()) {
            item {
                Text(stringResource(R.string.no_blocked_music), modifier = Modifier.padding(16.dp))
            }
        }
        if (blocks.songs.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.blocked_music_songs),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            items(
                blocks.songs.entries.sortedBy { it.value.lowercase() },
                key = { "song:" + it.key },
            ) { entry ->
                ListItem(
                    headlineContent = { Text(entry.value) },
                    trailingContent = {
                        TextButton(
                            onClick = {
                                PersonalMusicBlocks.set(
                                    context,
                                    false,
                                    entry.key,
                                    entry.value,
                                    false,
                                )
                            },
                        ) {
                            Text(stringResource(R.string.unblock_song_action))
                        }
                    },
                )
            }
        }
        if (blocks.artists.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.blocked_music_artists),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            items(
                blocks.artists.entries.sortedBy { it.value.lowercase() },
                key = { "artist:" + it.key },
            ) { entry ->
                ListItem(
                    headlineContent = { Text(entry.value) },
                    trailingContent = {
                        TextButton(
                            onClick = {
                                PersonalMusicBlocks.set(
                                    context,
                                    true,
                                    entry.key,
                                    entry.value,
                                    false,
                                )
                            },
                        ) {
                            Text(stringResource(R.string.unblock_artist_action))
                        }
                    },
                )
            }
        }
    }
    TopAppBar(
        title = { Text(stringResource(R.string.blocked_music)) },
        navigationIcon = {
            IconButton(onClick = { navController.navigateUp() }) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = stringResource(R.string.music_navigate_back),
                )
            }
        },
        scrollBehavior = scrollBehavior,
    )
}
