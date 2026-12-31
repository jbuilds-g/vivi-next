/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SeasonalEffectsTest {
    private val newYear =
        SeasonalEvent(
            id = "new_year",
            preset = "FIREWORKS",
            start = "12-31",
            end = "01-01",
            colors = listOf("#FFD700", "#FFFFFF"),
            intensity = 0.8f,
            enabled = true,
        )

    @Test
    fun yearWrapRangeMatchesBothSidesAndSkipsOtherDays() {
        assertEquals("new_year", SeasonalEffects.resolveForDate(listOf(newYear), 12, 31)?.id)
        assertEquals("new_year", SeasonalEffects.resolveForDate(listOf(newYear), 1, 1)?.id)
        assertNull(SeasonalEffects.resolveForDate(listOf(newYear), 12, 30))
        assertNull(SeasonalEffects.resolveForDate(listOf(newYear), 1, 2))
    }

    @Test
    fun standardRangeAndDisabledFlagWorkAsExpected() {
        val winter =
            SeasonalEvent(
                id = "winter_snow",
                preset = "SNOW",
                start = "12-20",
                end = "12-26",
                enabled = true,
            )
        assertNotNull(SeasonalEffects.resolveForDate(listOf(winter), 12, 24))
        assertNull(SeasonalEffects.resolveForDate(listOf(winter.copy(enabled = false)), 12, 24))
    }

    @Test
    fun parseHexColorAndMonthDayValidateInput() {
        assertEquals(0xFFFFD700.toInt(), SeasonalEffects.parseHexColor("#FFD700"))
        assertNull(SeasonalEffects.parseHexColor("not-a-color"))
        assertEquals(1231, SeasonalEffects.parseMonthDay("12-31"))
        assertNull(SeasonalEffects.parseMonthDay("13-01"))
    }
}
