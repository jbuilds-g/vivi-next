package com.music.vivi.utils

import android.content.Context
import androidx.datastore.preferences.core.*
import com.music.vivi.constants.*
import com.music.vivi.eq.data.SavedEQProfile
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

/** Only explicitly portable keys may cross installations, even for legacy full-store backups. */
internal object BackupPreferences {
    private val version = intPreferencesKey("vivin.backup.format")
    private val loginSelection = booleanPreferencesKey("vivin.backup.logins")
    private val apiSelection = booleanPreferencesKey("vivin.backup.apiKeys")
    private val json = Json { ignoreUnknownKeys = true }

    // SharedPreferences live outside DataStore. Keep their entries separate in the same protobuf.
    private val extras =
        mapOf(
            "settings" to
                mapOf(
                    "auto_update_check" to true,
                    "update_notifications" to true,
                    "beta_updates" to false,
                ),
            "vivi_eq_prefs" to
                buildMap<String, Any> {
                    put("enabled", false)
                    put("mode", 0)
                    repeat(10) { put("band_$it", 0f) }
                },
            "nanosonic_eq_profiles" to mapOf("eq_profiles" to "", "active_profile_id" to ""),
        )

    fun complete(source: Preferences) = source.asMap()[version] == 1

    // Only the encrypted entry may carry account credentials. Legacy/plain settings never do.
    fun privateSnapshot(source: Preferences, selection: BackupSelection): Preferences =
        mutablePreferencesOf().apply {
            require(selection.sensitive)
            this[version] = 1
            this[loginSelection] = selection.logins
            this[apiSelection] = selection.apiKeys
            copyPrivate(source, this, selection.logins, selection.apiKeys, resetMissing = false)
        }

    fun restorePrivate(source: Preferences, target: MutablePreferences) {
        require(complete(source)) { "Unknown protected backup format" }
        val logins = source[loginSelection] == true
        val apiKeys = source[apiSelection] == true
        require(logins || apiKeys) { "Empty protected backup" }
        copyPrivate(source, target, logins, apiKeys, resetMissing = true)
    }

    private fun copyPrivate(
        source: Preferences,
        target: MutablePreferences,
        logins: Boolean,
        apiKeys: Boolean,
        resetMissing: Boolean,
    ) {
        val values = source.asMap()
        if (logins) {
            copyKeys(
                values,
                target,
                resetMissing,
                InnerTubeCookieKey,
                VisitorCookieKey,
                VisitorDataKey,
                DataSyncIdKey,
                AccountNameKey,
                AccountEmailKey,
                AccountChannelHandleKey,
                SelectedYtmPlaylistsKey,
                SpotifySessionKey,
                LyricsifySessionKey,
                DiscordTokenKey,
                DiscordUsernameKey,
                DiscordNameKey,
                DiscordAvatarKey,
                LastFMSessionKey,
                LastFMUsernameKey,
                LastFMAvatarUrlKey,
                LastFMScrobbleCountKey,
                ProxyUsernameKey,
                ProxyPasswordKey,
                ProxyUrlKey,
                ProxyTypeKey,
            )
            copyKeys(values, target, resetMissing, ProxyEnabledKey)
        }
        if (apiKeys) {
            copyKeys(
                values,
                target,
                resetMissing,
                GitHubAccessTokenKey,
                OpenRouterApiKey,
                OpenRouterBaseUrlKey,
                DeeplApiKey,
                ListenBrainzTokenKey,
                ListenBrainzUsernameKey,
                ListenBrainzApiUrlKey,
            )
        }
    }

    suspend fun snapshot(context: Context): Preferences =
        mutablePreferencesOf().apply {
            copySettings(context.dataStore.data.first(), this)
            this[version] = 1
            for ((file, fields) in extras) {
                val values = context.getSharedPreferences(file, Context.MODE_PRIVATE).all
                for (field in fields.keys) {
                    val name = "vivin.$file.$field"
                    when (val value = values[field]) {
                        is Boolean -> this[booleanPreferencesKey(name)] = value
                        is Int -> this[intPreferencesKey(name)] = value
                        is Float -> if (value.isFinite()) this[floatPreferencesKey(name)] = value
                        is String -> this[stringPreferencesKey(name)] = value
                    }
                }
            }
        }

    suspend fun apply(context: Context, source: Preferences?, privateSettings: Preferences?) {
        val restored =
            context.dataStore.edit {
                if (source != null) copySettings(source, it)
                if (privateSettings != null) restorePrivate(privateSettings, it)
            }
        if (source != null && complete(source)) {
            val values = source.asMap()
            for ((file, fields) in extras) {
                val editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
                for ((field, type) in fields) {
                    val name = "vivin.$file.$field"
                    val value = values[stringPreferencesKey(name)]
                    when {
                        value == null -> editor.remove(field)
                        type is Boolean && value is Boolean -> editor.putBoolean(field, value)
                        type is Int && value is Int && value in 0..1 -> editor.putInt(field, value)
                        type is Float && value is Float && value.isFinite() ->
                            editor.putFloat(field, value)
                        type is String && value is String -> {
                            if (field == "eq_profiles")
                                json.decodeFromString<List<SavedEQProfile>>(value)
                            editor.putString(field, value)
                        }
                        else -> error("Invalid backup setting: $field")
                    }
                }
                check(editor.commit())
            }
        }
        if (source != null)
            AutoBackupHelper.updateWeeklyBackupWork(
                context,
                (restored[AutoBackupEnabledKey] ?: true) && restored[AutoBackupWeeklyKey] == true,
            )
    }

    fun copySettings(source: Preferences, target: MutablePreferences) {
        val values = source.asMap()
        // New snapshots represent defaults by absence. Older exports contained only a subset.
        val resetMissing = complete(source)
        copyKeys(
            values,
            target,
            resetMissing,
            EnableDynamicIconKey,
            EnableHighRefreshRateKey,
            DynamicThemeKey,
            PureBlackKey,
            PureBlackMiniPlayerKey,
            MiniPlayerOutlineKey,
            EnableLandscapeScalingKey,
            SlimNavBarKey,
            FloatingNavBarKey,
            FrostedBarsKey,
            FrostedMiniPlayerKey,
            SquigglySliderKey,
            SwipeToSongKey,
            SwipeToRemoveSongKey,
            UseNewPlayerDesignKey,
            UseExpressiveAlbumDesignKey,
            ExpressiveSongAlbumImageKey,
            UseNewMiniPlayerDesignKey,
            UseAppleMiniPlayerKey,
            HidePlayerThumbnailKey,
            HidePlayerStatusBarKey,
            ShowPlayerThumbnailShadowKey,
            CropAlbumArtKey,
            SeekExtraSeconds,
            PauseOnMute,
            ResumeOnBluetoothConnectKey,
            KeepScreenOn,
            EnableSettingsPopupKey,
            EnableKugouKey,
            EnableYouTubeLyricsKey,
            EnableLrcLibKey,
            EnableLrcRedKey,
            EnableLrcCxKey,
            EnableBetterLyricsKey,
            EnableBetterLyricsPortatoKey,
            EnableGeniusLyricsKey,
            EnableSpotifyLyricsKey,
            EnableYouLyPlusKey,
            EnablePaxsenixKey,
            EnableUnisonKey,
            EnableBiniLyricsKey,
            AiListKey,
            AiWarningsKey,
            HideExplicitKey,
            HideVideoSongsKey,
            HideYoutubeShortsKey,
            ShowArtistDescriptionKey,
            ShowArtistSubscriberCountKey,
            ShowMonthlyListenersKey,
            ShowArtistBackgroundVideoKey,
            YtmSyncKey,
            AudioOffload,
            ImmersiveStereoKey,
            AudioTrackPlaybackParamsKey,
            EnableSaavnStreamingKey,
            EnableSponsorBlockKey,
            SponsorBlockSkipNonMusicKey,
            SponsorBlockSkipSponsorKey,
            SponsorBlockSkipSelfPromoKey,
            SponsorBlockSkipInteractionKey,
            SponsorBlockSkipIntroOutroKey,
            SponsorBlockSkipPreviewFillerKey,
            SponsorBlockShowToastKey,
            EnableAutoCipherFetchKey,
            EnableNotificationsKey,
            AutoBackupEnabledKey,
            AutoBackupWeeklyKey,
            AutoBackupBeforeUpdateKey,
            PersistentQueueKey,
            PersistentShuffleAcrossQueuesKey,
            RememberShuffleAndRepeatKey,
            ShuffleModeKey,
            SmartShuffleKey,
            SkipSilenceKey,
            SkipSilenceInstantKey,
            AudioNormalizationKey,
            AdaptiveNetworkStreamingKey,
            AutoLoadMoreKey,
            DisableLoadMoreWhenRepeatAllKey,
            AutoDownloadOnLikeKey,
            SimilarContent,
            AutoSkipNextOnErrorKey,
            StopMusicOnTaskClearKey,
            ShufflePlaylistFirstKey,
            PreventDuplicateTracksInQueueKey,
            CrossfadeEnabledKey,
            SmartCrossfadeKey,
            CrossfadeGaplessKey,
            CrossfadeManualSkipKey,
            BeatMatchingKey,
            AlwaysShowSkipNextKey,
            DisableScreenTimeoutKey,
            PauseListenHistoryKey,
            PauseSearchHistoryKey,
            DisableScreenshotKey,
            EnableDiscordRPCKey,
            DiscordUseDetailsKey,
            DiscordButton1VisibleKey,
            DiscordButton2VisibleKey,
            DiscordAdvancedModeKey,
            EnableGoogleCastKey,
            EnableListenTogetherKey,
            ListenTogetherAutoApprovalKey,
            ListenTogetherSyncVolumeKey,
            ListenTogetherSmartResyncKey,
            ListenTogetherInTopBarKey,
            EnableLastFMScrobblingKey,
            LastFMUseNowPlaying,
            LastFMUseSendLikes,
            SongSortDescendingKey,
            PlaylistSongSortDescendingKey,
            AutoPlaylistSongSortDescendingKey,
            ArtistSortDescendingKey,
            AlbumSortDescendingKey,
            PlaylistSortDescendingKey,
            AddToPlaylistSortDescendingKey,
            ArtistSongSortDescendingKey,
            MixSortDescendingKey,
            AlbumGridViewKey,
            ArtistGridViewKey,
            PlaylistGridViewKey,
            PlaylistEditLockKey,
            QueueEditLockKey,
            ShowWrappedCardKey,
            RandomizeHomeOrderKey,
            AlbumCanvasEnabledKey,
            ShowLikedPlaylistKey,
            ShowDownloadedPlaylistKey,
            ShowTopPlaylistKey,
            ShowCachedPlaylistKey,
            ShowAudioQualityBadgeKey,
            ShowCommentButtonKey,
            LibraryMixIsGridViewKey,
            AppleMusicFitImageKey,
            ShowLyricsKey,
            SwipeLyricsKey,
            EnableLyricsThumbnailPlayPauseKey,
            LyricsClickKey,
            LyricsScrollKey,
            LyricsRomanizeJapaneseKey,
            LyricsRomanizeKoreanKey,
            LyricsRomanizeChineseKey,
            LyricsRomanizeRussianKey,
            LyricsRomanizeUkrainianKey,
            LyricsRomanizeSerbianKey,
            LyricsRomanizeBulgarianKey,
            LyricsRomanizeBelarusianKey,
            LyricsRomanizeKyrgyzKey,
            LyricsRomanizeMacedonianKey,
            LyricsRomanizeHindiKey,
            LyricsRomanizePunjabiKey,
            LyricsRomanizeMalayalamKey,
            LyricsRomanizeArabicKey,
            LyricsRomanizeUrduKey,
            LyricsRomanizeAllKey,
            LyricsRomanizeAsMainKey,
            LyricsRomanizeCyrillicByLineKey,
            LyricsRomanizeKey,
            TranslateLyricsKey,
            LyricsPrioritizeSyncAccuracyKey,
            SwipeThumbnailKey,
            RotatingThumbnailKey,
            CanvasThumbnailAnimationKey,
            CanvasLoadOnlyWifiKey,
            SpotifyCanvasEnabledKey,
            DataSaverKey,
            DataSaverBackupCanvasKey,
            DataSaverBackupArtistBgVideoKey,
            DataSaverBackupAlbumCanvasKey,
            UseLoginForBrowse,
            EnableLyricsifyKey,
            EnableListenBrainzScrobblingKey,
            ListenBrainzUseNowPlayingKey,
            ListenBrainzUseSendLikesKey,
            AutoTranslateLyricsKey,
            HideOldPlayerVolumeSliderKey,
            DeveloperModeKey,
        )
        copyKeys(
            values,
            target,
            resetMissing,
            DensityScaleKey,
            CustomDensityScaleKey,
            PlayerThumbnailShadowElevationKey,
            ThumbnailCornerRadiusKey,
            PlaybackTempoKey,
            ImmersiveStereoIntensityKey,
            CrossfadeDurationKey,
            ScrobbleDelayPercentKey,
            HistoryDuration,
            PlayerVolumeKey,
            SwipeSensitivityKey,
        )
        copyKeys(
            values,
            target,
            resetMissing,
            SelectedThemeColorKey,
            PlaybackPitchKey,
            MaxImageCacheSizeKey,
            MaxSongCacheSizeKey,
            MaxSpotifyCanvasCacheSizeKey,
            MaxMotionArtworkCacheSizeKey,
            ListenTogetherAvatarIndexKey,
            ScrobbleMinSongDurationKey,
            ScrobbleDelaySecondsKey,
            RepeatModeKey,
        )
        copyKeys(
            values,
            target,
            resetMissing,
            DarkModeKey,
            SelectedFontKey,
            DefaultOpenTabKey,
            GridItemsSizeKey,
            SliderStyleKey,
            SuggestionCountryKey,
            AppLanguageKey,
            ContentLanguageKey,
            ContentCountryKey,
            AudioQualityKey,
            IpVersionKey,
            SaavnAudioQualityKey,
            CrossfadeCurveKey,
            TransitionModeKey,
            TransitionStyleKey,
            DiscordStatusKey,
            DiscordButton1TextKey,
            DiscordButton2TextKey,
            DiscordActivityTypeKey,
            DiscordActivityNameKey,
            ListenTogetherUsernameKey,
            ListenTogetherBlockedUsersKey,
            ChipSortTypeKey,
            SongSortTypeKey,
            PlaylistSongSortTypeKey,
            AutoPlaylistSongSortTypeKey,
            ArtistSortTypeKey,
            AlbumSortTypeKey,
            PlaylistSortTypeKey,
            AddToPlaylistSortTypeKey,
            ArtistSongSortTypeKey,
            MixSortTypeKey,
            SongFilterKey,
            ArtistFilterKey,
            AlbumFilterKey,
            QuickPicksKey,
            PreferredLyricsProviderKey,
            LyricsProviderOrderKey,
            ArtistSourceFilterKey,
            TopSize,
            PlayerButtonsStyleKey,
            PlayerBackgroundStyleKey,
            MiniPlayerBackgroundStyleKey,
            LyricsTextPositionKey,
            AiProviderKey,
            OpenRouterModelKey,
            TranslateModeKey,
            TranslateLanguageKey,
            DeeplFormalityKey,
            LyricsAnimationStyleKey,
            SearchSourceKey,
            MotionartworkSourceKey,
            AppIconKey,
            PersonalMusicBlocksKey,
            SmartPlaylistsKey,
        )
        copyKeys(
            values,
            target,
            resetMissing,
            PinnedLibraryItemsKey,
        )
    }

    private inline fun <reified T : Any> copyKeys(
        values: Map<Preferences.Key<*>, Any>,
        target: MutablePreferences,
        resetMissing: Boolean,
        vararg keys: Preferences.Key<T>,
    ) {
        for (key in keys) {
            val value = values[key]
            if (value == null) {
                if (resetMissing) target.remove(key)
                continue
            }
            if (value !is T || (value is Float && !value.isFinite())) continue
            if (value is Set<*> && value.any { it !is String }) continue
            if (key == DensityScaleKey && value is Float && value !in 0.5f..2f) continue
            target[key] = value
        }
    }
}
