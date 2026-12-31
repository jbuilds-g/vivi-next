/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.utils

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import com.music.innertube.YouTube
import com.music.vivi.BuildConfig
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

enum class SeasonalPreset {
    FIREWORKS,
    CONFETTI,
    SNOW,
    SPARKLES,
}

@Serializable
data class SeasonalConfig(
    val schemaVersion: Int = 1,
    val events: List<SeasonalEvent> = emptyList(),
)

@Serializable
data class SeasonalEvent(
    val id: String,
    val preset: String,
    val start: String,
    val end: String,
    val colors: List<String> = emptyList(),
    val intensity: Float = 0.7f,
    val enabled: Boolean = true,
)

data class ActiveSeasonalEffect(
    val id: String,
    val preset: SeasonalPreset,
    val colorInts: List<Int>,
    val intensity: Float,
)

/**
 * Resolves the active seasonal visual effect using the `vivi-next-configs` Cloudflare Worker
 * (cached on disk with a short TTL) and falls back to a tiny offline calendar for fixed holidays
 * such as New Year's (Dec 31 – Jan 1) in the user's local timezone.
 */
object SeasonalEffects {
    private const val TAG = "SeasonalEffects"
    private const val CACHE_FILE = "seasonal_config.json"
    private val cacheTtlMs = if (BuildConfig.DEBUG) 5L * 60_000L else 6L * 60L * 60_000L

    private val remoteUrl =
        if (BuildConfig.DEBUG) {
            "https://vivi-next-configs-development.jbuilds.workers.dev/seasonal_config.json"
        } else {
            "https://vivi-next-configs.jbuilds.workers.dev/seasonal_config.json"
        }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val httpClient by lazy {
        OkHttpClient.Builder().apply { YouTube.proxy?.let { proxy(it) } }.build()
    }

    private val fallbackEvents =
        listOf(
            SeasonalEvent(
                id = "new_year",
                preset = "FIREWORKS",
                start = "12-31",
                end = "01-01",
                colors = listOf("#FFD700", "#FFFFFF", "#FF6B6B", "#70E1FF"),
                intensity = 0.75f,
                enabled = true,
            ),
        )

    private val defaultColors = listOf(0xFFFFD700.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF6B6B.toInt())

    suspend fun resolveActiveEffect(context: Context): ActiveSeasonalEffect? =
        withContext(Dispatchers.IO) {
            if (!shouldAnimate(context)) return@withContext null
            val events = loadOrRefreshEvents(context.applicationContext) ?: fallbackEvents
            val cal = Calendar.getInstance()
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            resolveForDate(events, month, day)
        }

    internal fun resolveForDate(
        events: List<SeasonalEvent>,
        month: Int,
        day: Int,
    ): ActiveSeasonalEffect? {
        val today = month * 100 + day
        for (event in events) {
            if (!event.enabled) continue
            val start = parseMonthDay(event.start) ?: continue
            val end = parseMonthDay(event.end) ?: continue
            val matches =
                if (start <= end) {
                    today in start..end
                } else {
                    // Year-wrap range, e.g. 12-31..01-01
                    today >= start || today <= end
                }
            if (!matches) continue
            val preset =
                runCatching { SeasonalPreset.valueOf(event.preset.uppercase()) }.getOrNull()
                    ?: continue
            val colors = event.colors.mapNotNull { parseHexColor(it) }.ifEmpty { defaultColors }
            return ActiveSeasonalEffect(
                id = event.id,
                preset = preset,
                colorInts = colors,
                intensity = event.intensity.coerceIn(0f, 1f),
            )
        }
        return null
    }

    internal fun parseMonthDay(value: String): Int? {
        val parts = value.split("-")
        if (parts.size != 2) return null
        val m = parts[0].toIntOrNull() ?: return null
        val d = parts[1].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return m * 100 + d
    }

    internal fun parseHexColor(value: String): Int? {
        val clean = value.removePrefix("#")
        if (clean.length != 6) return null
        val rgb = clean.toLongOrNull(16) ?: return null
        return (0xFF000000L or rgb).toInt()
    }

    private fun shouldAnimate(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isPowerSaveMode == true) return false
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }
            .getOrDefault(1f)
        return scale > 0f
    }

    private fun loadOrRefreshEvents(appContext: Context): List<SeasonalEvent>? {
        val cacheFile = File(appContext.filesDir, CACHE_FILE)
        val now = System.currentTimeMillis()
        val cachedEvents =
            if (cacheFile.exists()) {
                runCatching { json.decodeFromString<SeasonalConfig>(cacheFile.readText()).events }
                    .onFailure { cacheFile.delete() }
                    .getOrNull()
            } else {
                null
            }
        val cacheFresh = cacheFile.exists() && (now - cacheFile.lastModified()) < cacheTtlMs
        if (cacheFresh && cachedEvents != null) return cachedEvents

        val fetched = runCatching {
            val request = Request.Builder().url(remoteUrl).build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                val parsed = json.decodeFromString<SeasonalConfig>(body)
                cacheFile.writeText(body)
                parsed.events
            }
        }
            .onFailure { Timber.tag(TAG).d(it, "Seasonal config fetch failed; using fallback") }
            .getOrNull()

        return fetched ?: cachedEvents
    }
}
