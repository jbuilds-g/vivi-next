package com.music.vivi.utils

import android.content.Context
import android.util.AtomicFile
import com.music.innertube.models.AiChannelFilter
import com.music.innertube.models.AiChannelFilter.Channels
import androidx.datastore.preferences.core.edit
import com.music.vivi.constants.AiFilteredCountKey
import com.music.vivi.constants.AiListKey
import com.music.vivi.constants.AiWarningsKey
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object AiLists {
    private const val BASE = "https://raw.githubusercontent.com/Override92/AiSList/main/AiSList/"
    private const val INTERVAL = 4 * 60 * 60 * 1000L
    private const val MAX_BYTES = 8 * 1024 * 1024

    data class Status(
        val count: Int = 0,
        val blockCount: Int = 0,
        val warnCount: Int = 0,
        val updated: Long = 0,
        val loading: Boolean = false,
        val failed: Boolean = false,
    )

    val status = MutableStateFlow(Status())

    /** Running total of distinct channels filtered by AiSList on this device. */
    val filteredCount = MutableStateFlow(0L)
    private val requests = Channel<Unit>(Channel.CONFLATED)

    fun refresh() {
        if (!status.value.loading) requests.trySend(Unit)
    }

    suspend fun observe(context: Context) = coroutineScope {
        // Persist the distinct-filtered total across sessions: the in-memory counter restarts
        // each process, so add this session's new channels onto the stored total.
        launch {
            val stored = context.dataStore.data.first()[AiFilteredCountKey] ?: 0L
            val sessionStart = AiChannelFilter.filteredCount.value
            filteredCount.value = stored
            AiChannelFilter.filteredCount.collectLatest { session ->
                val total = stored + (session - sessionStart).coerceAtLeast(0L)
                filteredCount.value = total
                if (total != stored) {
                    delay(2_000)
                    context.dataStore.edit { it[AiFilteredCountKey] = total }
                }
            }
        }
        context.dataStore.data
            .map { (it[AiListKey] == true) to (it[AiWarningsKey] == true) }
            .distinctUntilChanged()
            .collectLatest { (enabled, includeWarnings) ->
                if (!enabled) {
                    AiChannelFilter.active.value = null
                    status.value = Status()
                    return@collectLatest
                }
                val names =
                    if (includeWarnings) listOf("blocklist", "warnlist") else listOf("blocklist")
                val files = names.associateWith {
                    AtomicFile(File(context.cacheDir, "aislist_$it.txt"))
                }
                val lists = mutableMapOf<String, Channels>()
                fun publish(loading: Boolean, failed: Boolean = false) {
                    val main = lists["blocklist"]
                    AiChannelFilter.active.value = main?.let {
                        AiChannelFilter(it, lists["warnlist"])
                    }
                    status.value =
                        Status(
                            count = if (main == null) 0 else lists.values.sumOf { it.size },
                            blockCount = main?.size ?: 0,
                            warnCount = lists["warnlist"]?.size ?: 0,
                            updated =
                                lists.keys.minOfOrNull {
                                    files.getValue(it).baseFile.lastModified()
                                } ?: 0L,
                            loading = loading,
                            failed = failed,
                        )
                }

                status.value = Status(loading = true)
                for ((name, file) in files) {
                    runCatching { parse(file.readFully()) }.getOrNull()?.let { lists[name] = it }
                }
                currentCoroutineContext().ensureActive()
                publish(loading = false)
                var force = false
                while (true) {
                    val age = System.currentTimeMillis() - status.value.updated
                    if (force || lists.size < names.size || age !in 0 until INTERVAL) {
                        status.value = status.value.copy(loading = true)
                        var failed = false
                        for ((name, file) in files) {
                            currentCoroutineContext().ensureActive()
                            try {
                                lists[name] = download(name, file)
                            } catch (_: Exception) {
                                failed = true // Keep the last good copy, including when offline.
                            }
                        }
                        currentCoroutineContext().ensureActive()
                        publish(loading = false, failed = failed)
                    }
                    val wait =
                        if (status.value.failed) INTERVAL
                        else
                            (INTERVAL - (System.currentTimeMillis() - status.value.updated))
                                .coerceIn(1000L, INTERVAL)
                    force = withTimeoutOrNull(wait) { requests.receive() } != null
                }
            }
    }

    private fun parse(bytes: ByteArray): Channels {
        require(bytes.size in 1..MAX_BYTES)
        return Channels(bytes.toString(Charsets.UTF_8).lineSequence())
    }

    private fun download(name: String, file: AtomicFile): Channels {
        val connection = URL("${BASE}aislist_$name.txt").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            require(connection.responseCode == 200)
            val data = java.io.ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count == -1) break
                    require(data.size() + count <= MAX_BYTES)
                    data.write(buffer, 0, count)
                }
            }
            val bytes = data.toByteArray()
            val channels = parse(bytes)
            val output = file.startWrite()
            try {
                output.write(bytes)
                file.finishWrite(output)
            } catch (e: Exception) {
                file.failWrite(output)
                throw e
            }
            return channels
        } finally {
            connection.disconnect()
        }
    }
}
