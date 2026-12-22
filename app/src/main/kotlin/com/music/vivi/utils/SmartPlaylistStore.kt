package com.music.vivi.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.music.vivi.constants.SmartPlaylistsKey
import com.music.vivi.models.SmartPlaylistDefinition
import com.music.vivi.models.smartTimestamp
import java.time.LocalDateTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SmartPlaylistStore {
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(value: String?): List<SmartPlaylistDefinition> = runCatching {
        if (value.isNullOrBlank()) emptyList()
        else
            json
                .decodeFromString<List<SmartPlaylistDefinition>>(value)
                .filter { it.valid() }
                .distinctBy { it.id }
    }
        .getOrDefault(emptyList())

    suspend fun save(context: Context, playlist: SmartPlaylistDefinition) {
        require(playlist.valid())
        context.dataStore.edit { settings ->
            val old = decode(settings[SmartPlaylistsKey])
            val existing = old.firstOrNull { it.id == playlist.id }
            val now = LocalDateTime.now().smartTimestamp()
            val saved =
                playlist.copy(
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    remotePlaylistId = existing?.remotePlaylistId ?: playlist.remotePlaylistId,
                    remoteManagedEntries =
                        existing?.remoteManagedEntries ?: playlist.remoteManagedEntries,
                )
            val current =
                if (existing != null) old.map { if (it.id == playlist.id) saved else it }
                else old + saved
            settings[SmartPlaylistsKey] = json.encodeToString(current)
        }
    }

    suspend fun updateRemote(
        context: Context,
        id: String,
        remoteId: String,
        entries: Map<String, String>,
    ) {
        context.dataStore.edit { settings ->
            val old = decode(settings[SmartPlaylistsKey])
            require(old.any { it.id == id })
            settings[SmartPlaylistsKey] =
                json.encodeToString(
                    old.map {
                        if (it.id == id)
                            it.copy(
                                remotePlaylistId = remoteId,
                                remoteManagedEntries = entries.toMap(),
                            )
                        else it
                    },
                )
        }
    }

    suspend fun remove(context: Context, id: String) {
        context.dataStore.edit { settings ->
            settings[SmartPlaylistsKey] =
                json.encodeToString(decode(settings[SmartPlaylistsKey]).filterNot { it.id == id })
        }
    }
}
