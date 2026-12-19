/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.viewmodels

import androidx.lifecycle.ViewModel
import com.music.vivi.playback.CachedSongs
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class CachePlaylistViewModel @Inject constructor(cachedSongs: CachedSongs) : ViewModel() {
    val cachedSongs = cachedSongs.songs
}
