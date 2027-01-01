/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.screens.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.music.spotify.Spotify
import com.music.vivi.R
import com.music.vivi.constants.AiProviderKey
import com.music.vivi.constants.AutoBackupEnabledKey
import com.music.vivi.constants.CanvasThumbnailAnimationKey
import com.music.vivi.constants.CrossfadeEnabledKey
import com.music.vivi.constants.DarkModeKey
import com.music.vivi.constants.DefaultUseNewPlayerDesign
import com.music.vivi.constants.DiscordAdvancedModeKey
import com.music.vivi.constants.DiscordTokenKey
import com.music.vivi.constants.EnableDiscordRPCKey
import com.music.vivi.constants.EnableLastFMScrobblingKey
import com.music.vivi.constants.EnableSponsorBlockKey
import com.music.vivi.constants.FloatingNavBarKey
import com.music.vivi.constants.FrostedMiniPlayerKey
import com.music.vivi.constants.ImmersiveStereoKey
import com.music.vivi.constants.LastFMSessionKey
import com.music.vivi.constants.SkipSilenceKey
import com.music.vivi.constants.SmartCrossfadeKey
import com.music.vivi.constants.SpotifySessionKey
import com.music.vivi.constants.TransitionMode
import com.music.vivi.constants.TransitionModeKey
import com.music.vivi.constants.TransitionStyle
import com.music.vivi.constants.TransitionStyleKey
import com.music.vivi.constants.TranslateLyricsKey
import com.music.vivi.constants.UseNewPlayerDesignKey
import com.music.vivi.listentogether.RoomRole
import com.music.vivi.utils.rememberEnumPreference
import com.music.vivi.utils.rememberPreference
import com.music.vivi.viewmodels.ListenTogetherViewModel

internal var pendingSettingHighlightRes: Int? by mutableStateOf(null)

internal data class SettingSearchItem(
    @StringRes val titleRes: Int,
    @StringRes val breadcrumbRes: Int? = null,
    val route: String,
    @DrawableRes val iconRes: Int,
    val keywords: String = "",
)

@Composable
internal fun hiddenSettingsInSearch(): Set<Int> {
    val (floatingNav) = rememberPreference(FloatingNavBarKey, false)
    val (frostedMiniPlayer) = rememberPreference(FrostedMiniPlayerKey, false)
    val (newPlayer) = rememberPreference(UseNewPlayerDesignKey, DefaultUseNewPlayerDesign)
    val (darkMode) = rememberEnumPreference(DarkModeKey, DarkMode.AUTO)
    val darkTheme = darkMode == DarkMode.ON || (darkMode == DarkMode.AUTO && isSystemInDarkTheme())
    val (crossfade) = rememberPreference(CrossfadeEnabledKey, false)
    val (smartCrossfade) = rememberPreference(SmartCrossfadeKey, false)
    val (transitionMode) =
        rememberEnumPreference(
            TransitionModeKey,
            if (smartCrossfade) TransitionMode.SMART else TransitionMode.STANDARD,
        )
    val (transitionStyle) = rememberEnumPreference(TransitionStyleKey, TransitionStyle.AUTO)
    val (skipSilence) = rememberPreference(SkipSilenceKey, false)
    val (immersiveStereo) = rememberPreference(ImmersiveStereoKey, false)
    val (canvas) = rememberPreference(CanvasThumbnailAnimationKey, true)
    val (spotifySession) = rememberPreference(SpotifySessionKey, "")
    val (sponsorBlock) = rememberPreference(EnableSponsorBlockKey, true)
    val (autoBackup) = rememberPreference(AutoBackupEnabledKey, true)
    val (translateLyrics) = rememberPreference(TranslateLyricsKey, false)
    val (aiProvider) = rememberPreference(AiProviderKey, "OpenRouter")
    val (discordToken) = rememberPreference(DiscordTokenKey, "")
    val (discordRpc) = rememberPreference(EnableDiscordRPCKey, true)
    val (discordAdvanced) = rememberPreference(DiscordAdvancedModeKey, false)
    val (lastFmSession) = rememberPreference(LastFMSessionKey, "")
    val (scrobbling) = rememberPreference(EnableLastFMScrobblingKey, false)
    val listenTogether = hiltViewModel<ListenTogetherViewModel>()
    val room by listenTogether.roomState.collectAsState()
    val role by listenTogether.role.collectAsState()

    return buildSet {
        if (floatingNav) addAll(listOf(R.string.slim_navbar, R.string.listen_together_in_top_bar))
        if (frostedMiniPlayer) add(R.string.miniplayer_background_style)
        if (!newPlayer) add(R.string.player_slider_style)
        if (!newPlayer || Spotify.accessToken == null) add(R.string.enable_spotify_canvas)
        if (spotifySession.isBlank()) add(R.string.enable_spotify_lyrics)
        if (!darkTheme) add(R.string.cd_pure_black_mode)
        if (!skipSilence) add(R.string.skip_silence_instant)
        // The stereo width slider only appears while immersive stereo is on.
        if (!immersiveStereo) add(R.string.immersive_stereo_width)
        if (crossfade) {
            add(R.string.audio_offload)
            // Transition style only appears under Automix, and a cut hides duration/curve.
            if (transitionMode != TransitionMode.AUTOMIX) {
                add(R.string.transition_style)
            } else if (transitionStyle == TransitionStyle.CUT) {
                addAll(listOf(R.string.crossfade_duration, R.string.crossfade_curve))
            }
        } else {
            addAll(
                listOf(
                    R.string.smart_crossfade,
                    R.string.transition_style,
                    R.string.crossfade_duration,
                    R.string.crossfade_curve,
                    R.string.crossfade_gapless,
                    R.string.crossfade_manual_skip,
                ),
            )
        }
        if (!canvas)
            addAll(
                listOf(
                    R.string.canvas_source_auto,
                    R.string.canvas_source_apple_music,
                    R.string.canvas_source_vivimusic,
                    R.string.canvas_source_tidal,
                    R.string.canvas_load_only_wifi,
                ),
            )
        if (!sponsorBlock)
            addAll(
                listOf(
                    R.string.sponsorblock_skip_non_music,
                    R.string.sponsorblock_skip_sponsor,
                    R.string.sponsorblock_skip_selfpromo,
                    R.string.sponsorblock_skip_interaction,
                    R.string.sponsorblock_skip_intro_outro,
                    R.string.sponsorblock_skip_preview_filler,
                    R.string.sponsorblock_show_toast,
                ),
            )
        if (!autoBackup) addAll(listOf(R.string.weekly_backup, R.string.backup_before_update))
        if (!translateLyrics)
            addAll(listOf(R.string.ai_provider, R.string.ai_api_key, R.string.ai_target_language))
        if (!translateLyrics || aiProvider != "Custom") add(R.string.ai_base_url)
        if (!translateLyrics || aiProvider != "DeepL") add(R.string.ai_deepl_formality)
        if (!translateLyrics || aiProvider == "DeepL") add(R.string.ai_translation_mode)
        if (!translateLyrics || aiProvider == "DeepL" || aiProvider == "Custom")
            add(R.string.ai_model)
        if (discordToken.isEmpty()) add(R.string.enable_discord_rpc)
        if (discordToken.isEmpty() || !discordRpc)
            addAll(listOf(R.string.discord_use_details, R.string.discord_advanced_mode))
        if (discordToken.isEmpty() || !discordRpc || !discordAdvanced)
            addAll(
                listOf(
                    R.string.discord_activity_type,
                    R.string.discord_activity_name,
                    R.string.discord_button_1,
                    R.string.discord_button_2,
                ),
            )
        if (lastFmSession.isEmpty())
            addAll(listOf(R.string.enable_scrobbling, R.string.last_fm_send_likes))
        if (lastFmSession.isEmpty() || !scrobbling) add(R.string.lastfm_now_playing)
        if (room != null && role == RoomRole.GUEST) add(R.string.listen_together_auto_approval)
    }
}

internal val settingsSearchItems: List<SettingSearchItem> =
    listOf(
        // Update & Account
        SettingSearchItem(
            R.string.system_update,
            null,
            "settings/update",
            R.drawable.network_update,
        ),
        SettingSearchItem(
            R.string.repair_mode_title,
            R.string.system_update,
            "settings/repair",
            R.drawable.handyman,
        ),
        SettingSearchItem(
            R.string.update_preferences_title,
            R.string.system_update,
            "settings/update/preferences",
            R.drawable.update,
        ),
        SettingSearchItem(
            R.string.auto_update_check,
            R.string.update_preferences_title,
            "settings/update/preferences",
            R.drawable.refresh,
        ),
        SettingSearchItem(
            R.string.update_channel,
            R.string.update_preferences_title,
            "settings/update/preferences",
            R.drawable.network_update,
        ),
        SettingSearchItem(
            R.string.notification_settings,
            R.string.system_update,
            "settings/update/notification_permission",
            R.drawable.notification,
        ),
        SettingSearchItem(
            R.string.clear_downloaded_updates,
            R.string.system_update,
            "settings/update",
            R.drawable.delete,
        ),
        SettingSearchItem(
            R.string.changelog,
            R.string.system_update,
            "settings/changelog",
            R.drawable.changelog_paper,
        ),
        SettingSearchItem(R.string.account, null, "settings/account", R.drawable.google),
        SettingSearchItem(
            R.string.more_content,
            R.string.account,
            "settings/account",
            R.drawable.add_circle,
        ),
        SettingSearchItem(
            R.string.yt_sync,
            R.string.account,
            "settings/account",
            R.drawable.cloud_sync,
        ),
        SettingSearchItem(
            R.string.action_logout,
            R.string.account,
            "settings/account",
            R.drawable.logout,
        ),
        SettingSearchItem(
            R.string.advanced_login,
            R.string.account,
            "settings/account",
            R.drawable.token,
        ),
        SettingSearchItem(
            R.string.integrations,
            R.string.account,
            "settings/integrations",
            R.drawable.integration,
        ),
        SettingSearchItem(
            R.string.discord_integration,
            R.string.integrations,
            "settings/integrations/discord",
            R.drawable.discord,
            "discord rpc",
        ),
        SettingSearchItem(
            R.string.enable_discord_rpc,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.discord,
        ),
        SettingSearchItem(
            R.string.discord_use_details,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.info,
        ),
        SettingSearchItem(
            R.string.discord_advanced_mode,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.settings,
        ),
        SettingSearchItem(
            R.string.discord_activity_type,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.label,
        ),
        SettingSearchItem(
            R.string.discord_activity_name,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.edit,
        ),
        SettingSearchItem(
            R.string.discord_button_1,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.hyper_link,
        ),
        SettingSearchItem(
            R.string.discord_button_2,
            R.string.discord_integration,
            "settings/integrations/discord",
            R.drawable.link,
        ),
        SettingSearchItem(
            R.string.lastfm_integration,
            R.string.integrations,
            "settings/integrations/lastfm",
            R.drawable.lastfm,
            "lastfm scrobble",
        ),
        SettingSearchItem(
            R.string.enable_scrobbling,
            R.string.lastfm_integration,
            "settings/integrations/lastfm",
            R.drawable.check,
        ),
        SettingSearchItem(
            R.string.lastfm_now_playing,
            R.string.lastfm_integration,
            "settings/integrations/lastfm",
            R.drawable.play,
        ),
        SettingSearchItem(
            R.string.last_fm_send_likes,
            R.string.lastfm_integration,
            "settings/integrations/lastfm",
            R.drawable.thumb_up_like,
        ),
        SettingSearchItem(
            R.string.listenbrainz_integration,
            R.string.integrations,
            "settings/integrations/listenbrainz",
            R.drawable.listenbrainz,
            "listenbrainz scrobble",
        ),
        SettingSearchItem(
            R.string.enable_scrobbling,
            R.string.listenbrainz_integration,
            "settings/integrations/listenbrainz",
            R.drawable.check,
        ),
        SettingSearchItem(
            R.string.lastfm_now_playing,
            R.string.listenbrainz_integration,
            "settings/integrations/listenbrainz",
            R.drawable.play,
        ),
        SettingSearchItem(
            R.string.spotify,
            R.string.integrations,
            "settings/integrations/spotify",
            R.drawable.spotify,
        ),

        // Appearance
        SettingSearchItem(
            R.string.appearance,
            null,
            "settings/appearance",
            R.drawable.rounded_mobile_layout_24,
        ),
        SettingSearchItem(
            R.string.theme,
            R.string.appearance,
            "settings/appearance/theme",
            R.drawable.routine_theme,
            "dark light black dynamic color",
        ),
        SettingSearchItem(
            R.string.theme_mode,
            R.string.theme,
            "settings/appearance/theme",
            R.drawable.contrast,
        ),
        SettingSearchItem(
            R.string.color_palette,
            R.string.theme,
            "settings/appearance/theme",
            R.drawable.palette,
        ),
        SettingSearchItem(
            R.string.cd_pure_black_mode,
            R.string.theme,
            "settings/appearance/theme",
            R.drawable.dark_display,
            "amoled",
        ),
        SettingSearchItem(
            R.string.enable_dynamic_theme,
            R.string.theme,
            "settings/appearance/theme",
            R.drawable.dynamic,
            "material you",
        ),
        SettingSearchItem(
            R.string.app_font,
            R.string.appearance,
            "settings/appearance/font",
            R.drawable.font_text,
        ),
        SettingSearchItem(
            R.string.enable_high_refresh_rate,
            R.string.appearance,
            "settings/appearance",
            R.drawable.speed,
            "120hz 90hz fps",
        ),
        SettingSearchItem(
            R.string.enable_settings_dropdown,
            R.string.appearance,
            "settings/appearance",
            R.drawable.expand_more,
        ),
        SettingSearchItem(
            R.string.mini_player,
            R.string.appearance,
            "settings/appearance",
            R.drawable.nav_bar,
        ),
        SettingSearchItem(
            R.string.pure_black_mini_player,
            R.string.appearance,
            "settings/appearance",
            R.drawable.mini_player_dark,
        ),
        SettingSearchItem(
            R.string.miniplayer_background_style,
            R.string.appearance,
            "settings/appearance",
            R.drawable.mini_player_background,
        ),
        SettingSearchItem(
            R.string.frosted_miniplayer,
            R.string.appearance,
            "settings/appearance",
            R.drawable.mini_player_blur,
            "blur",
        ),
        SettingSearchItem(
            R.string.player_design,
            R.string.appearance,
            "settings/appearance",
            R.drawable.player_layout,
        ),
        SettingSearchItem(
            R.string.player_background_style,
            R.string.appearance,
            "settings/appearance",
            R.drawable.gradient,
        ),
        SettingSearchItem(
            R.string.hide_old_player_volume_slider,
            R.string.appearance,
            "settings/appearance",
            R.drawable.volume_off,
            "volume slider apple music classic old player",
        ),
        SettingSearchItem(
            R.string.hide_player_thumbnail,
            R.string.appearance,
            "settings/appearance",
            R.drawable.hide_image,
        ),
        SettingSearchItem(
            R.string.hide_player_status_bar,
            R.string.appearance,
            "settings/appearance",
            R.drawable.hide_status_bar,
            "topbar system bar",
        ),
        SettingSearchItem(
            R.string.show_player_thumbnail_shadow,
            R.string.appearance,
            "settings/appearance",
            R.drawable.artwork_shadow,
        ),
        SettingSearchItem(
            R.string.player_thumbnail_shadow_depth,
            R.string.appearance,
            "settings/appearance",
            R.drawable.shadow_depth,
        ),
        SettingSearchItem(
            R.string.thumbnail_corner_radius,
            R.string.appearance,
            "settings/appearance",
            R.drawable.rounded_corner,
        ),
        SettingSearchItem(
            R.string.crop_album_art,
            R.string.appearance,
            "settings/appearance",
            R.drawable.crop,
        ),
        SettingSearchItem(
            R.string.player_buttons_style,
            R.string.appearance,
            "settings/appearance",
            R.drawable.playback_controls,
        ),
        SettingSearchItem(
            R.string.player_slider_style,
            R.string.appearance,
            "settings/appearance",
            R.drawable.sliders,
        ),
        SettingSearchItem(
            R.string.enable_swipe_thumbnail,
            R.string.appearance,
            "settings/appearance",
            R.drawable.swipe_artwork,
        ),
        SettingSearchItem(
            R.string.rotating_thumbnail,
            R.string.appearance,
            "settings/appearance",
            R.drawable.rotate_artwork,
        ),
        SettingSearchItem(
            R.string.show_comment_button,
            R.string.appearance,
            "settings/appearance",
            R.drawable.chat_msg,
        ),
        SettingSearchItem(
            R.string.swipe_sensitivity,
            R.string.appearance,
            "settings/appearance",
            R.drawable.gesture_sensitivity,
        ),
        SettingSearchItem(
            R.string.use_expressive_album_design,
            R.string.appearance,
            "settings/appearance",
            R.drawable.album,
        ),
        SettingSearchItem(
            R.string.show_song_thumbnail_in_list,
            R.string.appearance,
            "settings/appearance",
            R.drawable.list_artwork,
        ),
        SettingSearchItem(
            R.string.lyrics_text_position,
            R.string.appearance,
            "settings/appearance",
            R.drawable.text_alignment,
        ),
        SettingSearchItem(
            R.string.lyrics_animation_style,
            R.string.appearance,
            "settings/appearance",
            R.drawable.text_animation,
        ),
        SettingSearchItem(
            R.string.lyrics_click_change,
            R.string.appearance,
            "settings/appearance",
            R.drawable.touch_lyrics,
        ),
        SettingSearchItem(
            R.string.lyrics_auto_scroll,
            R.string.appearance,
            "settings/appearance",
            R.drawable.text_scroll,
        ),
        SettingSearchItem(
            R.string.lyrics_swipe_to_change_song,
            R.string.appearance,
            "settings/appearance",
            R.drawable.swipe_lyrics,
        ),
        SettingSearchItem(
            R.string.lyrics_thumbnail_play_pause,
            R.string.appearance,
            "settings/appearance",
            R.drawable.artwork_play,
        ),
        SettingSearchItem(
            R.string.default_open_tab,
            R.string.appearance,
            "settings/appearance",
            R.drawable.tab,
        ),
        SettingSearchItem(
            R.string.swipe_song_to_add,
            R.string.appearance,
            "settings/appearance",
            R.drawable.swipe_add,
        ),
        SettingSearchItem(
            R.string.swipe_song_to_remove,
            R.string.appearance,
            "settings/appearance",
            R.drawable.swipe_remove,
        ),
        SettingSearchItem(
            R.string.slim_navbar,
            R.string.appearance,
            "settings/appearance",
            R.drawable.compact_navbar,
        ),
        SettingSearchItem(
            R.string.floating_navbar,
            R.string.appearance,
            "settings/appearance",
            R.drawable.floating_navbar,
        ),
        SettingSearchItem(
            R.string.frosted_navbar,
            R.string.appearance,
            "settings/appearance",
            R.drawable.blur_on,
            "blur",
        ),
        SettingSearchItem(
            R.string.listen_together_in_top_bar,
            R.string.appearance,
            "settings/appearance",
            R.drawable.group_outlined,
        ),
        SettingSearchItem(
            R.string.grid_cell_size,
            R.string.appearance,
            "settings/appearance",
            R.drawable.grid_view,
        ),
        SettingSearchItem(
            R.string.display_density,
            R.string.appearance,
            "settings/appearance",
            R.drawable.display_density,
        ),
        SettingSearchItem(
            R.string.enable_landscape_scaling,
            R.string.appearance,
            "settings/appearance",
            R.drawable.landscape_scale,
        ),
        SettingSearchItem(
            R.string.show_liked_playlist,
            R.string.appearance,
            "settings/appearance",
            R.drawable.favorite,
        ),
        SettingSearchItem(
            R.string.show_downloaded_playlist,
            R.string.appearance,
            "settings/appearance",
            R.drawable.offline,
        ),
        SettingSearchItem(
            R.string.show_top_playlist,
            R.string.appearance,
            "settings/appearance",
            R.drawable.trending_up,
        ),
        SettingSearchItem(
            R.string.show_cached_playlist,
            R.string.appearance,
            "settings/appearance",
            R.drawable.cached,
        ),

        // Player & Audio
        SettingSearchItem(
            R.string.player_and_audio,
            null,
            "settings/player",
            R.drawable.earbud_case,
        ),
        SettingSearchItem(
            R.string.audio_quality,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.high_quality,
        ),
        SettingSearchItem(
            R.string.jiosaavn_settings,
            R.string.player_and_audio,
            "settings/player/jio",
            R.drawable.music_note,
        ),
        SettingSearchItem(
            R.string.sponsorblock,
            R.string.player_and_audio,
            "settings/player/sponsorblock",
            R.drawable.sponsor_skip,
        ),
        SettingSearchItem(
            R.string.sponsorblock_skip_non_music,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.music_note,
        ),
        SettingSearchItem(
            R.string.sponsorblock_skip_sponsor,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.sponsor_skip,
        ),
        SettingSearchItem(
            R.string.sponsorblock_skip_selfpromo,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.person,
        ),
        SettingSearchItem(
            R.string.sponsorblock_skip_interaction,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.chat_msg,
        ),
        SettingSearchItem(
            R.string.sponsorblock_skip_intro_outro,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.crossfade_skip,
        ),
        SettingSearchItem(
            R.string.sponsorblock_skip_preview_filler,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.fast_forward,
        ),
        SettingSearchItem(
            R.string.sponsorblock_show_toast,
            R.string.sponsorblock,
            "settings/player/sponsorblock",
            R.drawable.notification,
        ),
        SettingSearchItem(
            R.string.vivimusic_canvas,
            R.string.player_and_audio,
            "settings/player/motionartwork",
            R.drawable.canvas_art,
            "motion art artwork canvas animated",
        ),
        SettingSearchItem(
            R.string.canvas_source_auto,
            R.string.vivimusic_canvas,
            "settings/player/motionartwork",
            R.drawable.dynamic,
            "motion art",
        ),
        SettingSearchItem(
            R.string.canvas_source_apple_music,
            R.string.vivimusic_canvas,
            "settings/player/motionartwork",
            R.drawable.apple_music_me,
            "motion art",
        ),
        SettingSearchItem(
            R.string.canvas_source_vivimusic,
            R.string.vivimusic_canvas,
            "settings/player/motionartwork",
            R.drawable.vivi_music_icon,
            "motion art",
        ),
        SettingSearchItem(
            R.string.canvas_source_tidal,
            R.string.vivimusic_canvas,
            "settings/player/motionartwork",
            R.drawable.canvas_art,
            "motion art",
        ),
        SettingSearchItem(
            R.string.canvas_load_only_wifi,
            R.string.vivimusic_canvas,
            "settings/player/motionartwork",
            R.drawable.wifi_proxy,
            "motion art",
        ),
        SettingSearchItem(
            R.string.enable_spotify_canvas,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.spotify_canvas,
        ),
        SettingSearchItem(
            R.string.crossfade,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.crossfade,
        ),
        SettingSearchItem(
            R.string.smart_crossfade,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.smart_crossfade,
        ),
        SettingSearchItem(
            R.string.transition_style,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.smart_crossfade,
        ),
        SettingSearchItem(
            R.string.crossfade_duration,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.timer,
        ),
        SettingSearchItem(
            R.string.crossfade_curve,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.fade_curve,
        ),
        SettingSearchItem(
            R.string.crossfade_gapless,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.gapless_tracks,
        ),
        SettingSearchItem(
            R.string.crossfade_manual_skip,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.crossfade_skip,
        ),
        SettingSearchItem(
            R.string.immersive_stereo,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.headphones,
        ),
        SettingSearchItem(
            R.string.immersive_stereo_width,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.sliders,
        ),
        SettingSearchItem(
            R.string.history_duration,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.history_timer,
        ),
        SettingSearchItem(
            R.string.skip_silence,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.skip_silence,
        ),
        SettingSearchItem(
            R.string.skip_silence_instant,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.instant_silence,
        ),
        SettingSearchItem(
            R.string.audio_normalization,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.volume_up,
        ),
        SettingSearchItem(
            R.string.audio_offload,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.audio_chip,
        ),
        SettingSearchItem(
            R.string.audio_track_playback_params,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.audio_speed,
        ),
        SettingSearchItem(
            R.string.google_cast,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.cast,
        ),
        SettingSearchItem(
            R.string.seek_seconds_addup,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.arrow_forward,
        ),
        SettingSearchItem(
            R.string.vivi_equalizer,
            R.string.player_and_audio,
            "settings/equalizer",
            R.drawable.viviequlizer,
            "eq bass",
        ),
        SettingSearchItem(
            R.string.persistent_queue,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.queue_music,
        ),
        SettingSearchItem(
            R.string.auto_load_more,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.playlist_add,
        ),
        SettingSearchItem(
            R.string.disable_load_more_when_repeat_all,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.repeat,
        ),
        SettingSearchItem(
            R.string.auto_download_on_like,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.download,
        ),
        SettingSearchItem(
            R.string.enable_similar_content,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.similar,
        ),
        SettingSearchItem(
            R.string.persistent_shuffle_title,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.shuffle,
        ),
        SettingSearchItem(
            R.string.smart_shuffle_title,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.ic_shuffle,
        ),
        SettingSearchItem(
            R.string.remember_shuffle_and_repeat,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.shuffle_repeat,
        ),
        SettingSearchItem(
            R.string.shuffle_playlist_first,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.playlist_shuffle,
        ),
        SettingSearchItem(
            R.string.prevent_duplicate_tracks_in_queue,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.unique_queue,
        ),
        SettingSearchItem(
            R.string.auto_skip_next_on_error,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.skip_error,
        ),
        SettingSearchItem(
            R.string.stop_music_on_task_clear,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.stop_on_close,
        ),
        SettingSearchItem(
            R.string.pause_music_when_media_is_muted,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.volume_off_pause,
        ),
        SettingSearchItem(
            R.string.resume_on_bluetooth_connect,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.bluetooth,
        ),
        SettingSearchItem(
            R.string.keep_screen_on_when_player_is_expanded,
            R.string.player_and_audio,
            "settings/player",
            R.drawable.screen_awake,
        ),

        // Listen Together
        SettingSearchItem(
            R.string.listen_together,
            null,
            "listen_together_from_topbar",
            R.drawable.group,
        ),
        SettingSearchItem(
            R.string.listen_together_username,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.account,
        ),
        SettingSearchItem(
            R.string.listen_together_server_url,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.cloud,
        ),
        SettingSearchItem(
            R.string.listen_together_blocked_users,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.blocked_person,
        ),
        SettingSearchItem(
            R.string.listen_together_auto_approval,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.done,
        ),
        SettingSearchItem(
            R.string.listen_together_sync_volume,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.volume_sync,
        ),
        SettingSearchItem(
            R.string.listen_together_smart_resync,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.automation_slow_connecttion,
        ),
        SettingSearchItem(
            R.string.listen_together_view_logs,
            R.string.listen_together,
            "settings/integrations/listen_together",
            R.drawable.terminal,
        ),

        // Content
        SettingSearchItem(R.string.content, null, "settings/content", R.drawable.library_music),
        SettingSearchItem(
            R.string.content_language,
            R.string.content,
            "settings/content",
            R.drawable.language,
        ),
        SettingSearchItem(
            R.string.content_country,
            R.string.content,
            "settings/content",
            R.drawable.location_on,
        ),
        SettingSearchItem(
            R.string.ai_block,
            R.string.content,
            "settings/content",
            R.drawable.block,
            "AiSList generated songs warning channels",
        ),
        SettingSearchItem(
            R.string.hide_explicit,
            R.string.content,
            "settings/content",
            R.drawable.explicit,
        ),
        SettingSearchItem(
            R.string.hide_video_songs,
            R.string.content,
            "settings/content",
            R.drawable.video_off,
        ),
        SettingSearchItem(
            R.string.hide_youtube_shorts,
            R.string.content,
            "settings/content",
            R.drawable.shorts_off,
        ),
        SettingSearchItem(
            R.string.blocked_music,
            R.string.content,
            "settings/content/blocked_music",
            R.drawable.block,
        ),
        SettingSearchItem(
            R.string.data_saver,
            R.string.content,
            "settings/content",
            R.drawable.energy_savings_leaf,
        ),
        SettingSearchItem(
            R.string.show_artist_description,
            R.string.content,
            "settings/content",
            R.drawable.artist_description,
        ),
        SettingSearchItem(
            R.string.show_artist_subscriber_count,
            R.string.content,
            "settings/content",
            R.drawable.subscribe,
        ),
        SettingSearchItem(
            R.string.show_artist_monthly_listeners,
            R.string.content,
            "settings/content",
            R.drawable.headphones,
        ),
        SettingSearchItem(
            R.string.show_artist_background_video,
            R.string.content,
            "settings/content",
            R.drawable.artist_video,
            "motion art",
        ),
        SettingSearchItem(
            R.string.show_album_canvas,
            R.string.content,
            "settings/content",
            R.drawable.slow_motion_video,
            "motion art",
        ),
        SettingSearchItem(
            R.string.app_language,
            R.string.content,
            "settings/content",
            R.drawable.app_language,
        ),
        SettingSearchItem(
            R.string.network_ip_version,
            R.string.content,
            "settings/content",
            R.drawable.network_node,
        ),
        SettingSearchItem(
            R.string.enable_proxy,
            R.string.content,
            "settings/content",
            R.drawable.wifi_proxy,
        ),
        SettingSearchItem(
            R.string.config_proxy,
            R.string.content,
            "settings/content",
            R.drawable.settings,
        ),
        SettingSearchItem(
            R.string.enable_lrclib,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_lrcred,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_lrccx,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_kugou,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_better_lyrics,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_better_lyrics_portato,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_spotify_lyrics,
            R.string.content,
            "settings/content",
            R.drawable.spotify,
        ),
        SettingSearchItem(
            R.string.enable_youlyplus,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_paxsenix,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_unison,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_bini_lyrics,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_genius_lyrics,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.enable_youtube_lyrics,
            R.string.content,
            "settings/content",
            R.drawable.lyrics,
        ),
        SettingSearchItem(
            R.string.lyrics_provider_priority,
            R.string.content,
            "settings/content",
            R.drawable.drag_handle,
        ),
        SettingSearchItem(
            R.string.lyrics_prioritize_sync_accuracy,
            R.string.content,
            "settings/content",
            R.drawable.lyrics_sync,
        ),
        SettingSearchItem(
            R.string.lyrics_romanization,
            R.string.content,
            "settings/content/romanization",
            R.drawable.romanize,
        ),
        SettingSearchItem(
            R.string.randomize_home_order,
            R.string.content,
            "settings/content",
            R.drawable.randomize_layout,
        ),
        SettingSearchItem(
            R.string.top_length,
            R.string.content,
            "settings/content",
            R.drawable.stats,
        ),
        SettingSearchItem(
            R.string.set_quick_picks,
            R.string.content,
            "settings/content",
            R.drawable.home_outlined,
        ),

        // AI Lyrics Translation
        SettingSearchItem(
            R.string.ai_lyrics_translation,
            null,
            "settings/ai",
            R.drawable.translate,
            "deepl openrouter gemini",
        ),
        SettingSearchItem(
            R.string.ai_provider,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.explore_outlined,
        ),
        SettingSearchItem(
            R.string.ai_base_url,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.link,
        ),
        SettingSearchItem(
            R.string.ai_deepl_formality,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.text_formality,
        ),
        SettingSearchItem(
            R.string.ai_api_key,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.key,
        ),
        SettingSearchItem(
            R.string.ai_model,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.discover_tune,
        ),
        SettingSearchItem(
            R.string.ai_translation_mode,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.translation_mode,
        ),
        SettingSearchItem(
            R.string.ai_target_language,
            R.string.ai_lyrics_translation,
            "settings/ai",
            R.drawable.language_target,
        ),

        // Privacy
        SettingSearchItem(R.string.privacy, null, "settings/privacy", R.drawable.security),
        SettingSearchItem(
            R.string.pause_listen_history,
            R.string.privacy,
            "settings/privacy",
            R.drawable.history_pause,
        ),
        SettingSearchItem(
            R.string.clear_listen_history,
            R.string.privacy,
            "settings/privacy",
            R.drawable.delete_history,
        ),
        SettingSearchItem(
            R.string.pause_search_history,
            R.string.privacy,
            "settings/privacy",
            R.drawable.search_off,
        ),
        SettingSearchItem(
            R.string.clear_search_history,
            R.string.privacy,
            "settings/privacy",
            R.drawable.search_clear,
        ),
        SettingSearchItem(
            R.string.disable_screenshot,
            R.string.privacy,
            "settings/privacy",
            R.drawable.screenshot,
        ),

        // Listening Summary & Storage
        SettingSearchItem(
            R.string.listening_summary,
            null,
            "settings/listening_summary",
            R.drawable.history,
        ),
        SettingSearchItem(R.string.storage, null, "settings/storage", R.drawable.storage, "cache"),
        SettingSearchItem(
            R.string.downloaded_songs,
            R.string.storage,
            "settings/storage",
            R.drawable.downloaded_music,
        ),
        SettingSearchItem(
            R.string.clear_all_downloads,
            R.string.storage,
            "settings/storage",
            R.drawable.clear_downloads,
        ),
        SettingSearchItem(
            R.string.max_song_cache_size,
            R.string.storage,
            "settings/storage",
            R.drawable.audio_cache,
        ),
        SettingSearchItem(
            R.string.clear_song_cache,
            R.string.storage,
            "settings/storage",
            R.drawable.clear_audio_cache,
        ),
        SettingSearchItem(
            R.string.max_spotify_canvas_cache_size,
            R.string.storage,
            "settings/storage",
            R.drawable.canvas_cache,
        ),
        SettingSearchItem(
            R.string.clear_spotify_canvas_cache,
            R.string.storage,
            "settings/storage",
            R.drawable.clear_canvas_cache,
        ),
        SettingSearchItem(
            R.string.max_motion_artwork_cache_size,
            R.string.storage,
            "settings/storage",
            R.drawable.motion_cache,
            "motion art",
        ),
        SettingSearchItem(
            R.string.clear_motion_artwork_cache,
            R.string.storage,
            "settings/storage",
            R.drawable.clear_motion_cache,
            "motion art",
        ),
        SettingSearchItem(
            R.string.max_image_cache_size,
            R.string.storage,
            "settings/storage",
            R.drawable.image_cache,
        ),
        SettingSearchItem(
            R.string.clear_image_cache,
            R.string.storage,
            "settings/storage",
            R.drawable.clear_image_cache,
        ),

        // Backup & About
        SettingSearchItem(
            R.string.backup_restore,
            null,
            "settings/backup_restore",
            R.drawable.restore,
        ),
        SettingSearchItem(
            R.string.autobackup_settings,
            R.string.backup_restore,
            "settings/backup_restore/autobackup",
            R.drawable.database_upload,
        ),
        SettingSearchItem(
            R.string.weekly_backup,
            R.string.autobackup_settings,
            "settings/backup_restore/autobackup",
            R.drawable.calendar_today,
        ),
        SettingSearchItem(
            R.string.backup_before_update,
            R.string.autobackup_settings,
            "settings/backup_restore/autobackup",
            R.drawable.backup,
        ),
        SettingSearchItem(
            R.string.action_backup,
            R.string.backup_restore,
            "settings/backup_restore",
            R.drawable.backup,
        ),
        SettingSearchItem(
            R.string.action_restore,
            R.string.backup_restore,
            "settings/backup_restore",
            R.drawable.restore,
        ),
        SettingSearchItem(
            R.string.import_online,
            R.string.backup_restore,
            "settings/backup_restore",
            R.drawable.playlist_import_online,
            "spotify",
        ),
        SettingSearchItem(
            R.string.import_csv,
            R.string.backup_restore,
            "settings/backup_restore",
            R.drawable.playlist_import_csv,
        ),
        SettingSearchItem(R.string.about, null, "settings/about", R.drawable.info),
        SettingSearchItem(
            R.string.installed_date_title,
            R.string.about,
            "settings/about",
            R.drawable.calendar_today,
        ),
        SettingSearchItem(
            R.string.version_code,
            R.string.about,
            "settings/about",
            R.drawable.label,
        ),
        SettingSearchItem(
            R.string.relaunch_setup_wizard,
            R.string.about,
            "settings/about",
            R.drawable.replay,
        ),
        SettingSearchItem(
            R.string.view_source_code,
            R.string.about,
            "settings/about",
            R.drawable.github,
        ),
        SettingSearchItem(
            R.string.fork_about_report_issue,
            R.string.about,
            "settings/about",
            R.drawable.bug_report,
        ),
        SettingSearchItem(
            R.string.license,
            R.string.about,
            "settings/about",
            R.drawable.license_vivi,
        ),
        SettingSearchItem(
            R.string.fork_about_font_license,
            R.string.about,
            "settings/about",
            R.drawable.font_license,
        ),
    )
