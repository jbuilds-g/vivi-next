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

private const val ACTIONS_URL = "https://api.github.com/repos/jbuilds-g/vivi-music/actions"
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
    val artifactId: Long,
    val versionCode: Int,
    val size: Long,
    val digest: String,
    val title: String,
    val date: String,
    val channel: UpdateChannel,
) {
    val downloadUrl: String get() = artifactDownloadUrl(artifactId)
}

internal fun artifactDownloadUrl(id: Long): String =
    "https://nightly.link/jbuilds-g/vivi-music/actions/artifacts/$id.zip"

internal fun isUpdateBuildRun(event: String, title: String): Boolean =
    event == "push" || (event == "workflow_dispatch" && title == SIGNED_RUN_TITLE)

internal fun updateArtifactVersion(name: String, foss: Boolean): Int? {
    val variant = if (foss) "Foss" else "Gms"
    val prefix = "Vivi-$variant-universal-release-vc"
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
                artifactId = artifact.getLong("id"),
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
        Log.e("UpdateCheck", "Could not check Actions builds for ${channel.branch}", e)
        if (getUpdateChannel(context) == channel) onError() else onChannelChanged()
    }
}
