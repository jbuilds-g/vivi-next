/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.theme

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

internal val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable fun rememberReducedMotion(): Boolean = LocalReducedMotion.current

@Composable
internal fun rememberSystemReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val setting = Settings.Global.ANIMATOR_DURATION_SCALE
    fun isReduced() = runCatching {
        Settings.Global.getFloat(resolver, setting, 1f) == 0f
    }
        .getOrDefault(false)
    var reduced by remember(resolver) { mutableStateOf(isReduced()) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    reduced = isReduced()
                }
            }
        val registered = runCatching {
            resolver.registerContentObserver(Settings.Global.getUriFor(setting), false, observer)
        }
            .isSuccess
        reduced = isReduced()
        onDispose { if (registered) resolver.unregisterContentObserver(observer) }
    }
    return reduced
}
