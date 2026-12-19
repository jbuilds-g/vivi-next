package com.music.vivi.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaavnRecoveryTest {
    @Test
    fun rejectedStreamGetsOneRefreshThenFallsBack() {
        val first = recoverSaavnStream(null, "song", "JioSaavn", "old-url", "old-url", 403)
        assertEquals(SaavnRecovery("song", "old-url", useYouTube = false), first)
        assertEquals(
            SaavnRecovery("song", "new-url", useYouTube = true),
            recoverSaavnStream(first, "song", "JioSaavn", "new-url", "new-url", 410),
        )
        assertEquals(
            SaavnRecovery("other", "new-url", useYouTube = false),
            recoverSaavnStream(first, "other", "JioSaavn", "new-url", "new-url", 404),
        )
    }

    @Test
    fun offlineErrorsAndUnrelatedRequestsDoNotInvalidateTheSaavnLink() {
        assertNull(recoverSaavnStream(null, "song", "JioSaavn", "url", "url", null))
        assertNull(recoverSaavnStream(null, "song", "JioSaavn", "url", "url", 503))
        assertNull(recoverSaavnStream(null, "song", "JioSaavn", "url", "earlier-url", 403))
        assertNull(recoverSaavnStream(null, "song", "YouTube", "url", "url", 403))
    }
}
