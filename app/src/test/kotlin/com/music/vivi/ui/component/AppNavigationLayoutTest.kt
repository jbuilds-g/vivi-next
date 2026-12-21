package com.music.vivi.ui.component

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationLayoutTest {
    @Test
    fun navigationAdaptsToWidthInsteadOfOrientationAlone() {
        assertFalse(shouldUseNavigationRail(400.dp, 800.dp))
        assertFalse(shouldUseNavigationRail(590.dp, 360.dp))
        assertFalse(shouldUseNavigationRail(700.dp, 1000.dp))
        assertTrue(shouldUseNavigationRail(700.dp, 400.dp))
        assertTrue(shouldUseNavigationRail(840.dp, 1100.dp))
    }
}
