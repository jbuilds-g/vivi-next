package com.music.vivi.vivimusic.updater

import android.content.Context
import android.util.Log
import com.music.vivi.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import android.os.SystemClock
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

internal const val FORK_REPOSITORY = "jbuilds-g/vivi-next"
private const val REPOSITORY_ID = 1499991494L
internal const val REPOSITORY_API = "https://api.github.com/repositories/$REPOSITORY_ID"
private const val ACTIONS_URL = "$REPOSITORY_API/actions"
private val repositoryPattern = Regex("jbuilds-g/[A-Za-z0-9_][A-Za-z0-9_.-]*")
private val stableTagPattern = Regex("v[0-9]+(?:\\.[0-9]+)*(?:-[0-9]+)?")
private val stableAssetPattern = Regex("VIVIN-(?:Gms|Foss)-universal-release-vc[0-9]+\\.(?:apk|zip)")
private const val SIGNED_RUN_TITLE = "Signed Android release"
private const val RECENT_RUN_LIMIT = 10
private const val CATALOG_CACHE_MS = 5 * 60 * 1000L
private data class CachedBuild(val build: ActionsUpdate?, val checkedAt: Long)
private val catalogScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val catalogLock = Any()
private val cachedBuilds = mutableMapOf<Pair<UpdateChannel, Boolean>, CachedBuild>()
private val inFlight = mutableMapOf<Pair<UpdateChannel, Boolean>, Deferred<ActionsUpdate?>>()
private val retryAfterElapsed = AtomicLong(0L)

private class CatalogRateLimited(val retryInSeconds: Long) : IOException("GitHub update API rate limit")
private class CatalogHttpError(val status: Int) : IOException("GitHub update API returned HTTP $status")

private fun checkRateLimit() {
    val remaining = retryAfterElapsed.get() - SystemClock.elapsedRealtime()
    if (remaining > 0L) throw CatalogRateLimited((remaining + 999L) / 1000L)
}

enum class UpdateChannel(val branch: String) {
    MAIN("main"),
    DEVELOPMENT("development"),
}

data class ActionsUpdate(
    val downloadUrl: String,
    val versionCode: Int,
    val size: Long,
    val digest: String,
    val title: String,
    val date: String,
    val channel: UpdateChannel,
    val releaseTag: String? = null,
    val releaseNotes: String? = null,
    val runId: Long? = null,
)

internal fun verifiedRepository(id: Long, name: String): String {
    require(id == REPOSITORY_ID && repositoryPattern.matches(name))
    return name
}

private fun JSONObject.verifiedName() = verifiedRepository(getLong("id"), getString("full_name"))

internal fun currentRepository() = readGitHubJson(REPOSITORY_API).verifiedName()

internal fun artifactDownloadUrl(id: Long, repository: String = FORK_REPOSITORY): String =
    "https://nightly.link/$repository/actions/artifacts/$id.zip"

internal fun runDownloadUrl(repository: String, runId: Long, version: Int, foss: Boolean): String {
    require(repositoryPattern.matches(repository) && runId > 0 && version > 0)
    val flavor = if (foss) "Foss" else "Gms"
    return "https://nightly.link/$repository/actions/runs/$runId/VIVIN-$flavor-universal-release-vc$version.zip"
}

internal fun isStableReleaseTag(tag: String): Boolean = stableTagPattern.matches(tag)

internal fun stableReleaseAssetVersion(tag: String, asset: String, foss: Boolean): Int? {
    if (!isStableReleaseTag(tag) || !stableAssetPattern.matches(asset)) return null
    val version = updateArtifactVersion(asset.substringBeforeLast('.'), foss) ?: return null
    val legacyCode = if ('-' in tag) {
        tag.substringAfterLast('-').toIntOrNull() ?: return null
    } else null
    if (legacyCode != null && legacyCode != version) return null
    if (asset.endsWith(".zip") && legacyCode == null) return null
    return version
}

internal fun stableDownloadUrl(tag: String, asset: String, repository: String = FORK_REPOSITORY): String? =
    if (repositoryPattern.matches(repository) &&
        stableReleaseAssetVersion(tag, asset, foss = asset.startsWith("VIVIN-Foss-")) != null
    ) {
        "https://github.com/$repository/releases/download/$tag/$asset"
    } else null

internal fun isForkDownloadUrl(url: String, repository: String = FORK_REPOSITORY): Boolean {
    if (!repositoryPattern.matches(repository)) return false
    val actionsPrefix = "https://nightly.link/$repository/actions/artifacts/"
    if (url.startsWith(actionsPrefix)) {
        val id = url.removePrefix(actionsPrefix).removeSuffix(".zip").toLongOrNull()
        return id != null && id > 0 && url == artifactDownloadUrl(id, repository)
    }
    val releasePrefix = "https://github.com/$repository/releases/download/"
    if (!url.startsWith(releasePrefix)) return false
    val path = url.removePrefix(releasePrefix).split("/")
    return path.size == 2 && url == stableDownloadUrl(path[0], path[1], repository)
}

internal fun isUpdateBuildRun(event: String, title: String): Boolean =
    event == "push" || (event == "workflow_dispatch" && title == SIGNED_RUN_TITLE)

internal fun updateArtifactVersion(name: String, foss: Boolean): Int? {
    val variant = if (foss) "Foss" else "Gms"
    val prefix = "VIVIN-$variant-universal-release-vc"
    if (!name.startsWith(prefix)) return null
    return name.removePrefix(prefix).toIntOrNull()?.takeIf { it > 0 }
}

private fun readGitHubJson(url: String): JSONObject {
    checkRateLimit()
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 10000
        connection.readTimeout = 15000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        val code = connection.responseCode
        val wait = retryDelaySeconds(
            code, connection.getHeaderField("Retry-After"), connection.getHeaderField("X-RateLimit-Remaining"),
            connection.getHeaderField("X-RateLimit-Reset"), System.currentTimeMillis() / 1000L,
        )
        if (wait != null) {
            val until = SystemClock.elapsedRealtime() + wait * 1000L
            retryAfterElapsed.updateAndGet { maxOf(it, until) }
            throw CatalogRateLimited(wait)
        }
        if (code !in 200..299) throw CatalogHttpError(code)
        return connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
    } finally {
        connection.disconnect()
    }
}

private fun latestBuild(channel: UpdateChannel, foss: Boolean): ActionsUpdate? {
    if (channel == UpdateChannel.MAIN) return latestStableRelease(foss)

    val runs = readGitHubJson(
        "$ACTIONS_URL/workflows/android.yml/runs?branch=${channel.branch}&status=success&per_page=$RECENT_RUN_LIMIT"
    ).getJSONArray("workflow_runs")
    for (index in 0 until runs.length()) {
        val run = runs.getJSONObject(index)
        val title = run.optString("display_title")
        if (!isUpdateBuildRun(run.optString("event"), title)) continue
        val runId = run.getLong("id")
        val artifacts = try {
            readGitHubJson("$ACTIONS_URL/runs/$runId/artifacts").getJSONArray("artifacts")
        } catch (error: CatalogHttpError) {
            if (error.status == 404 || error.status == 410) continue
            throw error
        }
        for (artifactIndex in 0 until artifacts.length()) {
            val artifact = artifacts.getJSONObject(artifactIndex)
            val version = updateArtifactVersion(artifact.getString("name"), foss) ?: continue
            val digest = artifact.optString("digest").removePrefix("sha256:")
            if (artifact.getBoolean("expired") || artifact.optLong("size_in_bytes") <= 0 ||
                !digest.matches(Regex("[0-9a-f]{64}"))
            ) continue
            return ActionsUpdate(
                downloadUrl = artifactDownloadUrl(artifact.getLong("id"), run.getJSONObject("repository").verifiedName()),
                runId = runId,
                versionCode = version,
                size = artifact.getLong("size_in_bytes"),
                digest = digest,
                title = title,
                date = artifact.getString("created_at"),
                channel = channel,
            )
        }
    }
    return null
}

private fun latestStableRelease(foss: Boolean): ActionsUpdate? {
    val release = try {
        readGitHubJson("$REPOSITORY_API/releases/latest")
    } catch (error: CatalogHttpError) {
        if (error.status == 404) return null
        throw error
    }
    if (release.optBoolean("draft") || release.optBoolean("prerelease")) return null
    val tag = release.getString("tag_name")
    val assets = release.getJSONArray("assets")
    for (index in 0 until assets.length()) {
        val asset = assets.getJSONObject(index)
        val name = asset.getString("name")
        val version = stableReleaseAssetVersion(tag, name, foss) ?: continue
        val downloadUrl = asset.optString("browser_download_url")
        if (downloadUrl != stableDownloadUrl(tag, name) && downloadUrl != stableDownloadUrl(tag, name, currentRepository())) continue
        val digest = asset.optString("digest").removePrefix("sha256:")
        if (asset.optString("state") != "uploaded" || asset.optLong("size") <= 0 ||
            !digest.matches(Regex("[0-9a-f]{64}"))
        ) continue
        return ActionsUpdate(
            downloadUrl = downloadUrl,
            versionCode = version,
            size = asset.getLong("size"),
            digest = digest,
            title = release.optString("name", tag),
            date = release.getString("published_at"),
            channel = UpdateChannel.MAIN,
            releaseTag = tag,
            releaseNotes = if (release.isNull("body")) null else release.optString("body").takeIf { it.isNotBlank() },
        )
    }
    return null
}

private suspend fun cachedLatestBuild(channel: UpdateChannel, foss: Boolean, refresh: Boolean): ActionsUpdate? {
    val key = channel to foss
    val work = synchronized(catalogLock) {
        inFlight[key]?.let { return@synchronized it }
        val cached = cachedBuilds[key]
        if (!refresh && cached != null && SystemClock.elapsedRealtime() - cached.checkedAt < CATALOG_CACHE_MS) {
            return cached.build
        }
        inFlight.getOrPut(key) {
            catalogScope.async(start = CoroutineStart.LAZY) {
                try {
                    latestBuild(channel, foss).also { build ->
                        synchronized(catalogLock) {
                            cachedBuilds[key] = CachedBuild(build, SystemClock.elapsedRealtime())
                        }
                    }
                } finally {
                    synchronized(catalogLock) { inFlight.remove(key) }
                }
            }
        }
    }
    return work.await()
}

suspend fun checkForUpdate(
    context: Context,
    onSuccess: (ActionsUpdate?) -> Unit,
    onError: () -> Unit,
    onNoBuild: () -> Unit = { onSuccess(null) },
    refresh: Boolean = false,
    onOlderBuild: () -> Unit = { onSuccess(null) },
    onRateLimited: (Long) -> Unit = { onError() },
    onChannelChanged: () -> Unit = {},
) {
    val channel = getUpdateChannel(context)
    try {
        val build = cachedLatestBuild(channel, foss = !BuildConfig.CAST_AVAILABLE, refresh = refresh)
        when {
            getUpdateChannel(context) != channel -> onChannelChanged()
            build == null -> onNoBuild()
            build.versionCode < BuildConfig.VERSION_CODE -> onOlderBuild()
            build.versionCode == BuildConfig.VERSION_CODE -> onSuccess(null)
            else -> onSuccess(build)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: CatalogRateLimited) {
        if (getUpdateChannel(context) == channel) onRateLimited(e.retryInSeconds) else onChannelChanged()
    } catch (e: Exception) {
        Log.e("UpdateCheck", "Could not check for updates on ${channel.branch}", e)
        if (getUpdateChannel(context) == channel) onError() else onChannelChanged()
    }
}
