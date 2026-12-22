package com.music.vivi.vivimusic.updater

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionsUpdatesTest {
    @Test
    fun acceptsOnlyForkReleaseDownloadUrls() {
        val name = "VIVIN-Gms-universal-release-vc10042.zip"
        val stable = "https://github.com/jbuilds-g/vivi-next/releases/download/v7.0.4-10042/$name"
        assertEquals(stable, releaseDownloadUrl("v7.0.4-10042", name))
        assertTrue(isForkDownloadUrl(stable))
        assertFalse(
            isForkDownloadUrl("https://nightly.link/jbuilds-g/vivi-next/actions/artifacts/123.zip"),
        )
        assertFalse(isForkDownloadUrl(stable.replace("jbuilds-g", "vivizzz007")))
        assertFalse(isForkDownloadUrl("$stable?redirect=1"))
        assertNull(releaseDownloadUrl("../v7.0.4-10042", name))
        assertNull(releaseDownloadUrl("v7.0.4-10042", "vivi.apk"))
    }

    @Test
    fun acceptsCleanTagsAndDirectSignedApksWithoutBreakingLegacyReleases() {
        val gms = "VIVIN-Gms-universal-release-vc10060.apk"
        val foss = "VIVIN-Foss-universal-release-vc10060.apk"
        val legacy = "VIVIN-Gms-universal-release-vc10058.zip"

        assertTrue(isStableReleaseTag("v1.0.1"))
        assertTrue(isStableReleaseTag("v1.0.0-10058"))
        assertFalse(isStableReleaseTag("v1.0.1-beta"))
        assertFalse(isStableReleaseTag("../v1.0.1"))
        assertEquals(10060, stableReleaseAssetVersion("v1.0.1", gms, false))
        assertEquals(10060, stableReleaseAssetVersion("v1.0.1", foss, true))
        assertNull(stableReleaseAssetVersion("v1.0.1", gms, true))
        assertNull(stableReleaseAssetVersion("v1.0.1", legacy, false))
        assertEquals(10058, stableReleaseAssetVersion("v1.0.0-10058", legacy, false))
        assertNull(stableReleaseAssetVersion("v1.0.0-10059", legacy, false))
        assertNull(stableReleaseAssetVersion("v1.0.1-10058", gms, false))
        assertNull(stableReleaseAssetVersion("v1.0.1", "VIVIN-Gms-universal-release.apk", false))
        assertNull(
            stableReleaseAssetVersion("v1.0.1", "VIVIN-Gms-universal-release-vc0.apk", false),
        )
        val url = "https://github.com/jbuilds-g/vivi-next/releases/download/v1.0.1/$gms"
        assertEquals(url, releaseDownloadUrl("v1.0.1", gms))
        assertTrue(isForkDownloadUrl(url))
        assertFalse(isForkDownloadUrl("$url?redirect=1"))
        assertFalse(isForkDownloadUrl(url.replace("jbuilds-g", "other")))
    }

    @Test
    fun acceptsOnlyVersionedUniversalReleaseForInstalledVariant() {
        assertEquals(
            10042,
            updateArtifactVersion("VIVIN-Foss-universal-release-vc10042", foss = true),
        )
        assertEquals(
            10043,
            updateArtifactVersion("VIVIN-Gms-universal-release-vc10043", foss = false),
        )
        assertNull(updateArtifactVersion("VIVIN-Foss-universal-release-vc10042", foss = false))
        assertNull(updateArtifactVersion("VIVIN-Foss-universal-debug", foss = true))
        assertNull(updateArtifactVersion("VIVIN-Foss-universal-release", foss = true))
        assertNull(updateArtifactVersion("VIVIN-Gms-arm64-v8a-release-vc10042", foss = false))
        assertNull(updateArtifactVersion("VIVIN-Gms-universal-release-vc-invalid", foss = false))
    }

    @Test
    fun followsRenamesOnlyForTheOriginalRepositoryIdAndOwner() {
        val renamed = verifiedRepository(1499991494L, "jbuilds-g/renamed")
        val url =
            requireNotNull(
                releaseDownloadUrl(
                    DEVELOPMENT_RELEASE_TAG,
                    "VIVIN-Foss-universal-release-vc10065.apk",
                    renamed,
                ),
            )
        assertTrue(isForkDownloadUrl(url, renamed))
        assertFalse(isForkDownloadUrl(url))
        assertFalse(isForkDownloadUrl("$url?redirect=1", renamed))
        assertTrue(runCatching { verifiedRepository(42L, renamed) }.isFailure)
        assertTrue(runCatching { verifiedRepository(1499991494L, "other/renamed") }.isFailure)
        assertTrue(runCatching { verifiedRepository(1499991494L, "jbuilds-g/../other") }.isFailure)
    }

    @Test
    fun developmentUsesOnlyVersionedApksFromItsOwnRelease() {
        val name = "VIVIN-Gms-universal-release-vc10065.apk"
        val url = "https://github.com/jbuilds-g/vivi-next/releases/download/development-build/$name"
        assertEquals(url, releaseDownloadUrl(DEVELOPMENT_RELEASE_TAG, name))
        assertTrue(isForkDownloadUrl(url))
        assertFalse(isForkDownloadUrl("$url?redirect=1"))
        assertFalse(isForkDownloadUrl(url.replace("development-build", "beta")))
        assertFalse(isForkDownloadUrl(url.replace(".apk", ".zip")))
        assertNull(releaseAssetVersion(DEVELOPMENT_RELEASE_TAG, name, true))
        assertNull(stableReleaseAssetVersion(DEVELOPMENT_RELEASE_TAG, name, false))
    }

    private fun apk(version: Int, foss: Boolean): JSONObject {
        val flavor = if (foss) "Foss" else "Gms"
        val name = "VIVIN-$flavor-universal-release-vc$version.apk"
        return JSONObject()
            .put("name", name)
            .put("browser_download_url", releaseDownloadUrl(DEVELOPMENT_RELEASE_TAG, name))
            .put("state", "uploaded")
            .put("size", 1024)
            .put("digest", "sha256:" + "a".repeat(64))
            .put("updated_at", "2026-12-21T00:00:00Z")
    }

    private fun developmentRelease(vararg assets: JSONObject): JSONObject =
        JSONObject()
            .put("tag_name", DEVELOPMENT_RELEASE_TAG)
            .put("name", "VIVIN Development #10065")
            .put("draft", false)
            .put("prerelease", true)
            .put("body", "Fix updater")
            .put("assets", JSONArray(assets.toList()))

    @Test
    fun onlyOffersPublishedVersionEvenWhileNewAssetsAreUploading() {
        val release = developmentRelease(apk(10066, false), apk(10065, false), apk(10065, true))
        val gms = parseUpdateRelease(release, UpdateChannel.DEVELOPMENT, false)
        val foss = parseUpdateRelease(release, UpdateChannel.DEVELOPMENT, true)
        assertEquals(10065, gms?.versionCode)
        assertEquals(10065, foss?.versionCode)
        assertEquals("Fix updater", gms?.title)
        assertEquals("a".repeat(64), gms?.digest)
        assertTrue(gms?.downloadUrl?.endsWith("Gms-universal-release-vc10065.apk") == true)
        assertTrue(foss?.downloadUrl?.endsWith("Foss-universal-release-vc10065.apk") == true)
        assertNull(
            parseUpdateRelease(
                developmentRelease(apk(10066, false)),
                UpdateChannel.DEVELOPMENT,
                false,
            ),
        )
        assertNull(parseUpdateRelease(release, UpdateChannel.MAIN, false))
        assertNull(parseUpdateRelease(release.put("draft", true), UpdateChannel.DEVELOPMENT, false))
        assertNull(
            parseUpdateRelease(
                release.put("draft", false).put("prerelease", false),
                UpdateChannel.DEVELOPMENT,
                false,
            ),
        )
    }

    @Test
    fun rejectsInvalidDevelopmentAssets() {
        val channel = UpdateChannel.DEVELOPMENT
        assertNull(parseUpdateRelease(developmentRelease(apk(10065, true)), channel, false))
        assertNull(
            parseUpdateRelease(
                developmentRelease(apk(10065, false).put("digest", "invalid")),
                channel,
                false,
            ),
        )
        assertNull(
            parseUpdateRelease(
                developmentRelease(apk(10065, false).put("state", "starter")),
                channel,
                false,
            ),
        )
        assertNull(
            parseUpdateRelease(
                developmentRelease(apk(10065, false).put("size", 0)),
                channel,
                false,
            ),
        )
        val wrongUrl = apk(10065, false).put("browser_download_url", "https://example.com/app.apk")
        assertNull(
            parseUpdateRelease(developmentRelease(wrongUrl), channel, false) { FORK_REPOSITORY },
        )
    }
}
