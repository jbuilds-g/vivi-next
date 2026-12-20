package com.music.innertube.models

import com.music.innertube.models.AiChannelFilter.Channels
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiChannelFilterTest {
    private val id = "UCabcdefghijklmnopqrstuv"
    private val main = Channels(sequenceOf("! header", "", "@Synth-Unit", id))

    @Test fun normalizesHandlesButKeepsChannelIdsCaseSensitive() {
        val filter = AiChannelFilter(main)
        assertTrue(filter.matches(id, "Renamed"))
        assertFalse(filter.matches(id.uppercase(), "Renamed"))
        assertTrue(filter.matches(null, "Synth Unit - Topic"))
        assertFalse(filter.matches(null, "Synth Unit Orchestra"))
        assertFalse(filter.matches(null, "Header"))
    }

    @Test fun optionalWarningsAndCollaborations() {
        val song = SongItem("song", "Title", listOf(Artist("One", null), Artist("Two", null)), thumbnail = "")
        assertFalse(AiChannelFilter(main).matches(song))
        assertTrue(AiChannelFilter(main, Channels(sequenceOf("@two"))).matches(song))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectInvalidDownload() {
        Channels(sequenceOf("<html>error</html>", "! no entries"))
    }
}
