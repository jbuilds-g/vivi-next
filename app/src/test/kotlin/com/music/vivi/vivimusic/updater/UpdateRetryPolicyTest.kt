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

    @Test
    fun missingAssetsRequireAFreshUpdateCheck() {
        assertNull(downloadRetryDelayMs(DownloadHttpError(404, null), 0))
        assertNull(downloadRetryDelayMs(DownloadHttpError(410, null), 0))
    }

    @Test
    fun retriesTemporaryFailuresWithinLimits() {
        assertEquals(1000L, downloadRetryDelayMs(java.net.SocketTimeoutException(), 0))
        assertEquals(3000L, downloadRetryDelayMs(java.io.EOFException(), 1))
        assertEquals(3000L, downloadRetryDelayMs(DownloadHttpError(503, null), 1))
        assertNull(downloadRetryDelayMs(DownloadHttpError(503, null), 2))
        assertEquals(5000L, downloadRetryDelayMs(DownloadHttpError(429, "5"), 0))
        assertNull(downloadRetryDelayMs(DownloadHttpError(429, "3600"), 0))
        assertNull(downloadRetryDelayMs(java.io.IOException("disk full"), 0))
    }
}
