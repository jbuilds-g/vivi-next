package com.music.vivi.models

import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.ZoneOffset

enum class SmartListeningRule { ANY, RECENT, NOT_RECENT }
enum class SmartPlaylistOrder { RECENTLY_ADDED, RECENTLY_PLAYED, MOST_PLAYED, TITLE }

@Serializable
data class SmartPlaylistDefinition(
    val id: String,
    val name: String,
    val likedOnly: Boolean = false,
    val downloadedOnly: Boolean = false,
    val addedWithinDays: Int = 0,
    val listeningRule: SmartListeningRule = SmartListeningRule.ANY,
    val listeningDays: Int = 30,
    val minPlays: Int = 0,
    val artist: String = "",
    val order: SmartPlaylistOrder = SmartPlaylistOrder.RECENTLY_ADDED,
    val limit: Int = 100,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
) {
    fun valid() = id.isNotBlank() && name.isNotBlank() && name.length <= 120 &&
        addedWithinDays in 0..3650 && listeningDays in 1..3650 && minPlays in 0..100000 &&
        artist.length <= 120 && limit in 1..1000

    internal fun matches(track: SmartPlaylistTrack, now: Long): Boolean {
        if (!track.known || likedOnly && !track.liked || downloadedOnly && !track.downloaded) return false
        fun recent(timestamp: Long?, days: Int) = timestamp != null && timestamp >= now - days * 86400000L
        if (addedWithinDays > 0 && !recent(track.added, addedWithinDays)) return false
        if (listeningRule == SmartListeningRule.RECENT && !recent(track.lastPlayed, listeningDays)) return false
        if (listeningRule == SmartListeningRule.NOT_RECENT && recent(track.lastPlayed, listeningDays)) return false
        if (track.plays < minPlays) return false
        return artist.isBlank() || track.artists.any { it.contains(artist.trim(), ignoreCase = true) }
    }
}

data class SmartPlaylistStat(val songId: String, val lastPlayed: Long?, val playCount: Int)

internal data class SmartPlaylistTrack(
    val title: String,
    val artists: List<String>,
    val liked: Boolean,
    val downloaded: Boolean,
    val added: Long?,
    val lastPlayed: Long?,
    val plays: Int,
    val known: Boolean,
)

internal fun LocalDateTime?.smartTimestamp(): Long? = this?.toInstant(ZoneOffset.UTC)?.toEpochMilli()

internal fun SmartPlaylistDefinition.sortComparator() = when (order) {
    SmartPlaylistOrder.RECENTLY_ADDED -> compareByDescending<SmartPlaylistTrack> { it.added ?: Long.MIN_VALUE }
    SmartPlaylistOrder.RECENTLY_PLAYED -> compareByDescending<SmartPlaylistTrack> { it.lastPlayed ?: Long.MIN_VALUE }
    SmartPlaylistOrder.MOST_PLAYED -> compareByDescending<SmartPlaylistTrack> { it.plays }
    SmartPlaylistOrder.TITLE -> compareBy<SmartPlaylistTrack> { it.title.lowercase() }
}
