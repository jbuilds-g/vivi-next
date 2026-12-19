package com.music.vivi.vivimusic.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateRetryPolicyTest {
    @Test
    fun retryAfterTakesPrecedenceOverTheQuotaWindow() {
        assertEquals(15L, retryDelaySeconds(429, "15", "0", "9999", 10))
        assertEquals(
            30L,
            retryDelaySeconds(429, "Thu, 1 Jan 1970 00:01:00 GMT", null, null, 30),
        )
    }

    @Test
    fun permissionErrorsAreDifferentFromRateLimits() {
        assertNull(retryDelaySeconds(403, null, null, null, 10))
        assertNull(retryDelaySeconds(500, "60", "0", "60", 10))
        assertEquals(50L, retryDelaySeconds(403, null, "0", "60", 10))
        assertEquals(60L, retryDelaySeconds(429, null, null, null, 10))
    }
}
