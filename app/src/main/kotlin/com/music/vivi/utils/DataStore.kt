/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.vivi.constants.TransitionMode
import com.music.vivi.constants.TransitionModeKey
import com.music.vivi.constants.parseTransitionMode
import com.music.vivi.extensions.toEnum
import kotlin.properties.ReadOnlyProperty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Volatile @PublishedApi internal var cachedPreferences: Preferences? = null

private fun DataStore<Preferences>.readSnapshot(): Preferences? =
    cachedPreferences
        ?: runBlocking(Dispatchers.IO) {
            try {
                kotlinx.coroutines.withTimeoutOrNull(1500) { data.first() }
            } catch (_: Exception) {
                null
            }
        }

operator fun <T> DataStore<Preferences>.get(key: Preferences.Key<T>): T? = readSnapshot()?.get(key)

fun <T> DataStore<Preferences>.get(key: Preferences.Key<T>, defaultValue: T): T =
    get(key) ?: defaultValue

suspend fun <T> DataStore<Preferences>.getAsync(key: Preferences.Key<T>): T? = data.first()[key]

suspend fun <T> DataStore<Preferences>.getAsync(key: Preferences.Key<T>, defaultValue: T): T =
    getAsync(key) ?: defaultValue

fun <T> preference(
    context: Context,
    key: Preferences.Key<T>,
    defaultValue: T,
) = ReadOnlyProperty<Any?, T> { _, _ -> context.dataStore[key] ?: defaultValue }

inline fun <reified T : Enum<T>> enumPreference(
    context: Context,
    key: Preferences.Key<String>,
    defaultValue: T,
) = ReadOnlyProperty<Any?, T> { _, _ -> context.dataStore[key].toEnum(defaultValue) }

@Composable
fun <T> rememberPreference(
    key: Preferences.Key<T>,
    defaultValue: T,
): MutableState<T> {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val initialValue = remember {
        cachedPreferences?.get(key) ?: defaultValue
    }

    val state = remember {
        context.dataStore.data.map { it[key] ?: defaultValue }.distinctUntilChanged()
    }
        .collectAsStateWithLifecycle(initialValue)

    return remember {
        object : MutableState<T> {
            override var value: T
                get() = state.value
                set(value) {
                    coroutineScope.launch {
                        context.dataStore.edit {
                            it[key] = value
                        }
                    }
                }

            override fun component1() = value

            override fun component2(): (T) -> Unit = { value = it }
        }
    }
}

@Composable
inline fun <reified T : Enum<T>> rememberEnumPreference(
    key: Preferences.Key<String>,
    defaultValue: T,
): MutableState<T> {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val initialValue = remember {
        cachedPreferences?.get(key)?.toEnum(defaultValue) ?: defaultValue
    }

    val state = remember {
        context.dataStore.data
            .map { it[key].toEnum(defaultValue = defaultValue) }
            .distinctUntilChanged()
    }
        .collectAsStateWithLifecycle(initialValue)

    return remember {
        object : MutableState<T> {
            override var value: T
                get() = state.value
                set(value) {
                    coroutineScope.launch {
                        context.dataStore.edit {
                            it[key] = value.name
                        }
                    }
                }

            override fun component1() = value

            override fun component2(): (T) -> Unit = { value = it }
        }
    }
}

/**
 * [rememberEnumPreference] for the transition mode, using [parseTransitionMode] so a stored
 * value from the removed Automix mode shows as Adaptive in settings, matching playback.
 */
@Composable
fun rememberTransitionModePreference(legacySmart: Boolean): MutableState<TransitionMode> {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val initialValue = remember(legacySmart) {
        parseTransitionMode(cachedPreferences?.get(TransitionModeKey), legacySmart)
    }

    val state = remember(legacySmart) {
        context.dataStore.data
            .map { parseTransitionMode(it[TransitionModeKey], legacySmart) }
            .distinctUntilChanged()
    }
        .collectAsStateWithLifecycle(initialValue)

    return remember {
        object : MutableState<TransitionMode> {
            override var value: TransitionMode
                get() = state.value
                set(value) {
                    coroutineScope.launch {
                        context.dataStore.edit {
                            it[TransitionModeKey] = value.name
                        }
                    }
                }

            override fun component1() = value

            override fun component2(): (TransitionMode) -> Unit = { value = it }
        }
    }
}
