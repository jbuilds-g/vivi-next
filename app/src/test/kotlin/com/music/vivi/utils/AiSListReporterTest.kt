package com.music.vivi.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSListReporterTest {

    @Test
    fun handleExtractedFromAuthorUrl() {
        assertEquals(
            "@SomeChannel",
            AiSListReporter.handleFromAuthorUrl("https://www.youtube.com/@SomeChannel"),
        )
        assertEquals(
            "@a.b-c_d",
            AiSListReporter.handleFromAuthorUrl("https://www.youtube.com/@a.b-c_d/videos"),
        )
        assertNull(
            AiSListReporter.handleFromAuthorUrl(
                "https://www.youtube.com/channel/UC1234567890123456789012",
            ),
        )
        assertNull(AiSListReporter.handleFromAuthorUrl("https://www.youtube.com/@ab"))
    }

    @Test
    fun handleValidationMirrorsApiRules() {
        assertTrue(AiSListReporter.isValidHandle("@abc"))
        assertTrue(AiSListReporter.isValidHandle("@a.b-c_d9"))
        assertFalse(AiSListReporter.isValidHandle("abc"))
        assertFalse(AiSListReporter.isValidHandle("@ab"))
        assertFalse(AiSListReporter.isValidHandle("@has space"))
        assertFalse(AiSListReporter.isValidHandle("@" + "a".repeat(31)))
    }

    @Test
    fun submitUrlIsBareHostRoot() {
        // Verified against Morphe's AiSListSubmitRequest.java and Flow's AiChannelReporter.kt:
        // both POST to the host root; there is no /submit or /report path.
        assertEquals("https://api.aisloplist.com", AiSListReporter.SUBMIT_URL)
    }

    @Test
    fun submitBodyUsesVerifiedContractFields() {
        assertEquals(
            "{\"channel_handle\":\"@SomeChannel\"," +
                "\"video_url\":\"https://www.youtube.com/watch?v=abc123\"," +
                "\"username\":\"listener\"}",
            AiSListReporter.submitBody("@SomeChannel", "abc123", "listener"),
        )
        // Username is escaped, never able to break out of the JSON string.
        assertTrue(
            AiSListReporter.submitBody("@abc", "id", "a\"b\\c").contains("a\\\"b\\\\c"),
        )
    }

    @Test
    fun statusCodesMapToResults() {
        assertEquals(AiSListReporter.Result.SENT, AiSListReporter.resultForStatus(200))
        assertEquals(AiSListReporter.Result.ALREADY_LISTED, AiSListReporter.resultForStatus(409))
        assertEquals(AiSListReporter.Result.RATE_LIMITED, AiSListReporter.resultForStatus(429))
        assertEquals(AiSListReporter.Result.REJECTED, AiSListReporter.resultForStatus(400))
        assertEquals(AiSListReporter.Result.FAILED, AiSListReporter.resultForStatus(500))
    }
}
