package com.music.vivi.vivimusic.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionsUpdatesTest {
    @Test
    fun acceptsOnlyForkReleaseAndActionsDownloadUrls() {
        val name = "VIVIN-Gms-universal-release-vc10042.zip"
        val stable = "https://github.com/jbuilds-g/vivi-next/releases/download/v7.0.4-10042/$name"
        assertEquals(stable, stableDownloadUrl("v7.0.4-10042", name))
        assertTrue(isForkDownloadUrl(stable))
        assertEquals("https://nightly.link/jbuilds-g/vivi-next/actions/artifacts/123.zip", artifactDownloadUrl(123))
        assertTrue(isForkDownloadUrl(artifactDownloadUrl(123)))
        assertFalse(isForkDownloadUrl(stable.replace("jbuilds-g", "vivizzz007")))
        assertFalse(isForkDownloadUrl("$stable?redirect=1"))
        assertNull(stableDownloadUrl("../v7.0.4-10042", name))
        assertNull(stableDownloadUrl("v7.0.4-10042", "vivi.apk"))
    }

    @Test
    fun acceptsPushAndSignedDispatchRuns() {
        assertTrue(isUpdateBuildRun("push", "Fix playback"))
        assertTrue(isUpdateBuildRun("workflow_dispatch", "Signed Android release"))
        assertFalse(isUpdateBuildRun("workflow_dispatch", "Android CI"))
        assertFalse(isUpdateBuildRun("pull_request", "Signed Android release"))
    }

    @Test
    fun acceptsOnlyVersionedUniversalReleaseForInstalledVariant() {
        assertEquals(10042, updateArtifactVersion("VIVIN-Foss-universal-release-vc10042", foss = true))
        assertEquals(10043, updateArtifactVersion("VIVIN-Gms-universal-release-vc10043", foss = false))
        assertNull(updateArtifactVersion("VIVIN-Foss-universal-release-vc10042", foss = false))
        assertNull(updateArtifactVersion("VIVIN-Foss-universal-debug", foss = true))
        assertNull(updateArtifactVersion("VIVIN-Foss-universal-release", foss = true))
        assertNull(updateArtifactVersion("VIVIN-Gms-arm64-v8a-release-vc10042", foss = false))
        assertNull(updateArtifactVersion("VIVIN-Gms-universal-release-vc-invalid", foss = false))
    }

    @Test
    fun followsRenamesOnlyForTheOriginalRepositoryIdAndOwner() {
        val renamed = verifiedRepository(1499991494L, "jbuilds-g/renamed")
        val url = artifactDownloadUrl(17390903787L, renamed)
        assertTrue(isForkDownloadUrl(url, renamed))
        assertFalse(isForkDownloadUrl(url))
        assertFalse(isForkDownloadUrl("$url?redirect=1", renamed))
        assertTrue(runCatching { verifiedRepository(42L, renamed) }.isFailure)
        assertTrue(runCatching { verifiedRepository(1499991494L, "other/renamed") }.isFailure)
        assertTrue(runCatching { verifiedRepository(1499991494L, "jbuilds-g/../other") }.isFailure)
    }

    @Test
    fun fallbackNamesTheExactRunBuildAndFlavor() {
        val prefix = "https://nightly.link/jbuilds-g/vivi-next/actions/runs/50686333065/"
        assertEquals(prefix + "VIVIN-Gms-universal-release-vc10040.zip",
            runDownloadUrl(FORK_REPOSITORY, 50686333065L, 10040, false))
        assertEquals(prefix + "VIVIN-Foss-universal-release-vc10040.zip",
            runDownloadUrl(FORK_REPOSITORY, 50686333065L, 10040, true))
    }
}
