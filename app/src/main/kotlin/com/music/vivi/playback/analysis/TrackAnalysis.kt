/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.playback.analysis

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

/** Cached offline acoustic edge metadata used by Adaptive Crossfade. */
@Serializable
data class TrackAnalysis(
    val songId: String,
    val version: Int = CURRENT_VERSION,
    val durationMs: Long,
    val firstSoundMs: Long,
    val lastSoundMs: Long,
    val outroStartMs: Long? = null,
    val fadeOutMs: Long = 0L,
    val quietIntroMs: Long = 0L,
    val bpm: Float? = null,
    val bpmConfidence: Float = 0f,
    val firstBeatOffsetMs: Long? = null,
    val analyzedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

/** Lightweight summary of on-disk analysis cache usage. */
data class TrackAnalysisCacheStats(
    val count: Int,
    val bytes: Long,
)

/**
 * File-backed cache for [TrackAnalysis] stored under `cacheDir/track_analysis/`. Avoids Room schema
 * migrations and allows instant cache clearing from Settings.
 */
object TrackAnalysisStore {
    private const val TAG = "TrackAnalysisStore"
    private const val DIR_NAME = "track_analysis"
    private const val FAILURE_TTL_MS = 10L * 60L * 1000L

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val memory = ConcurrentHashMap<String, TrackAnalysis>()
    private val failedAt = ConcurrentHashMap<String, Long>()

    @Volatile private var cacheDir: File? = null

    fun init(context: Context) {
        if (cacheDir == null) {
            cacheDir = File(context.applicationContext.cacheDir, DIR_NAME).apply { mkdirs() }
        }
    }

    private fun fileFor(songId: String): File? {
        val dir = cacheDir ?: return null
        val safe = songId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(dir, "$safe.json")
    }

    /** Fast non-blocking memory lookup. Returns null if not yet loaded or unanalyzed. */
    fun peek(songId: String): TrackAnalysis? =
        memory[songId]?.takeIf { it.version == TrackAnalysis.CURRENT_VERSION }

    /** Reads from memory first, then disk cache (call on IO thread). */
    fun get(songId: String): TrackAnalysis? {
        peek(songId)?.let {
            return it
        }
        val file = fileFor(songId) ?: return null
        if (!file.exists()) return null
        return runCatching {
            val parsed = json.decodeFromString<TrackAnalysis>(file.readText())
            if (parsed.version == TrackAnalysis.CURRENT_VERSION) {
                memory[songId] = parsed
                parsed
            } else {
                file.delete()
                null
            }
        }
            .onFailure { Timber.tag(TAG).w(it, "Failed to read analysis for %s", songId) }
            .getOrNull()
    }

    fun put(analysis: TrackAnalysis) {
        memory[analysis.songId] = analysis
        failedAt.remove(analysis.songId)
        val file = fileFor(analysis.songId) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(analysis))
        }
            .onFailure {
                Timber.tag(TAG).w(it, "Failed to persist analysis for %s", analysis.songId)
            }
    }

    fun markFailed(songId: String) {
        failedAt[songId] = System.currentTimeMillis()
    }

    fun isRecentlyFailed(songId: String): Boolean {
        val ts = failedAt[songId] ?: return false
        if (System.currentTimeMillis() - ts >= FAILURE_TTL_MS) {
            failedAt.remove(songId)
            return false
        }
        return true
    }

    fun cacheStats(context: Context): TrackAnalysisCacheStats {
        init(context)
        val files = cacheDir?.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
        return TrackAnalysisCacheStats(
            count = files.size,
            bytes = files.sumOf { it.length() },
        )
    }

    fun clearAll(context: Context) {
        init(context)
        memory.clear()
        failedAt.clear()
        runCatching {
            cacheDir?.listFiles()?.forEach { it.delete() }
        }
            .onFailure { Timber.tag(TAG).w(it, "Failed to clear track analysis cache") }
    }
}
