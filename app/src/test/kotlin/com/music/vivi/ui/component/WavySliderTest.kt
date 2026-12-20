package com.music.vivi.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class WavySliderTest {
    @Test
    fun zeroDurationShowsZeroProgressWhileLoading() {
        assertEquals(0f, wavySliderFraction(0f, 0f, 0f), 0f)
        assertEquals(0f, wavySliderFraction(5000f, 0f, 0f), 0f)
        assertEquals(0.25f, wavySliderFraction(5000f, 0f, 20000f), 0f)
    }

    @Test
    fun invalidValuesAndRangesDoNotProduceNaN() {
        assertEquals(0f, wavySliderFraction(Float.NaN, 0f, 1f), 0f)
        assertEquals(0f, wavySliderFraction(Float.POSITIVE_INFINITY, 0f, 1f), 0f)
        assertEquals(0f, wavySliderFraction(5f, 10f, 0f), 0f)
        assertEquals(0f, wavySliderFraction(5f, 0f, Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun normalizesAndClampsProgressToTheTrack() {
        assertEquals(0f, wavySliderFraction(0f, 10f, 20f), 0f)
        assertEquals(0.5f, wavySliderFraction(15f, 10f, 20f), 0f)
        assertEquals(1f, wavySliderFraction(30f, 10f, 20f), 0f)
    }
}
