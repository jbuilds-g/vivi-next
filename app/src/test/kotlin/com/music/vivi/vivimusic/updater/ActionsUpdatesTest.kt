package com.music.vivi.vivimusic.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionsUpdatesTest {
    @Test
    fun acceptsPushAndSignedDispatchRuns() {
        assertTrue(isUpdateBuildRun("push", "Fix playback"))
        assertTrue(isUpdateBuildRun("workflow_dispatch", "Signed Android release"))
        assertFalse(isUpdateBuildRun("workflow_dispatch", "Android CI"))
        assertFalse(isUpdateBuildRun("pull_request", "Signed Android release"))
    }

    @Test
    fun acceptsOnlyVersionedUniversalReleaseForInstalledVariant() {
        assertEquals(10042, updateArtifactVersion("Vivi-Foss-universal-release-vc10042", foss = true))
        assertEquals(10043, updateArtifactVersion("Vivi-Gms-universal-release-vc10043", foss = false))
        assertNull(updateArtifactVersion("Vivi-Foss-universal-release-vc10042", foss = false))
        assertNull(updateArtifactVersion("Vivi-Foss-universal-debug", foss = true))
        assertNull(updateArtifactVersion("Vivi-Foss-universal-release", foss = true))
        assertNull(updateArtifactVersion("Vivi-Gms-arm64-v8a-release-vc10042", foss = false))
        assertNull(updateArtifactVersion("Vivi-Gms-universal-release-vc-invalid", foss = false))
    }
}
