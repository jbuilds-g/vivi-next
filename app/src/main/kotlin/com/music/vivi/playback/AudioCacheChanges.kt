package com.music.vivi.playback

import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

@Singleton
class AudioCacheChanges @Inject constructor() {
    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val updates = changes.asSharedFlow()

    fun observe(evictor: CacheEvictor): CacheEvictor =
        object : CacheEvictor by evictor {
            override fun onSpanAdded(cache: Cache, span: CacheSpan) {
                evictor.onSpanAdded(cache, span)
                changes.tryEmit(Unit)
            }

            override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
                evictor.onSpanRemoved(cache, span)
                changes.tryEmit(Unit)
            }
        }
}
