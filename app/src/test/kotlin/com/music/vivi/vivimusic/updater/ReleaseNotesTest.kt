package com.music.vivi.vivimusic.updater

import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun preservesHeadingsParagraphsAndIndividualBullets() {
        val body =
            """
            > The first release of VIVIN.

            ## Design
            - Refined player controls.
            - Improved settings.

            ## Playback
            * Smoother crossfade.
              Better transition handling.

            Thanks to the upstream contributors.
            """
                .trimIndent()
                .replace("\n", "\r\n")

        assertEquals(
            listOf(
                ChangelogSection("", emptyList(), "The first release of VIVIN."),
                ChangelogSection(
                    "Design",
                    listOf("Refined player controls.", "Improved settings."),
                ),
                ChangelogSection(
                    "Playback",
                    listOf("Smoother crossfade. Better transition handling."),
                ),
                ChangelogSection("", emptyList(), "Thanks to the upstream contributors."),
            ),
            parseReleaseNotes(body),
        )
    }

    @Test
    fun handlesPlainHeadingsAndEditedReleaseBodies() {
        val before = parseReleaseNotes("Old draft.")
        val edited =
            parseReleaseNotes(
                "Final text. Summarized.\n\nDesign and user experience\n\n- New cards\n- Better icons",
            )
        assertEquals("Old draft.", before.single().description)
        assertEquals(
            "Final text. Summarized.\n\nDesign and user experience",
            edited.single().description,
        )
        assertEquals(listOf("New cards", "Better icons"), edited.single().items)
        assertEquals(emptyList<ChangelogSection>(), parseReleaseNotes("  \n"))
    }
}
