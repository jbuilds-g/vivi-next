package com.music.vivi.playback.queues

import com.music.vivi.extensions.metadata
import java.util.PriorityQueue
import kotlin.random.Random

internal data class ShuffleTrack(val index: Int, val id: String, val artist: String?)

internal fun smartShuffle(
    tracks: List<ShuffleTrack>,
    previousArtist: String?,
    recentIds: Set<String>,
    random: Random = Random.Default,
): List<ShuffleTrack> {
    data class Bucket(val artist: String?, val tracks: ArrayDeque<ShuffleTrack>, val tie: Int)
    fun buckets(items: List<ShuffleTrack>): PriorityQueue<Bucket> {
        val order = compareByDescending<Bucket> { it.tracks.size }.thenBy { it.tie }
        return PriorityQueue(order).apply {
            items
                .groupBy { it.artist ?: "unknown:${it.index}" }
                .values
                .shuffled(random)
                .forEachIndexed { tie, group ->
                    add(Bucket(group.first().artist, ArrayDeque(group.shuffled(random)), tie))
                }
        }
    }
    val fresh = buckets(tracks.filterNot { it.id in recentIds })
    val recent = buckets(tracks.filter { it.id in recentIds })
    var lastArtist = previousArtist
    return buildList {
        fun take(queue: PriorityQueue<Bucket>, different: Boolean): Bucket? {
            val first = queue.poll() ?: return null
            if (!different || first.artist == null || first.artist != lastArtist) return first
            val second = queue.poll()
            queue.add(first)
            return second
        }
        while (fresh.isNotEmpty() || recent.isNotEmpty()) {
            val (bucket, queue) =
                take(fresh, true)?.let { it to fresh }
                    ?: take(recent, true)?.let { it to recent }
                    ?: take(fresh, false)?.let { it to fresh }
                    ?: (take(recent, false)!! to recent)
            add(bucket.tracks.removeFirst())
            lastArtist = bucket.artist
            if (bucket.tracks.isNotEmpty()) queue.add(bucket)
        }
    }
}

// Shared with the explicit shuffle-play actions, not recommendation randomization.
internal object SmartShuffleHistory {
    @Volatile var recentIds: Set<String> = emptySet()
}

internal fun <T> List<T>.shuffledForPlayback(): List<T> {
    if (
        com.music.vivi.utils.cachedPreferences?.get(com.music.vivi.constants.SmartShuffleKey) !=
            true
    ) {
        return shuffled()
    }
    val candidates = mapIndexed { index, entry ->
        when (entry) {
            is com.music.vivi.db.entities.Song ->
                ShuffleTrack(index, entry.id, entry.artists.firstOrNull()?.id)
            is com.music.vivi.db.entities.PlaylistSong ->
                ShuffleTrack(index, entry.song.id, entry.song.artists.firstOrNull()?.id)
            is com.music.innertube.models.SongItem ->
                ShuffleTrack(
                    index,
                    entry.id,
                    entry.artists.firstOrNull()?.let { it.id ?: it.name.lowercase() },
                )
            is androidx.media3.common.MediaItem ->
                ShuffleTrack(
                    index,
                    entry.metadata?.id ?: entry.mediaId,
                    entry.metadata?.artists?.firstOrNull()?.let { it.id ?: it.name.lowercase() },
                )
            else -> ShuffleTrack(index, index.toString(), null)
        }
    }
    return smartShuffle(candidates, null, SmartShuffleHistory.recentIds).map { this[it.index] }
}
