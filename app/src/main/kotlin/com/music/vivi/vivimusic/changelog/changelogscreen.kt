/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.vivimusic.changelog

import android.content.Intent
import android.net.Uri
import android.util.AtomicFile
import android.util.Log
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.vivimusic.updater.REPOSITORY_API
import com.music.vivi.vivimusic.updater.isStableReleaseTag
import com.music.vivi.vivimusic.updater.parseMarkdownAndUrls
import com.music.vivi.vivimusic.updater.parseReleaseNotes
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChangelogScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    var hasError by remember { mutableStateOf(false) }
    var showingCached by remember { mutableStateOf(false) }
    var currentVersionTag by remember { mutableStateOf("") }
    var availableReleases by remember { mutableStateOf<List<ReleaseMetadata>>(emptyList()) }
    var refreshCount by remember { mutableStateOf(0) }
    var isFetchingOldReleases by remember { mutableStateOf(true) }

    val selectedRelease = availableReleases.firstOrNull { it.tagName == currentVersionTag }
    val changelogSections =
        remember(selectedRelease?.body) { parseReleaseNotes(selectedRelease?.body.orEmpty()) }
    val pullToRefreshState = rememberPullToRefreshState()
    val isRefreshing = isFetchingOldReleases

    val scaleFraction = {
        if (isRefreshing) 1f
        else LinearOutSlowInEasing.transform(pullToRefreshState.distanceFraction).coerceIn(0f, 1f)
    }

    LaunchedEffect(refreshCount) {
        isFetchingOldReleases = true
        hasError = false
        try {
            val (releases, cached) =
                withContext(Dispatchers.IO) {
                    val cache = AtomicFile(File(context.filesDir, "fork_release_bodies.json"))
                    try {
                        val body = readChangelogUrl("$REPOSITORY_API/releases")
                        val parsed = parseReleases(body)
                        runCatching {
                            val output = cache.startWrite()
                            try {
                                output.write(body.toByteArray(Charsets.UTF_8))
                                cache.finishWrite(output)
                            } catch (e: Exception) {
                                cache.failWrite(output)
                                throw e
                            }
                        }
                        parsed to false
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        parseReleases(cache.readFully().toString(Charsets.UTF_8)) to true
                    }
                }
            availableReleases = releases
            showingCached = cached
            if (availableReleases.none { it.tagName == currentVersionTag }) {
                currentVersionTag = availableReleases.firstOrNull()?.tagName.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ChangelogScreen", "Could not load fork releases", e)
            hasError = availableReleases.isEmpty()
            showingCached = availableReleases.isNotEmpty()
        } finally {
            isFetchingOldReleases = false
        }
    }

    Scaffold(
        modifier =
            Modifier.pullToRefresh(
                state = pullToRefreshState,
                isRefreshing = isRefreshing,
                onRefresh = { refreshCount++ },
            ),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.changelog_title)) },
                navigationIcon = {
                    IconButton(onClick = navController::navigateUp) {
                        Icon(painterResource(R.drawable.arrow_back), null)
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .padding(paddingValues)
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
                    ),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Version Selection Chips
                if (availableReleases.isNotEmpty()) {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement =
                                Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            availableReleases.forEachIndexed { index, release ->
                                ToggleButton(
                                    checked = currentVersionTag == release.tagName,
                                    onCheckedChange = {
                                        if (currentVersionTag != release.tagName) {
                                            currentVersionTag = release.tagName
                                        }
                                    },
                                    shapes =
                                        when {
                                            availableReleases.size == 1 ->
                                                ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            index == 0 ->
                                                ButtonGroupDefaults.connectedLeadingButtonShapes()
                                            index == availableReleases.lastIndex ->
                                                ButtonGroupDefaults.connectedTrailingButtonShapes()
                                            else ->
                                                ButtonGroupDefaults.connectedMiddleButtonShapes()
                                        },
                                    modifier = Modifier.semantics { role = Role.RadioButton },
                                ) {
                                    Text(
                                        text = release.tagName.substringBefore('-'),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                        if (isFetchingOldReleases) {
                            CircularProgressIndicator(
                                modifier = Modifier.padding(start = 8.dp).size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (hasError && !isRefreshing) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painterResource(R.drawable.error),
                                null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                stringResource(R.string.error_loading_changelog),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                } else if (availableReleases.isEmpty()) {
                    if (!isRefreshing) {
                        Box(
                            Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.fork_changelog_no_releases))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        if (isRefreshing && availableReleases.isEmpty()) {
                            // Show nothing or a small loader while initial releases are fetching
                        } else {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = currentVersionTag.substringBefore('-'),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (showingCached) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                stringResource(R.string.cached),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier =
                                                    Modifier.padding(
                                                        horizontal = 8.dp,
                                                        vertical = 4.dp,
                                                    ),
                                            )
                                        }
                                    }
                                }

                                if (changelogSections.isNotEmpty()) {
                                    changelogSections.forEach { section ->
                                        if (section.title.isNotBlank()) {
                                            Spacer(Modifier.height(16.dp))
                                            Text(
                                                text = section.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.height(8.dp))
                                        } else {
                                            Spacer(Modifier.height(16.dp))
                                        }

                                        if (!section.description.isNullOrBlank()) {
                                            val primaryColor = MaterialTheme.colorScheme.primary
                                            val annotatedText =
                                                section.description
                                                    .trim()
                                                    .parseMarkdownAndUrls(primaryColor)
                                            ClickableText(
                                                text = annotatedText,
                                                onClick = { offset ->
                                                    annotatedText
                                                        .getStringAnnotations("URL", offset, offset)
                                                        .firstOrNull()
                                                        ?.let {
                                                            ContextCompat.startActivity(
                                                                context,
                                                                Intent(
                                                                    Intent.ACTION_VIEW,
                                                                    Uri.parse(it.item),
                                                                ),
                                                                null,
                                                            )
                                                        }
                                                },
                                                style =
                                                    MaterialTheme.typography.bodyLarge.copy(
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    ),
                                                modifier =
                                                    Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                            )
                                        }

                                        section.items.forEach { item ->
                                            val trimmed = item.trim()
                                            val headingMatch =
                                                Regex("""^(#{1,6})\s+(.+)$""").matchEntire(trimmed)
                                            if (headingMatch != null) {
                                                val level = headingMatch.groupValues[1].length
                                                val headingText = headingMatch.groupValues[2]
                                                val headingStyle =
                                                    when (level) {
                                                        1 -> MaterialTheme.typography.titleLarge
                                                        2 -> MaterialTheme.typography.titleMedium
                                                        else -> MaterialTheme.typography.titleSmall
                                                    }
                                                Spacer(Modifier.height(12.dp))
                                                Text(
                                                    text = headingText,
                                                    style = headingStyle,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                Spacer(Modifier.height(4.dp))
                                            } else {
                                                val primaryColor = MaterialTheme.colorScheme.primary
                                                val annotatedText =
                                                    trimmed.parseMarkdownAndUrls(primaryColor)
                                                Row(
                                                    modifier = Modifier.padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.Top,
                                                    horizontalArrangement =
                                                        Arrangement.spacedBy(12.dp),
                                                ) {
                                                    Box(
                                                        modifier =
                                                            Modifier.padding(top = 8.dp)
                                                                .size(6.dp)
                                                                .background(
                                                                    MaterialTheme.colorScheme
                                                                        .primary,
                                                                    CircleShape,
                                                                ),
                                                    )
                                                    ClickableText(
                                                        text = annotatedText,
                                                        onClick = { offset ->
                                                            annotatedText
                                                                .getStringAnnotations(
                                                                    "URL",
                                                                    offset,
                                                                    offset,
                                                                )
                                                                .firstOrNull()
                                                                ?.let {
                                                                    ContextCompat.startActivity(
                                                                        context,
                                                                        Intent(
                                                                            Intent.ACTION_VIEW,
                                                                            Uri.parse(it.item),
                                                                        ),
                                                                        null,
                                                                    )
                                                                }
                                                        },
                                                        style =
                                                            MaterialTheme.typography.bodyLarge.copy(
                                                                color =
                                                                    MaterialTheme.colorScheme
                                                                        .onSurface,
                                                            ),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(32.dp))
                            }
                        }
                    }
                }
            }

            // The Loading Indicator at the top center
            Box(
                Modifier.align(Alignment.TopCenter).graphicsLayer {
                    scaleX = scaleFraction()
                    scaleY = scaleFraction()
                },
            ) {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullToRefreshState,
                    isRefreshing = isRefreshing,
                )
            }
        }
    }
}

private data class ReleaseMetadata(val tagName: String, val body: String)

private fun parseReleases(body: String): List<ReleaseMetadata> = buildList {
    val releases = JSONArray(body)
    for (index in 0 until releases.length()) {
        val release = releases.optJSONObject(index) ?: continue
        if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
        val tag = release.optString("tag_name")
        if (!isStableReleaseTag(tag)) continue
        add(ReleaseMetadata(tag, if (release.isNull("body")) "" else release.optString("body")))
    }
}

private fun readChangelogUrl(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 15000
        connection.useCaches = false
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        check(connection.responseCode == HttpURLConnection.HTTP_OK)
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
