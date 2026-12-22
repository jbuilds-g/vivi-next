package com.music.vivi.utils

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.music.vivi.constants.*
import org.junit.Assert.*
import org.junit.Test

class BackupPreferencesTest {
    @Test
    fun loginAndApiSelectionsAreIndependent() {
        val source =
            mutablePreferencesOf().apply {
                this[InnerTubeCookieKey] = "source-session"
                this[SpotifySessionKey] = "source-spotify"
                this[DeeplApiKey] = "source-key"
                this[GitHubAccessTokenKey] = "source-github"
                this[FrostedBarsKey] = true
                this[stringPreferencesKey("unknown_secret")] = "excluded"
            }
        val logins = BackupPreferences.privateSnapshot(source, BackupSelection(logins = true))
        assertNull(logins[DeeplApiKey])
        assertNull(logins[FrostedBarsKey])
        assertNull(logins[stringPreferencesKey("unknown_secret")])
        val target =
            mutablePreferencesOf().apply {
                this[DeeplApiKey] = "destination-key"
                this[InnerTubeCookieKey] = "destination-session"
                this[DiscordTokenKey] = "old-discord"
            }
        BackupPreferences.restorePrivate(logins, target)
        assertEquals("source-session", target[InnerTubeCookieKey])
        assertEquals("source-spotify", target[SpotifySessionKey])
        assertEquals("destination-key", target[DeeplApiKey])
        assertNull(target[DiscordTokenKey])

        val keys = BackupPreferences.privateSnapshot(source, BackupSelection(apiKeys = true))
        assertNull(keys[InnerTubeCookieKey])
        BackupPreferences.restorePrivate(keys, target)
        assertEquals("source-key", target[DeeplApiKey])
        assertEquals("source-github", target[GitHubAccessTokenKey])
        assertEquals("source-session", target[InnerTubeCookieKey])
    }

    @Test
    fun defaultAndEmptySelections() {
        assertTrue(BackupSelection().library)
        assertTrue(BackupSelection().settings)
        assertFalse(BackupSelection().sensitive)
        assertFalse(BackupSelection(library = false, settings = false).hasContent)
        assertTrue(BackupSelection(library = false, settings = false, apiKeys = true).hasContent)
    }

    @Test
    fun roundTripPortablePreferencesWithoutSecretsOrPaths() {
        val source =
            mutablePreferencesOf().apply {
                this[FloatingNavBarKey] = true
                this[FrostedBarsKey] = true
                this[PureBlackKey] = true
                this[PlayerBackgroundStyleKey] = "DEFAULT"
                this[CrossfadeDurationKey] = 5f
                this[PlaybackPitchKey] = 1
                this[AiListKey] = true
                this[PinnedLibraryItemsKey] = setOf("p1", "p2")
                this[InnerTubeCookieKey] = "private"
                this[DeeplApiKey] = "private"
                this[CustomFontPathKey] = "/old/font"
                this[stringPreferencesKey("future_secret")] = "private"
            }
        val archive = mutablePreferencesOf()
        BackupPreferences.copySettings(source, archive)
        assertEquals(8, archive.asMap().size)
        val target = mutablePreferencesOf().apply { this[InnerTubeCookieKey] = "local" }
        BackupPreferences.copySettings(archive, target)
        assertEquals("local", target[InnerTubeCookieKey])
        assertNull(target[CustomFontPathKey])
        assertNull(target[DeeplApiKey])
        assertEquals(true, target[FloatingNavBarKey])
        assertEquals(true, target[FrostedBarsKey])
        assertEquals(true, target[PureBlackKey])
        assertEquals(true, target[AiListKey])
        assertEquals("DEFAULT", target[PlayerBackgroundStyleKey])
        assertEquals(setOf("p1", "p2"), target[PinnedLibraryItemsKey])
        assertEquals(5f, target[CrossfadeDurationKey]!!, 0f)
    }

    @Test
    fun legacyBackupsMergeWhileCompleteBackupsRestoreDefaults() {
        val target =
            mutablePreferencesOf().apply {
                this[FrostedBarsKey] = true
                this[GitHubAccessTokenKey] = "local"
            }
        val archive = mutablePreferencesOf().apply { this[SmartCrossfadeKey] = true }
        BackupPreferences.copySettings(archive, target)
        assertEquals(true, target[FrostedBarsKey])
        assertEquals(true, target[SmartCrossfadeKey])
        archive[intPreferencesKey("vivin.backup.format")] = 1
        BackupPreferences.copySettings(archive, target)
        assertNull(target[FrostedBarsKey])
        assertEquals("local", target[GitHubAccessTokenKey])
    }

    @Test
    fun rejectsMalformedValuesWithoutDiscardingValidOnes() {
        val archive =
            mutablePreferencesOf().apply {
                this[DensityScaleKey] = Float.NaN
                this[stringPreferencesKey(PureBlackKey.name)] = "true"
                this[SmartCrossfadeKey] = true
            }
        val target = mutablePreferencesOf()
        BackupPreferences.copySettings(archive, target)
        assertNull(target[DensityScaleKey])
        assertNull(target[PureBlackKey])
        assertEquals(true, target[SmartCrossfadeKey])
    }
}
