package com.music.vivi.ui.theme

import java.io.File
import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomFontMetadataTest {

    private fun bundledFont(name: String): File {
        val candidates =
            listOf(
                File("src/main/res/font/$name"),
                File("app/src/main/res/font/$name"),
            )
        return candidates.firstOrNull { it.exists() }
            ?: error("Bundled font not found for test: $name")
    }

    @Test
    fun googleSansFlexExposesItsWeightAxis() {
        val metadata = checkNotNull(inspectFontFile(bundledFont("google_sans_flex.ttf")))
        val axis = checkNotNull(metadata.wghtAxis)
        assertTrue(metadata.isVariableWeight)
        assertEquals(1f, axis.min, 0.01f)
        assertEquals(400f, axis.default, 0.01f)
        assertEquals(1000f, axis.max, 0.01f)
        assertEquals(
            listOf(1, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000),
            resolveVariableWeights(axis),
        )
    }

    @Test
    fun staticFontsReportExactOs2Weights() {
        // A one-table SFNT fixture keeps parser coverage independent of app assets.
        val tableOffset = 12 + 16
        val tableLength = 78
        val fontBytes =
            ByteBuffer.allocate(tableOffset + tableLength).apply {
                putInt(0x00010000)
                putShort(1)
                putShort(16)
                position(12)
                put("OS/2".toByteArray(Charsets.US_ASCII))
                putInt(0)
                putInt(tableOffset)
                putInt(tableLength)
            }
        val file = File.createTempFile("static_font", ".ttf")
        try {
            for (expectedWeight in listOf(300, 400, 500, 600, 700)) {
                fontBytes.putShort(tableOffset + 4, expectedWeight.toShort())
                file.writeBytes(fontBytes.array())

                val metadata = checkNotNull(inspectFontFile(file))
                assertFalse(metadata.isVariableWeight)
                assertEquals(expectedWeight, metadata.weightClass)
                assertEquals(expectedWeight, resolveStaticFontWeight(file, metadata))
            }
        } finally {
            file.delete()
        }
    }

    @Test
    fun resolvesNonMultipleVariableBoundsCleanly() {
        val narrow = AxisRange(min = 250f, default = 400f, max = 650f)
        assertEquals(
            listOf(250, 300, 400, 500, 600, 650),
            resolveVariableWeights(narrow),
        )
    }

    @Test
    fun infersWeightsFromStaticFilenamesBeforeFallingBack() {
        assertEquals(600, inferWeightFromFileName("Inter-SemiBold.ttf"))
        assertEquals(800, inferWeightFromFileName("PlusJakartaSans-ExtraBold.ttf"))
        assertEquals(200, inferWeightFromFileName("SFPro-UltraLight.ttf"))
        assertEquals(500, inferWeightFromFileName("Roboto_Medium.otf"))
        assertEquals(700, inferWeightFromFileName("GoogleSans-Bold.ttf"))
        assertEquals(300, inferWeightFromFileName("Outfit-Light.ttf"))
        assertEquals(400, inferWeightFromFileName("Custom-Regular.ttf"))
        assertNull(inferWeightFromFileName("MyCoolDisplayFont.ttf"))
    }

    @Test
    fun invalidFontFilesReturnNullSafely() {
        val tmp = File.createTempFile("not_a_font", ".ttf")
        try {
            tmp.writeText("definitely not sfnt bytes")
            assertNull(inspectFontFile(tmp))
        } finally {
            tmp.delete()
        }
    }
}
