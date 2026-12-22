package com.music.vivi.vivimusic.updater

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.music.vivi.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import org.json.JSONObject

internal const val FORK_REPOSITORY = "jbuilds-g/vivi-next"
private const val REPOSITORY_ID = 1499991494L
internal const val REPOSITORY_API = "https://api.github.com/repositories/$REPOSITORY_ID"
internal const val DEVELOPMENT_RELEASE_TAG = "development-build"
private val repositoryPattern = Regex("jbuilds-g/[A-Za-z0-9_][A-Za-z0-9_.-]*")
private val stableTagPattern = Regex("v[0-9]+(?:\\.[0-9]+)*(?:-[0-9]+)?")
private val stableAssetPattern =
    Regex("VIVIN-(?:Gms|Foss)-universal-release-vc[0-9]+\\.(?:apk|zip)")
private val developmentTitlePattern = Regex("VIVIN Development #([0-9]+)")
private const val CATALOG_CACHE_MS = 5 * 60 * 1000L

private data class CachedBuild(val build: ActionsUpdate?, val checkedAt: Long)

private val catalogScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val catalogLock = Any()
private val cachedBuilds = mutableMapOf<Pair<UpdateChannel, Boolean>, CachedBuild>()
private val inFlight = mutableMapOf<Pair<UpdateChannel, Boolean>, Deferred<ActionsUpdate?>>()
private val retryAfterElapsed = AtomicLong(0L)

private class CatalogRateLimited(val retryInSeconds: Long) :
    IOException("GitHub update API rate limit")

private class CatalogHttpError(val status: Int) :
    IOException("GitHub update API returned HTTP $status")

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
)

internal fun verifiedRepository(id: Long, name: String): String {
    require(id == REPOSITORY_ID && repositoryPattern.matches(name))
    return name
}

private fun JSONObject.verifiedName() = verifiedRepository(getLong("id"), getString("full_name"))

internal fun currentRepository() = readGitHubJson(REPOSITORY_API).verifiedName()

internal fun isStableReleaseTag(tag: String): Boolean = stableTagPattern.matches(tag)

internal fun stableReleaseAssetVersion(tag: String, asset: String, foss: Boolean): Int? {
    if (!isStableReleaseTag(tag) || !stableAssetPattern.matches(asset)) return null
    val version = updateArtifactVersion(asset.substringBeforeLast('.'), foss) ?: return null
    val legacyCode =
        if ('-' in tag) {
            tag.substringAfterLast('-').toIntOrNull() ?: return null
        } else null
    if (legacyCode != null && legacyCode != version) return null
    if (asset.endsWith(".zip") && legacyCode == null) return null
    return version
}

internal fun releaseAssetVersion(tag: String, asset: String, foss: Boolean): Int? =
    if (tag == DEVELOPMENT_RELEASE_TAG) {
        if (stableAssetPattern.matches(asset) && asset.endsWith(".apk")) {
            updateArtifactVersion(asset.removeSuffix(".apk"), foss)
        } else null
    } else stableReleaseAssetVersion(tag, asset, foss)

internal fun releaseDownloadUrl(
    tag: String,
    asset: String,
    repository: String = FORK_REPOSITORY,
): String? =
    if (
        repositoryPattern.matches(repository) &&
            releaseAssetVersion(tag, asset, foss = asset.startsWith("VIVIN-Foss-")) != null
    ) {
        "https://github.com/$repository/releases/download/$tag/$asset"
    } else null

internal fun isForkDownloadUrl(url: String, repository: String = FORK_REPOSITORY): Boolean {
    if (!repositoryPattern.matches(repository)) return false
    val releasePrefix = "https://github.com/$repository/releases/download/"
    if (!url.startsWith(releasePrefix)) return false
    val path = url.removePrefix(releasePrefix).split("/")
    return path.size == 2 && url == releaseDownloadUrl(path[0], path[1], repository)
}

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
        val wait =
            retryDelaySeconds(
                code,
                connection.getHeaderField("Retry-After"),
                connection.getHeaderField("X-RateLimit-Remaining"),
                connection.getHeaderField("X-RateLimit-Reset"),
                System.currentTimeMillis() / 1000L,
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
    val endpoint = if (channel == UpdateChannel.MAIN) "latest" else "tags/$DEVELOPMENT_RELEASE_TAG"
    val release =
        try {
            readGitHubJson("$REPOSITORY_API/releases/$endpoint")
        } catch (error: CatalogHttpError) {
            if (error.status == 404) return null
            throw error
        }
    return parseUpdateRelease(release, channel, foss)
}

internal fun parseUpdateRelease(
    release: JSONObject,
    channel: UpdateChannel,
    foss: Boolean,
    resolveRepository: () -> String = ::currentRepository,
): ActionsUpdate? {
    if (release.optBoolean("draft")) return null
    val tag = release.getString("tag_name")
    val development = channel == UpdateChannel.DEVELOPMENT
    if (release.optBoolean("prerelease") != development) return null
    if (if (development) tag != DEVELOPMENT_RELEASE_TAG else !isStableReleaseTag(tag)) return null

    // CI updates the release title only after both new APKs are uploaded.
    val publishedVersion =
        if (development) {
            developmentTitlePattern
                .matchEntire(release.optString("name"))
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
                ?.takeIf { it > 0 } ?: return null
        } else null
    val notes = if (release.isNull("body")) "" else release.optString("body")
    val assets = release.getJSONArray("assets")
    val repository by lazy { resolveRepository() }
    for (index in 0 until assets.length()) {
        val asset = assets.getJSONObject(index)
        val name = asset.getString("name")
        val version = releaseAssetVersion(tag, name, foss) ?: continue
        if (publishedVersion != null && version != publishedVersion) continue
        val downloadUrl = asset.optString("browser_download_url")
        if (
            downloadUrl != releaseDownloadUrl(tag, name) &&
                downloadUrl != releaseDownloadUrl(tag, name, repository)
        )
            continue
        val digest = asset.optString("digest").removePrefix("sha256:")
        if (
            asset.optString("state") != "uploaded" ||
                asset.optLong("size") <= 0 ||
                !digest.matches(Regex("[0-9a-f]{64}"))
        )
            continue
        return ActionsUpdate(
            downloadUrl = downloadUrl,
            versionCode = version,
            size = asset.getLong("size"),
            digest = digest,
            title =
                if (development) notes.lineSequence().firstOrNull().orEmpty()
                else release.optString("name", tag),
            date =
                if (development) asset.getString("updated_at")
                else release.getString("published_at"),
            channel = channel,
            releaseTag = tag.takeUnless { development },
            releaseNotes =
                (if (development) notes.substringAfter('\n', "").trim() else notes).takeIf {
                    it.isNotBlank()
                },
        )
    }
    return null
}

private suspend fun cachedLatestBuild(
    channel: UpdateChannel,
    foss: Boolean,
    refresh: Boolean,
): ActionsUpdate? {
    val key = channel to foss
    val work =
        synchronized(catalogLock) {
            inFlight[key]?.let {
                return@synchronized it
            }
            val cached = cachedBuilds[key]
            if (
                !refresh &&
                    cached != null &&
                    SystemClock.elapsedRealtime() - cached.checkedAt < CATALOG_CACHE_MS
            ) {
                return cached.build
            }
            inFlight.getOrPut(key) {
                catalogScope.async(start = CoroutineStart.LAZY) {
                    try {
                        latestBuild(channel, foss).also { build ->
                            synchronized(catalogLock) {
                                cachedBuilds[key] =
                                    CachedBuild(build, SystemClock.elapsedRealtime())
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
        val build =
            cachedLatestBuild(channel, foss = !BuildConfig.CAST_AVAILABLE, refresh = refresh)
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
        if (getUpdateChannel(context) == channel) onRateLimited(e.retryInSeconds)
        else onChannelChanged()
    } catch (e: Exception) {
        Log.e("UpdateCheck", "Could not check for updates on ${channel.branch}", e)
        if (getUpdateChannel(context) == channel) onError() else onChannelChanged()
    }
}
