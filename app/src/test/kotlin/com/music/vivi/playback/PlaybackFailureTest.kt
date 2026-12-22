package com.music.vivi.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackFailureTest {
    @Test
    fun badStatusDoesNotImplyAnAgeRestriction() {
        for (code in listOf(null, 401, 403, 404, 410, 416)) {
            val failure = classifyPlaybackFailure(Exception("Response code: $code"), code, true)
            assertEquals(PlaybackFailure.HTTP, failure)
        }
    }

    @Test
    fun unrelatedWordsAndSignInAreNotAgeRestrictions() {
        for (text in listOf("page needs to be reloaded", "storage full", "bad message")) {
            assertEquals(
                PlaybackFailure.OTHER,
                classifyPlaybackFailure(Exception(text), null, false),
            )
        }
        assertEquals(
            PlaybackFailure.SIGN_IN,
            classifyPlaybackFailure(Exception("LOGIN_REQUIRED"), 403, true),
        )
    }

    @Test
    fun recognizesSpecificAgeSignalsInNestedErrors() {
        for (text in
            listOf("Sign in to confirm your age", "AGE_CHECK_REQUIRED", "Age-restricted video")) {
            val error = Exception("Source error", Exception("LOGIN_REQUIRED", Exception(text)))
            assertEquals(PlaybackFailure.AGE_RESTRICTED, classifyPlaybackFailure(error, 403, true))
        }
    }

    @Test
    fun distinguishesThrottlingAndServerOutages() {
        assertEquals(PlaybackFailure.RATE_LIMITED, classifyPlaybackFailure(Exception(), 429, true))
        assertEquals(PlaybackFailure.SERVER, classifyPlaybackFailure(Exception(), 503, true))
    }
}
