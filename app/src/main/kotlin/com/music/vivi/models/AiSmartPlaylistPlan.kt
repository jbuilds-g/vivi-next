package com.music.vivi.models

import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class AiSmartPlaylistPlan(
    val name: String,
    val limit: Int,
    val likedOnly: Boolean = false,
    val downloadedOnly: Boolean = false,
    val addedWithinDays: Int = 0,
    val listeningRule: SmartListeningRule = SmartListeningRule.ANY,
    val listeningDays: Int = 30,
    val minPlays: Int = 0,
    val artist: String = "",
    val order: SmartPlaylistOrder = SmartPlaylistOrder.RECENTLY_ADDED,
    val randomize: Boolean = false,
    val distinctArtists: Boolean = false,
    val semanticQuery: String = "",
    val unsupported: Boolean = false,
) {
    fun definition(
        prompt: String,
        id: String = UUID.randomUUID().toString(),
    ): SmartPlaylistDefinition {
        require(!unsupported && semanticQuery.length <= 500)
        return SmartPlaylistDefinition(
                id = id,
                name = name.trim(),
                likedOnly = likedOnly,
                downloadedOnly = downloadedOnly,
                addedWithinDays = addedWithinDays,
                listeningRule = listeningRule,
                listeningDays = listeningDays,
                minPlays = minPlays,
                artist = artist.trim(),
                order = order,
                limit = limit,
                aiPrompt = prompt,
                randomSeed = if (randomize) kotlin.random.Random.nextLong() else null,
                distinctArtists = distinctArtists,
            )
            .also { require(it.valid()) }
    }
}

@Serializable internal data class AiPlaylistRanking(val tracks: List<Int>)

internal fun jsonPayload(response: String): String {
    val value = response.trim()
    return if (value.startsWith("```") && value.endsWith("```")) {
        value.substringAfter('\n').removeSuffix("```").trim()
    } else value
}

internal fun parseAiPlaylistPlan(response: String): AiSmartPlaylistPlan =
    Json.decodeFromString<AiSmartPlaylistPlan>(jsonPayload(response))

internal fun resolveAiPlaylistRanking(response: String, candidateIds: List<String>): List<String> =
    Json.decodeFromString<AiPlaylistRanking>(jsonPayload(response))
        .tracks
        .mapNotNull { candidateIds.getOrNull(it - 1) }
        .distinct()

// Enforce the common explicit liked-song request independently of the model.
internal fun AiSmartPlaylistPlan.enforceExplicitLikedCount(prompt: String): AiSmartPlaylistPlan {
    val match =
        Regex(
                """(?i)^(?:(?:pick|choose|select|give me|create)\s+)?(\d{1,4})\s+(?:unique\s+)?(?:songs|tracks)\s+from\s+my\s+liked\s+songs[.!]?$""",
            )
            .matchEntire(prompt.trim()) ?: return this
    val requested = match.groupValues[1].toInt()
    return copy(
        limit = requested,
        likedOnly = true,
        downloadedOnly = false,
        addedWithinDays = 0,
        listeningRule = SmartListeningRule.ANY,
        minPlays = 0,
        artist = "",
        randomize = true,
        distinctArtists = false,
        semanticQuery = "",
        unsupported = requested !in 1..1000,
    )
}
