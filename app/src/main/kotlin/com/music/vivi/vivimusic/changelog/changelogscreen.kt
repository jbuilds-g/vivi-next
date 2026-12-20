/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.vivimusic.changelog



import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.vivi.vivimusic.updater.FORK_REPOSITORY
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.vivimusic.updater.ChangelogSection
import com.music.vivi.vivimusic.updater.SDUIBlock
import com.music.vivi.vivimusic.updater.RenderSDUIBlock
import com.music.vivi.vivimusic.updater.parseSDUIBlock
import com.music.vivi.vivimusic.updater.parseMarkdownAndUrls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChangelogScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    var changelogSections by remember { mutableStateOf<List<ChangelogSection>>(emptyList()) }
    var updateImage by remember { mutableStateOf<String?>(null) }
    var updateDescription by remember { mutableStateOf<String?>(null) }
    var updateWarning by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var showingCached by remember { mutableStateOf(false) }

    var currentVersionTag by remember { mutableStateOf("") }
    var availableReleases by remember { mutableStateOf<List<ReleaseMetadata>>(emptyList()) }
    var refreshCount by remember { mutableStateOf(0) }
    var isFetchingOldReleases by remember { mutableStateOf(false) }

    val pullToRefreshState = rememberPullToRefreshState()
    val isRefreshing = isLoading || isFetchingOldReleases

    val scaleFraction = {
        if (isRefreshing) 1f
        else LinearOutSlowInEasing.transform(pullToRefreshState.distanceFraction).coerceIn(0f, 1f)
    }

    fun parseChangelogJson(changelogData: JSONObject): CachedChangelogData {
        val desc = changelogData.optString("description", null)
        val imageUrl = changelogData.optString("image", null)
        val warning = changelogData.optString("warning", null)
        val changelogArray = changelogData.optJSONArray("changelog")
        
        val sections = mutableListOf<ChangelogSection>()
        if (changelogArray != null) {
            for (i in 0 until changelogArray.length()) {
                val sectionObj = changelogArray.optJSONObject(i)
                if (sectionObj != null) {
                    val title = sectionObj.optString("title", "")
                    val secDesc = sectionObj.optString("description").takeIf { it.isNotBlank() }
                    val itemsArray = sectionObj.optJSONArray("items")
                    val items = mutableListOf<String>()
                    if (itemsArray != null) {
                        for (j in 0 until itemsArray.length()) {
                            items.add(itemsArray.getString(j))
                        }
                    }
                    val blocksArray = sectionObj.optJSONArray("blocks")
                    var blocksList: List<SDUIBlock>? = null
                    if (blocksArray != null) {
                        val sduiList = mutableListOf<SDUIBlock>()
                        for (j in 0 until blocksArray.length()) {
                            sduiList.add(parseSDUIBlock(blocksArray.getJSONObject(j)))
                        }
                        blocksList = sduiList
                    }
                    if (title.isNotBlank() || items.isNotEmpty() || !secDesc.isNullOrBlank() || !blocksList.isNullOrEmpty()) {
                        sections.add(ChangelogSection(title, items, secDesc, blocksList))
                    }
                } else {
                    val item = changelogArray.optString(i, "")
                    if (item.isNotBlank()) {
                        if (sections.isEmpty() || sections[0].title.isNotBlank()) {
                            sections.add(0, ChangelogSection("", mutableListOf()))
                        }
                        val updatedList = sections[0].items.toMutableList()
                        updatedList.add(item)
                        sections[0] = sections[0].copy(items = updatedList)
                    }
                }
            }
        }
        return CachedChangelogData(sections, imageUrl?.takeIf { it.isNotBlank() }, desc?.takeIf { it.isNotBlank() }, warning?.takeIf { it.isNotBlank() })
    }

    LaunchedEffect(refreshCount) {
        isFetchingOldReleases = true
        hasError = false
        try {
            availableReleases = withContext(Dispatchers.IO) {
                val releases = JSONArray(readChangelogUrl("https://api.github.com/repos/$FORK_REPOSITORY/releases"))
                buildList {
                    val formatter = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault())
                    for (index in 0 until releases.length()) {
                        val release = releases.getJSONObject(index)
                        if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
                        val tag = release.getString("tag_name")
                        if (!Regex("v[0-9]+(?:\\.[0-9]+)*-[0-9]+").matches(tag)) continue
                        val assets = release.getJSONArray("assets")
                        if ((0 until assets.length()).none {
                                assets.getJSONObject(it).optString("name") == "changelog.json"
                            }) continue
                        val date = release.optString("published_at")
                        val displayDate = runCatching { ZonedDateTime.parse(date).format(formatter) }.getOrDefault(date)
                        add(ReleaseMetadata(tag, release.optString("name", tag), displayDate, null))
                    }
                }
            }
            if (availableReleases.none { it.tagName == currentVersionTag }) {
                currentVersionTag = availableReleases.firstOrNull()?.tagName.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ChangelogScreen", "Could not load fork releases", e)
            hasError = availableReleases.isEmpty()
        } finally {
            isFetchingOldReleases = false
        }
    }

    LaunchedEffect(currentVersionTag, refreshCount, isFetchingOldReleases) {
        val tag = currentVersionTag
        if (tag.isEmpty() || isFetchingOldReleases) return@LaunchedEffect
        isLoading = true
        hasError = false
        try {
            val (data, cached) = withContext(Dispatchers.IO) {
                val cache = File(context.filesDir, "fork_changelog_$tag.json")
                try {
                    val body = readChangelogUrl("https://github.com/$FORK_REPOSITORY/releases/download/$tag/changelog.json")
                    val parsed = parseChangelogJson(JSONObject(body))
                    runCatching { cache.writeText(body) }
                    parsed to false
                } catch (e: Exception) {
                    if (e is CancellationException || !cache.isFile) throw e
                    parseChangelogJson(JSONObject(cache.readText())) to true
                }
            }
            changelogSections = data.sections
            updateImage = data.image
            updateDescription = data.description
            updateWarning = data.warning
            showingCached = cached
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("ChangelogScreen", "Could not load fork release notes for $tag", e)
            hasError = true
        } finally {
            isLoading = false
        }
    }

    Scaffold(
        modifier = Modifier.pullToRefresh(
            state = pullToRefreshState,
            isRefreshing = isRefreshing,
            onRefresh = { refreshCount++ }
        ),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.changelog_title)) },
                navigationIcon = {
                    IconButton(onClick = navController::navigateUp) {
                        Icon(painterResource(R.drawable.arrow_back), null)
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Version Selection Chips
                if (availableReleases.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            availableReleases.forEachIndexed { index, release ->
                                ToggleButton(
                                    checked = currentVersionTag == release.tagName,
                                    onCheckedChange = {
                                        if (currentVersionTag != release.tagName) {
                                            currentVersionTag = release.tagName
                                        }
                                    },
                                    shapes = when {
                                        availableReleases.size == 1 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                        index == availableReleases.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    },
                                    modifier = Modifier.semantics { role = Role.RadioButton }
                                ) {
                                    Text(
                                        text = release.tagName,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                        if (isFetchingOldReleases) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (hasError && !isRefreshing) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(painterResource(R.drawable.error), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(16.dp))
                            Text(stringResource(R.string.error_loading_changelog), color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else if (availableReleases.isEmpty()) {
                    if (!isRefreshing) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.fork_changelog_no_releases))
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (isLoading && availableReleases.isEmpty()) {
                            // Show nothing or a small loader while initial releases are fetching
                        } else {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = currentVersionTag,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (showingCached) {
                                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                                            Text(stringResource(R.string.cached), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                                
                                updateImage?.let { imageUrl ->
                                    Spacer(modifier = Modifier.height(16.dp))
                                    AsyncImage(
                                        model = imageUrl,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentScale = ContentScale.FillWidth
                                    )
                                }

                                updateDescription?.let { desc ->
                                    Spacer(Modifier.height(16.dp))
                                    val primaryColor = MaterialTheme.colorScheme.primary
                                    val annotatedDesc = desc.trim().parseMarkdownAndUrls(primaryColor)
                                    ClickableText(
                                        text = annotatedDesc,
                                        onClick = { offset ->
                                            annotatedDesc.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (changelogSections.isNotEmpty()) {
                                    changelogSections.forEach { section ->
                                        if (section.title.isNotBlank()) {
                                            Spacer(Modifier.height(16.dp))
                                            Text(
                                                text = section.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.height(8.dp))
                                        } else {
                                            Spacer(Modifier.height(16.dp))
                                        }
                                        
                                        if (!section.description.isNullOrBlank()) {
                                            val primaryColor = MaterialTheme.colorScheme.primary
                                            val annotatedText = section.description.trim().parseMarkdownAndUrls(primaryColor)
                                            ClickableText(
                                                text = annotatedText,
                                                onClick = { offset ->
                                                    annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                        ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                            )
                                        }

                                        section.items.forEach { item ->
                                            val trimmed = item.trim()
                                            val headingMatch = Regex("""^(#{1,6})\s+(.+)$""").matchEntire(trimmed)
                                            if (headingMatch != null) {
                                                val level = headingMatch.groupValues[1].length
                                                val headingText = headingMatch.groupValues[2]
                                                val headingStyle = when (level) {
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
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                Spacer(Modifier.height(4.dp))
                                            } else {
                                                val primaryColor = MaterialTheme.colorScheme.primary
                                                val annotatedText = trimmed.parseMarkdownAndUrls(primaryColor)
                                                Row(modifier = Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    Box(modifier = Modifier.padding(top = 8.dp).size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                                    ClickableText(
                                                        text = annotatedText,
                                                        onClick = { offset ->
                                                            annotatedText.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                                ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                                            }
                                                        },
                                                        style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                                                    )
                                                }
                                            }
                                        }
                                        
                                        section.blocks?.filter { b ->
                                            when (b.type) {
                                                "image", "video" -> !b.url.isNullOrBlank()
                                                "row", "column" -> !b.children.isNullOrEmpty()
                                                else -> true
                                            }
                                        }?.forEach { block ->
                                            Spacer(modifier = Modifier.height(12.dp))
                                            RenderSDUIBlock(block = block)
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                    }
                                }

                                updateWarning?.let { warning ->
                                    Spacer(Modifier.height(24.dp))
                                    Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f), shape = RoundedCornerShape(12.dp)) {
                                        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Icon(painterResource(R.drawable.error), null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                            val annotatedWarning = warning.trim().parseMarkdownAndUrls(MaterialTheme.colorScheme.error)
                                            ClickableText(
                                                text = annotatedWarning,
                                                onClick = { offset ->
                                                    annotatedWarning.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                                        ContextCompat.startActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(it.item)), null)
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onErrorContainer)
                                            )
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
                Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        scaleX = scaleFraction()
                        scaleY = scaleFraction()
                    }
            ) {
                PullToRefreshDefaults.LoadingIndicator(state = pullToRefreshState, isRefreshing = isRefreshing)
            }
        }
    }
}

data class ReleaseMetadata(val tagName: String, val name: String, val date: String, val imageUrl: String?)
data class CachedChangelogData(val sections: List<ChangelogSection>, val image: String?, val description: String?, val warning: String?)

private fun readChangelogUrl(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 15000
        connection.setRequestProperty("Accept", "application/json")
        check(connection.responseCode == HttpURLConnection.HTTP_OK)
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
