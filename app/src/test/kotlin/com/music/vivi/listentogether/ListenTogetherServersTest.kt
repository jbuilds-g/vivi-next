package com.music.vivi.listentogether

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ListenTogetherServersTest {
    @Test
    fun customServerIsUsedWithoutPresetMatch() {
        val url = "wss://vivin-sync-development.jbuilds.workers.dev"
        assertNull(ListenTogetherServers.findByUrl(url))
        val request = requireNotNull(ListenTogetherServers.webSocketRequest(" $url "))
        assertEquals("vivin-sync-development.jbuilds.workers.dev", request.url.host)
        assertEquals("https", request.url.scheme)
    }

    @Test
    fun presetsAndLocalWebSocketAreValid() {
        ListenTogetherServers.servers.forEach {
            assertNotNull(ListenTogetherServers.webSocketRequest(it.url))
        }
        val request =
            requireNotNull(ListenTogetherServers.webSocketRequest("ws://localhost:8080/sync"))
        assertEquals("localhost", request.url.host)
        assertEquals(8080, request.url.port)
        assertEquals("/sync", request.url.encodedPath)
    }

    @Test
    fun invalidUrlsDoNotFallBackToAnotherServer() {
        listOf("", "example.com", "https://example.com", "wss://", "wss://bad host").forEach {
            assertNull(ListenTogetherServers.webSocketRequest(it))
        }
    }

    @Test
    fun invitationLinksUseMatchingEnvironment() {
        val production = "vivin-sync.jbuilds.workers.dev"
        val development = "vivin-sync-development.jbuilds.workers.dev"
        assertEquals("wss://$production", ListenTogetherServers.defaultServerUrl)
        for (host in listOf(production, development)) {
            assertEquals("wss://$host", ListenTogetherServers.serverForInviteHost(host))
            assertEquals(
                "https://$host/listen?code=ABCD2345",
                ListenTogetherServers.invitationUrl("wss://$host", "ABCD2345"),
            )
        }
        assertNull(ListenTogetherServers.serverForInviteHost("example.com"))
        assertNull(ListenTogetherServers.serverForInviteHost("$production.example.com"))
        assertEquals(
            "vivimusic://listen?code=ABCD2345",
            ListenTogetherServers.invitationUrl("wss://example.com", "ABCD2345"),
        )
    }
}
