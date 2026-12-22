/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.listentogether

import java.net.URLEncoder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request

@Serializable
data class ListenTogetherServer(
    val name: String,
    val url: String,
    val location: String,
    val operator: String,
)

object ListenTogetherServers {
    private const val PRODUCTION_HOST = "vivin-sync.jbuilds.workers.dev"
    private const val DEVELOPMENT_HOST = "vivin-sync-development.jbuilds.workers.dev"

    private const val ServersJson =
        """
        [
          {
            "name": "VIVIN Sync",
            "url": "wss://$PRODUCTION_HOST",
            "location": "Global",
            "operator": "JBuilds"
          }
        ]
    """

    private val json = Json { ignoreUnknownKeys = true }

    val servers: List<ListenTogetherServer> by lazy {
        json.decodeFromString(ServersJson)
    }

    val defaultServerUrl: String
        get() = servers.first().url

    fun findByUrl(url: String): ListenTogetherServer? = servers.firstOrNull { it.url == url }

    // Only our verified hosts can select a server through an invitation.
    fun serverForInviteHost(host: String?): String? =
        when (host?.lowercase()) {
            PRODUCTION_HOST -> "wss://$PRODUCTION_HOST"
            DEVELOPMENT_HOST -> "wss://$DEVELOPMENT_HOST"
            else -> null
        }

    fun invitationUrl(serverUrl: String, roomCode: String): String {
        val code = URLEncoder.encode(roomCode, "UTF-8")
        val url = webSocketRequest(serverUrl)?.url
        return if (
            url != null &&
                url.isHttps &&
                url.port == 443 &&
                url.encodedPath == "/" &&
                serverForInviteHost(url.host) != null
        ) {
            "https://${url.host}/listen?code=$code"
        } else {
            "vivimusic://listen?code=$code"
        }
    }

    fun webSocketRequest(url: String): Request? {
        val trimmed = url.trim()
        if (
            !trimmed.startsWith("ws://", ignoreCase = true) &&
                !trimmed.startsWith("wss://", ignoreCase = true)
        )
            return null
        return runCatching { Request.Builder().url(trimmed).build() }.getOrNull()
    }
}
