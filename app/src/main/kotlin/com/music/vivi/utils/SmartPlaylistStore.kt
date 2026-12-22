package com.music.vivi.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.music.vivi.constants.SmartPlaylistsKey
import com.music.vivi.models.SmartPlaylistDefinition
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object SmartPlaylistStore {
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(value: String?): List<SmartPlaylistDefinition> = runCatching {
        if (value.isNullOrBlank()) emptyList() else
            json.decodeFromString<List<SmartPlaylistDefinition>>(value).filter { it.valid() }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    suspend fun save(context: Context, playlist: SmartPlaylistDefinition) {
        require(playlist.valid())
        context.dataStore.edit { settings ->
            val old = decode(settings[SmartPlaylistsKey])
            val current = if (old.any { it.id == playlist.id }) old.map { if (it.id == playlist.id) playlist else it }
                          else old + playlist
            settings[SmartPlaylistsKey] = json.encodeToString(current)
        }
    }

    suspend fun remove(context: Context, id: String) {
        context.dataStore.edit { settings ->
            settings[SmartPlaylistsKey] = json.encodeToString(decode(settings[SmartPlaylistsKey]).filterNot { it.id == id })
        }
    }
}
