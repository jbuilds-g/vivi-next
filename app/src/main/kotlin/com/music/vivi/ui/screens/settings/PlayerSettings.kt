/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.music.spotify.Spotify
import com.music.vivi.BuildConfig
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.AnalyzeOnMeteredKey
import com.music.vivi.constants.AudioNormalizationKey
import com.music.vivi.constants.AudioOffload
import com.music.vivi.constants.AudioQuality
import com.music.vivi.constants.AudioQualityKey
import com.music.vivi.constants.AudioTrackPlaybackParamsKey
import com.music.vivi.constants.AutoDownloadOnLikeKey
import com.music.vivi.constants.AutoLoadMoreKey
import com.music.vivi.constants.AutoSkipNextOnErrorKey
import com.music.vivi.constants.CanvasThumbnailAnimationKey
import com.music.vivi.constants.CrossfadeCurve
import com.music.vivi.constants.CrossfadeCurveKey
import com.music.vivi.constants.CrossfadeDurationKey
import com.music.vivi.constants.CrossfadeEnabledKey
import com.music.vivi.constants.CrossfadeGaplessKey
import com.music.vivi.constants.CrossfadeManualSkipKey
import com.music.vivi.constants.DefaultUseNewPlayerDesign
import com.music.vivi.constants.DisableLoadMoreWhenRepeatAllKey
import com.music.vivi.constants.EnableGoogleCastKey
import com.music.vivi.constants.EnableSaavnStreamingKey
import com.music.vivi.constants.EnableSponsorBlockKey
import com.music.vivi.constants.HistoryDuration
import com.music.vivi.constants.ImmersiveStereoIntensityKey
import com.music.vivi.constants.ImmersiveStereoKey
import com.music.vivi.constants.KeepScreenOn
import com.music.vivi.constants.MotionartworkSource
import com.music.vivi.constants.MotionartworkSourceKey
import com.music.vivi.constants.PauseOnMute
import com.music.vivi.constants.PersistentQueueKey
import com.music.vivi.constants.PersistentShuffleAcrossQueuesKey
import com.music.vivi.constants.PreventDuplicateTracksInQueueKey
import com.music.vivi.constants.RememberShuffleAndRepeatKey
import com.music.vivi.constants.ResumeOnBluetoothConnectKey
import com.music.vivi.constants.SaavnAudioQuality
import com.music.vivi.constants.SaavnAudioQualityKey
import com.music.vivi.constants.SeekExtraSeconds
import com.music.vivi.constants.ShufflePlaylistFirstKey
import com.music.vivi.constants.SimilarContent
import com.music.vivi.constants.SkipSilenceInstantKey
import com.music.vivi.constants.SkipSilenceKey
import com.music.vivi.constants.SmartCrossfadeKey
import com.music.vivi.constants.SmartShuffleKey
import com.music.vivi.constants.SpotifyCanvasEnabledKey
import com.music.vivi.constants.StopMusicOnTaskClearKey
import com.music.vivi.constants.TransitionMode
import com.music.vivi.constants.TransitionModeKey
import com.music.vivi.constants.TransitionStyle
import com.music.vivi.constants.TransitionStyleKey
import com.music.vivi.constants.UseNewPlayerDesignKey
import com.music.vivi.playback.CrossfadeMath
import com.music.vivi.playback.analysis.TrackAnalysisStore
import com.music.vivi.ui.component.ActionPromptDialog
import com.music.vivi.ui.component.CrossfadeCurvePreview
import com.music.vivi.ui.component.EnumDialog
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.component.ModernSwitch
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.utils.rememberEnumPreference
import com.music.vivi.utils.rememberPreference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val (audioQuality, onAudioQualityChange) =
        rememberEnumPreference(
            AudioQualityKey,
            defaultValue = AudioQuality.AUTO,
        )
    val (crossfadeEnabled, onCrossfadeEnabledChange) =
        rememberPreference(
            CrossfadeEnabledKey,
            defaultValue = false,
        )
    val (savedCrossfadeDuration, onCrossfadeDurationChange) =
        rememberPreference(
            CrossfadeDurationKey,
            defaultValue = 6f,
        )
    val crossfadeDuration = CrossfadeMath.durationSeconds(savedCrossfadeDuration)
    val (crossfadeCurve, onCrossfadeCurveChange) =
        rememberEnumPreference(
            CrossfadeCurveKey,
            defaultValue = CrossfadeCurve.EASE_OUT_QUAD,
        )
    val (smart, setSmart) = rememberPreference(SmartCrossfadeKey, defaultValue = false)
    val (transitionMode, onTransitionModeChange) =
        rememberEnumPreference(
            TransitionModeKey,
            defaultValue = if (smart) TransitionMode.SMART else TransitionMode.STANDARD,
        )
    val (transitionStyle, onTransitionStyleChange) =
        rememberEnumPreference(
            TransitionStyleKey,
            defaultValue = TransitionStyle.AUTO,
        )
    val (analyzeOnMetered, onAnalyzeOnMeteredChange) =
        rememberPreference(AnalyzeOnMeteredKey, defaultValue = false)
    val settingsContext = LocalContext.current
    var analysisStats by remember { mutableStateOf(TrackAnalysisStore.cacheStats(settingsContext)) }
    val (crossfadeGapless, onCrossfadeGaplessChange) =
        rememberPreference(
            CrossfadeGaplessKey,
            defaultValue = true,
        )
    val (crossfadeManualSkip, onCrossfadeManualSkipChange) =
        rememberPreference(
            CrossfadeManualSkipKey,
            defaultValue = false,
        )
    val (persistentQueue, onPersistentQueueChange) =
        rememberPreference(
            PersistentQueueKey,
            defaultValue = true,
        )
    val (skipSilence, onSkipSilenceChange) =
        rememberPreference(
            SkipSilenceKey,
            defaultValue = false,
        )
    val (skipSilenceInstant, onSkipSilenceInstantChange) =
        rememberPreference(
            SkipSilenceInstantKey,
            defaultValue = false,
        )
    val (audioNormalization, onAudioNormalizationChange) =
        rememberPreference(
            AudioNormalizationKey,
            defaultValue = true,
        )

    val (audioOffload, onAudioOffloadChange) =
        rememberPreference(
            key = AudioOffload,
            defaultValue = false,
        )

    val (immersiveStereo, onImmersiveStereoChange) =
        rememberPreference(
            key = ImmersiveStereoKey,
            defaultValue = false,
        )
    val (immersiveStereoIntensity, onImmersiveStereoIntensityChange) =
        rememberPreference(
            key = ImmersiveStereoIntensityKey,
            defaultValue = 0.35f,
        )

    val (audioTrackPlaybackParams, onAudioTrackPlaybackParamsChange) =
        rememberPreference(
            key = AudioTrackPlaybackParamsKey,
            defaultValue = true,
        )

    val (enableGoogleCast, onEnableGoogleCastChange) =
        rememberPreference(
            key = EnableGoogleCastKey,
            defaultValue = true,
        )

    val (seekExtraSeconds, onSeekExtraSeconds) =
        rememberPreference(
            SeekExtraSeconds,
            defaultValue = false,
        )

    val (autoLoadMore, onAutoLoadMoreChange) =
        rememberPreference(
            AutoLoadMoreKey,
            defaultValue = true,
        )
    val (disableLoadMoreWhenRepeatAll, onDisableLoadMoreWhenRepeatAllChange) =
        rememberPreference(
            DisableLoadMoreWhenRepeatAllKey,
            defaultValue = false,
        )
    val (autoDownloadOnLike, onAutoDownloadOnLikeChange) =
        rememberPreference(
            AutoDownloadOnLikeKey,
            defaultValue = false,
        )
    val (similarContentEnabled, similarContentEnabledChange) =
        rememberPreference(
            key = SimilarContent,
            defaultValue = true,
        )
    val (autoSkipNextOnError, onAutoSkipNextOnErrorChange) =
        rememberPreference(
            AutoSkipNextOnErrorKey,
            defaultValue = false,
        )
    val (persistentShuffleAcrossQueues, onPersistentShuffleAcrossQueuesChange) =
        rememberPreference(
            PersistentShuffleAcrossQueuesKey,
            defaultValue = false,
        )
    val (rememberShuffleAndRepeat, onRememberShuffleAndRepeatChange) =
        rememberPreference(
            RememberShuffleAndRepeatKey,
            defaultValue = true,
        )
    val (smartShuffle, setSmartShuffle) = rememberPreference(SmartShuffleKey, false)
    val (shufflePlaylistFirst, onShufflePlaylistFirstChange) =
        rememberPreference(
            ShufflePlaylistFirstKey,
            defaultValue = false,
        )
    val (preventDuplicateTracksInQueue, onPreventDuplicateTracksInQueueChange) =
        rememberPreference(
            PreventDuplicateTracksInQueueKey,
            defaultValue = false,
        )
    val (stopMusicOnTaskClear, onStopMusicOnTaskClearChange) =
        rememberPreference(
            StopMusicOnTaskClearKey,
            defaultValue = false,
        )
    val (pauseOnMute, onPauseOnMuteChange) =
        rememberPreference(
            PauseOnMute,
            defaultValue = false,
        )
    val (resumeOnBluetoothConnect, onResumeOnBluetoothConnectChange) =
        rememberPreference(
            ResumeOnBluetoothConnectKey,
            defaultValue = false,
        )
    val (keepScreenOn, onKeepScreenOnChange) =
        rememberPreference(
            KeepScreenOn,
            defaultValue = false,
        )
    val (historyDuration, onHistoryDurationChange) =
        rememberPreference(
            HistoryDuration,
            defaultValue = 30f,
        )
    val (saavnEnabled, _) =
        rememberPreference(
            EnableSaavnStreamingKey,
            defaultValue = false,
        )
    val (saavnQuality, _) =
        rememberEnumPreference(
            SaavnAudioQualityKey,
            defaultValue = SaavnAudioQuality.QUALITY_320,
        )
    val (sponsorBlockEnabled, _) =
        rememberPreference(
            EnableSponsorBlockKey,
            defaultValue = false,
        )
    val (canvasThumbnailAnimation, onCanvasThumbnailAnimationChange) =
        rememberPreference(
            CanvasThumbnailAnimationKey,
            defaultValue = true,
        )
    val (canvasSource) =
        rememberEnumPreference(
            MotionartworkSourceKey,
            defaultValue = MotionartworkSource.AUTO,
        )
    val (spotifyCanvasEnabled, onSpotifyCanvasEnabledChange) =
        rememberPreference(
            SpotifyCanvasEnabledKey,
            defaultValue = false,
        )
    val (useNewPlayerDesign) = rememberPreference(UseNewPlayerDesignKey, DefaultUseNewPlayerDesign)
    val isSpotifyLoggedIn = Spotify.accessToken != null

    // Auto-disable if user logs out of Spotify
    LaunchedEffect(isSpotifyLoggedIn) {
        if (!isSpotifyLoggedIn && spotifyCanvasEnabled) {
            onSpotifyCanvasEnabledChange(false)
        }
    }

    var showAudioQualityDialog by remember {
        mutableStateOf(false)
    }

    if (showAudioQualityDialog) {
        EnumDialog(
            onDismiss = { showAudioQualityDialog = false },
            onSelect = {
                onAudioQualityChange(it)
                showAudioQualityDialog = false
            },
            title = stringResource(R.string.audio_quality),
            current = audioQuality,
            values = AudioQuality.values().toList(),
            valueText = {
                when (it) {
                    AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                    AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                    AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                }
            },
            valueDescription = {
                when (it) {
                    AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto_desc)
                    AudioQuality.HIGH -> stringResource(R.string.audio_quality_high_desc)
                    AudioQuality.LOW -> stringResource(R.string.audio_quality_low_desc)
                }
            },
        )
    }

    Column(
        Modifier.verticalScroll(rememberScrollState())
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                ),
            )
            .padding(horizontal = 16.dp),
    ) {
        var showCrossfadeBetaDialog by remember { mutableStateOf(false) }
        var showCrossfadeCurveDialog by remember { mutableStateOf(false) }
        var showTransitionModeDialog by remember { mutableStateOf(false) }
        var showTransitionStyleDialog by remember { mutableStateOf(false) }

        if (showTransitionModeDialog) {
            EnumDialog(
                onDismiss = { showTransitionModeDialog = false },
                onSelect = { selected ->
                    onTransitionModeChange(selected)
                    setSmart(selected == TransitionMode.SMART)
                    showTransitionModeDialog = false
                },
                title = stringResource(R.string.transition_mode),
                current = transitionMode,
                values = TransitionMode.entries,
                valueText = {
                    when (it) {
                        TransitionMode.STANDARD -> stringResource(R.string.transition_mode_standard)
                        TransitionMode.SMART -> stringResource(R.string.smart_crossfade)
                        TransitionMode.ADAPTIVE -> stringResource(R.string.transition_mode_adaptive)
                        TransitionMode.AUTOMIX -> stringResource(R.string.transition_mode_automix)
                    }
                },
                valueDescription = {
                    when (it) {
                        TransitionMode.STANDARD ->
                            stringResource(R.string.transition_mode_standard_desc)
                        TransitionMode.SMART -> stringResource(R.string.transition_mode_smart_desc)
                        TransitionMode.ADAPTIVE ->
                            stringResource(R.string.transition_mode_adaptive_desc)
                        TransitionMode.AUTOMIX ->
                            stringResource(R.string.transition_mode_automix_desc)
                    }
                },
            )
        }

        if (showTransitionStyleDialog) {
            EnumDialog(
                onDismiss = { showTransitionStyleDialog = false },
                onSelect = {
                    onTransitionStyleChange(it)
                    showTransitionStyleDialog = false
                },
                title = stringResource(R.string.transition_style),
                current = transitionStyle,
                values = TransitionStyle.entries,
                valueText = {
                    when (it) {
                        TransitionStyle.AUTO -> stringResource(R.string.transition_style_auto)
                        TransitionStyle.BLEND -> stringResource(R.string.transition_style_blend)
                        TransitionStyle.CUT -> stringResource(R.string.transition_style_cut)
                    }
                },
                valueDescription = {
                    when (it) {
                        TransitionStyle.AUTO ->
                            stringResource(R.string.transition_style_auto_desc)
                        TransitionStyle.BLEND ->
                            stringResource(R.string.transition_style_blend_desc)
                        TransitionStyle.CUT -> stringResource(R.string.transition_style_cut_desc)
                    }
                },
            )
        }

        if (showCrossfadeCurveDialog) {
            EnumDialog(
                onDismiss = { showCrossfadeCurveDialog = false },
                onSelect = {
                    onCrossfadeCurveChange(it)
                    showCrossfadeCurveDialog = false
                },
                title = stringResource(R.string.crossfade_curve),
                current = crossfadeCurve,
                values = CrossfadeCurve.entries,
                valueText = {
                    when (it) {
                        CrossfadeCurve.EQUAL_POWER ->
                            stringResource(R.string.crossfade_curve_entry_equal_power)
                        CrossfadeCurve.EASE_OUT_QUAD ->
                            stringResource(R.string.crossfade_curve_entry_ease_out_quad)
                        CrossfadeCurve.EASE_OUT_CUBIC ->
                            stringResource(R.string.crossfade_curve_entry_ease_out_cubic)
                        CrossfadeCurve.SMOOTHSTEP ->
                            stringResource(R.string.crossfade_curve_entry_smoothstep)
                    }
                },
                valueDescription = {
                    when (it) {
                        CrossfadeCurve.EQUAL_POWER ->
                            stringResource(R.string.crossfade_curve_equal_power_desc)
                        CrossfadeCurve.EASE_OUT_QUAD ->
                            stringResource(R.string.crossfade_curve_ease_out_quad_desc)
                        CrossfadeCurve.EASE_OUT_CUBIC ->
                            stringResource(R.string.crossfade_curve_ease_out_cubic_desc)
                        CrossfadeCurve.SMOOTHSTEP ->
                            stringResource(R.string.crossfade_curve_smoothstep_desc)
                    }
                },
            )
        }

        if (showCrossfadeBetaDialog) {
            ActionPromptDialog(
                onDismiss = { showCrossfadeBetaDialog = false },
                title = stringResource(R.string.crossfade_beta_title),
                onCancel = { showCrossfadeBetaDialog = false },
                onConfirm = {
                    showCrossfadeBetaDialog = false
                    onCrossfadeEnabledChange(true)
                },
                content = {
                    Text(stringResource(R.string.crossfade_beta_message))
                },
            )
        }

        Spacer(
            Modifier.windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(
                    WindowInsetsSides.Top,
                ),
            ),
        )

        ExpressiveSettingGroup(
            title = stringResource(R.string.player),
            items =
                buildList {
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.high_quality),
                            title = { Text(stringResource(R.string.audio_quality)) },
                            searchKey = R.string.audio_quality,
                            description = {
                                Text(
                                    when (audioQuality) {
                                        AudioQuality.AUTO ->
                                            stringResource(R.string.audio_quality_auto)
                                        AudioQuality.HIGH ->
                                            "${stringResource(R.string.audio_quality_high)} (${stringResource(R.string.audio_quality_high_desc)})"
                                        AudioQuality.LOW ->
                                            stringResource(R.string.audio_quality_low)
                                    },
                                )
                            },
                            onClick = { showAudioQualityDialog = true },
                        ),
                    )
                    // JioSaavn settings navigation
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.music_note),
                            title = { Text(stringResource(R.string.jiosaavn_settings)) },
                            searchKey = R.string.jiosaavn_settings,
                            description = {
                                Text(
                                    if (saavnEnabled) {
                                        saavnQuality.toLabel()
                                    } else {
                                        stringResource(R.string.jiosaavn_streaming_disabled)
                                    },
                                )
                            },
                            onClick = { navController.navigate("settings/player/jio") },
                        ),
                    )
                    // SponsorBlock settings navigation
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.sponsor_skip),
                            title = { Text(stringResource(R.string.sponsorblock)) },
                            searchKey = R.string.sponsorblock,
                            description = {
                                val status =
                                    if (sponsorBlockEnabled) {
                                        stringResource(R.string.enabled)
                                    } else {
                                        stringResource(R.string.disabled)
                                    }
                                Text("$status • ${stringResource(R.string.sponsorblock_desc)}")
                            },
                            onClick = { navController.navigate("settings/player/sponsorblock") },
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.canvas_art),
                            title = { Text(stringResource(R.string.vivimusic_canvas)) },
                            searchKey = R.string.vivimusic_canvas,
                            description = {
                                val summary =
                                    if (!canvasThumbnailAnimation) {
                                        stringResource(R.string.disable)
                                    } else {
                                        when (canvasSource) {
                                            MotionartworkSource.AUTO ->
                                                stringResource(R.string.canvas_source_auto)
                                            MotionartworkSource.APPLE_MUSIC ->
                                                stringResource(R.string.canvas_source_apple_music)
                                            MotionartworkSource.VIVIMUSIC ->
                                                stringResource(R.string.canvas_source_vivimusic)
                                            MotionartworkSource.TIDAL ->
                                                stringResource(R.string.canvas_source_tidal)
                                        }
                                    }
                                Text(summary)
                            },
                            onClick = { navController.navigate("settings/player/motionartwork") },
                        ),
                    )
                    val canUseSpotifyCanvas = useNewPlayerDesign && isSpotifyLoggedIn
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.spotify_canvas),
                            title = { Text(stringResource(R.string.enable_spotify_canvas)) },
                            searchKey = R.string.enable_spotify_canvas,
                            description = {
                                Text(stringResource(R.string.enable_spotify_canvas_desc))
                            },
                            enabled = canUseSpotifyCanvas,
                            trailingContent = {
                                ModernSwitch(
                                    checked = spotifyCanvasEnabled,
                                    onCheckedChange = {
                                        if (canUseSpotifyCanvas) onSpotifyCanvasEnabledChange(it)
                                    },
                                    enabled = canUseSpotifyCanvas,
                                )
                            },
                            onClick =
                                if (canUseSpotifyCanvas) {
                                    { onSpotifyCanvasEnabledChange(!spotifyCanvasEnabled) }
                                } else null,
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.history_timer),
                            title = { Text(stringResource(R.string.history_duration)) },
                            searchKey = R.string.history_duration,
                            description = {
                                Column {
                                    Text(historyDuration.roundToInt().toString())
                                    Slider(
                                        value = historyDuration,
                                        onValueChange = onHistoryDurationChange,
                                        valueRange = 1f..100f,
                                    )
                                }
                            },
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.volume_up),
                            title = { Text(stringResource(R.string.audio_normalization)) },
                            searchKey = R.string.audio_normalization,
                            trailingContent = {
                                ModernSwitch(
                                    checked = audioNormalization,
                                    onCheckedChange = onAudioNormalizationChange,
                                )
                            },
                            onClick = { onAudioNormalizationChange(!audioNormalization) },
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.headphones),
                            title = { Text(stringResource(R.string.immersive_stereo)) },
                            searchKey = R.string.immersive_stereo,
                            // Static description: what it does and its limits, shown
                            // before toggling rather than changing with the switch.
                            description = {
                                Text(stringResource(R.string.immersive_stereo_desc))
                            },
                            trailingContent = {
                                ModernSwitch(
                                    checked = immersiveStereo,
                                    onCheckedChange = onImmersiveStereoChange,
                                )
                            },
                            onClick = { onImmersiveStereoChange(!immersiveStereo) },
                        ),
                    )
                    // Width slider lives in its own row under the toggle.
                    if (immersiveStereo) {
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.sliders),
                                title = { Text(stringResource(R.string.immersive_stereo_width)) },
                                searchKey = R.string.immersive_stereo_width,
                                description = {
                                    Column {
                                        Text(
                                            stringResource(
                                                R.string.immersive_stereo_width_desc,
                                            ),
                                        )
                                        Text(
                                            stringResource(
                                                R.string.immersive_stereo_intensity,
                                                (immersiveStereoIntensity * 100).roundToInt(),
                                            ),
                                        )
                                        Slider(
                                            value = immersiveStereoIntensity,
                                            onValueChange = onImmersiveStereoIntensityChange,
                                            valueRange = 0f..1f,
                                        )
                                    }
                                },
                            ),
                        )
                    }
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.audio_chip),
                            title = { Text(stringResource(R.string.audio_offload)) },
                            searchKey = R.string.audio_offload,
                            enabled = !crossfadeEnabled && !immersiveStereo,
                            description = {
                                Text(
                                    when {
                                        crossfadeEnabled ->
                                            stringResource(
                                                R.string.audio_offload_disabled_by_crossfade,
                                            )
                                        immersiveStereo ->
                                            stringResource(
                                                R.string.audio_offload_disabled_by_immersive,
                                            )
                                        else -> stringResource(R.string.audio_offload_description)
                                    },
                                )
                            },
                            trailingContent = {
                                ModernSwitch(
                                    checked =
                                        if (crossfadeEnabled || immersiveStereo) false
                                        else audioOffload,
                                    onCheckedChange = onAudioOffloadChange,
                                    enabled = !crossfadeEnabled && !immersiveStereo,
                                )
                            },
                            onClick = {
                                if (!crossfadeEnabled && !immersiveStereo)
                                    onAudioOffloadChange(!audioOffload)
                            },
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.audio_speed),
                            title = { Text(stringResource(R.string.audio_track_playback_params)) },
                            searchKey = R.string.audio_track_playback_params,
                            description = {
                                Text(
                                    stringResource(
                                        R.string.audio_track_playback_params_description,
                                    ),
                                )
                            },
                            trailingContent = {
                                ModernSwitch(
                                    checked = audioTrackPlaybackParams,
                                    onCheckedChange = onAudioTrackPlaybackParamsChange,
                                )
                            },
                            onClick = {
                                onAudioTrackPlaybackParamsChange(!audioTrackPlaybackParams)
                            },
                        ),
                    )
                    // Only show Cast setting in GMS builds (not in F-Droid/FOSS)
                    if (BuildConfig.CAST_AVAILABLE) {
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.cast),
                                title = { Text(stringResource(R.string.google_cast)) },
                                searchKey = R.string.google_cast,
                                description = {
                                    Text(stringResource(R.string.google_cast_description))
                                },
                                trailingContent = {
                                    ModernSwitch(
                                        checked = enableGoogleCast,
                                        onCheckedChange = onEnableGoogleCastChange,
                                    )
                                },
                                onClick = { onEnableGoogleCastChange(!enableGoogleCast) },
                            ),
                        )
                    }
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.arrow_forward),
                            title = { Text(stringResource(R.string.seek_seconds_addup)) },
                            searchKey = R.string.seek_seconds_addup,
                            description = {
                                Text(stringResource(R.string.seek_seconds_addup_description))
                            },
                            trailingContent = {
                                ModernSwitch(
                                    checked = seekExtraSeconds,
                                    onCheckedChange = onSeekExtraSeconds,
                                )
                            },
                            onClick = { onSeekExtraSeconds(!seekExtraSeconds) },
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.viviequlizer),
                            title = { Text(stringResource(R.string.vivi_equalizer)) },
                            searchKey = R.string.vivi_equalizer,
                            description = { Text(stringResource(R.string.vivi_equalizer_desc)) },
                            onClick = { navController.navigate("settings/equalizer") },
                        ),
                    )
                },
        )

        Spacer(modifier = Modifier.height(27.dp))

        ExpressiveSettingGroup(
            title = stringResource(R.string.crossfade_and_transitions),
            items =
                buildList {
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.crossfade),
                            title = { Text(stringResource(R.string.crossfade)) },
                            searchKey = R.string.crossfade,
                            description = { Text(stringResource(R.string.crossfade_desc)) },
                            showBadge = true,
                            trailingContent = {
                                ModernSwitch(
                                    checked = crossfadeEnabled,
                                    onCheckedChange = {
                                        if (!crossfadeEnabled) {
                                            showCrossfadeBetaDialog = true
                                        } else {
                                            onCrossfadeEnabledChange(false)
                                        }
                                    },
                                )
                            },
                            onClick = {
                                if (!crossfadeEnabled) {
                                    showCrossfadeBetaDialog = true
                                } else {
                                    onCrossfadeEnabledChange(false)
                                }
                            },
                        ),
                    )
                    if (crossfadeEnabled) {
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.smart_crossfade),
                                title = { Text(stringResource(R.string.transition_mode)) },
                                searchKey = R.string.transition_mode,
                                description = {
                                    Text(
                                        when (transitionMode) {
                                            TransitionMode.STANDARD ->
                                                stringResource(R.string.transition_mode_standard)
                                            TransitionMode.SMART ->
                                                stringResource(R.string.smart_crossfade)
                                            TransitionMode.ADAPTIVE ->
                                                stringResource(R.string.transition_mode_adaptive)
                                            TransitionMode.AUTOMIX ->
                                                stringResource(R.string.transition_mode_automix)
                                        },
                                    )
                                },
                                onClick = { showTransitionModeDialog = true },
                            ),
                        )
                        // Transition style only applies under Automix.
                        if (transitionMode == TransitionMode.AUTOMIX) {
                            add(
                                Material3SettingsItem(
                                    icon = painterResource(R.drawable.crossfade),
                                    title = { Text(stringResource(R.string.transition_style)) },
                                    searchKey = R.string.transition_style,
                                    description = {
                                        Text(
                                            when (transitionStyle) {
                                                TransitionStyle.AUTO ->
                                                    stringResource(R.string.transition_style_auto)
                                                TransitionStyle.BLEND ->
                                                    stringResource(R.string.transition_style_blend)
                                                TransitionStyle.CUT ->
                                                    stringResource(R.string.transition_style_cut)
                                            },
                                        )
                                    },
                                    onClick = { showTransitionStyleDialog = true },
                                ),
                            )
                        }
                        // A cut has no overlap, so duration and curve do not apply.
                        if (
                            !(
                                transitionMode == TransitionMode.AUTOMIX &&
                                    transitionStyle == TransitionStyle.CUT
                            )
                        ) {
                            add(
                                Material3SettingsItem(
                                    icon = painterResource(R.drawable.timer),
                                    title = { Text(stringResource(R.string.crossfade_duration)) },
                                    searchKey = R.string.crossfade_duration,
                                    description = {
                                        Column {
                                            Text(
                                                pluralStringResource(
                                                    R.plurals.seconds,
                                                    crossfadeDuration,
                                                    crossfadeDuration,
                                                ),
                                            )
                                            Slider(
                                                value = crossfadeDuration.toFloat(),
                                                onValueChange = {
                                                    onCrossfadeDurationChange(it.roundToInt().toFloat())
                                                },
                                                valueRange = 1f..15f,
                                                steps = 13,
                                            )
                                        }
                                    },
                                ),
                            )
                            add(
                                Material3SettingsItem(
                                    icon = painterResource(R.drawable.crossfade),
                                    title = { Text(stringResource(R.string.crossfade_curve)) },
                                    searchKey = R.string.crossfade_curve,
                                    description = {
                                        Column {
                                            Text(
                                                when (crossfadeCurve) {
                                                    CrossfadeCurve.EQUAL_POWER ->
                                                        stringResource(
                                                            R.string.crossfade_curve_entry_equal_power,
                                                        )
                                                    CrossfadeCurve.EASE_OUT_QUAD ->
                                                        stringResource(
                                                            R.string
                                                                .crossfade_curve_entry_ease_out_quad,
                                                        )
                                                    CrossfadeCurve.EASE_OUT_CUBIC ->
                                                        stringResource(
                                                            R.string
                                                                .crossfade_curve_entry_ease_out_cubic,
                                                        )
                                                    CrossfadeCurve.SMOOTHSTEP ->
                                                        stringResource(
                                                            R.string.crossfade_curve_entry_smoothstep,
                                                        )
                                                },
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            CrossfadeCurvePreview(
                                                curve = crossfadeCurve,
                                                durationSeconds = crossfadeDuration.toFloat(),
                                            )
                                        }
                                    },
                                    onClick = { showCrossfadeCurveDialog = true },
                                ),
                            )
                        }
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.album),
                                title = { Text(stringResource(R.string.crossfade_gapless)) },
                                searchKey = R.string.crossfade_gapless,
                                description = {
                                    Text(stringResource(R.string.crossfade_gapless_desc))
                                },
                                trailingContent = {
                                    ModernSwitch(
                                        checked = crossfadeGapless,
                                        onCheckedChange = onCrossfadeGaplessChange,
                                    )
                                },
                                onClick = { onCrossfadeGaplessChange(!crossfadeGapless) },
                            ),
                        )
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.crossfade_skip),
                                title = { Text(stringResource(R.string.crossfade_manual_skip)) },
                                searchKey = R.string.crossfade_manual_skip,
                                description = {
                                    Text(stringResource(R.string.crossfade_manual_skip_desc))
                                },
                                trailingContent = {
                                    ModernSwitch(
                                        checked = crossfadeManualSkip,
                                        onCheckedChange = onCrossfadeManualSkipChange,
                                    )
                                },
                                onClick = { onCrossfadeManualSkipChange(!crossfadeManualSkip) },
                            ),
                        )
                        if (
                            transitionMode == TransitionMode.ADAPTIVE ||
                                transitionMode == TransitionMode.AUTOMIX
                        ) {
                            add(
                                Material3SettingsItem(
                                    icon = painterResource(R.drawable.network_node),
                                    title = { Text(stringResource(R.string.analyze_on_metered)) },
                                    searchKey = R.string.analyze_on_metered,
                                    description = {
                                        Text(stringResource(R.string.analyze_on_metered_desc))
                                    },
                                    trailingContent = {
                                        ModernSwitch(
                                            checked = analyzeOnMetered,
                                            onCheckedChange = onAnalyzeOnMeteredChange,
                                        )
                                    },
                                    onClick = { onAnalyzeOnMeteredChange(!analyzeOnMetered) },
                                ),
                            )
                        }
                        add(
                            Material3SettingsItem(
                                icon = painterResource(R.drawable.clear_audio_cache),
                                title = { Text(stringResource(R.string.clear_analysis_cache)) },
                                searchKey = R.string.clear_analysis_cache,
                                description = {
                                    val kb = (analysisStats.bytes + 1023L) / 1024L
                                    Text(
                                        stringResource(
                                            R.string.clear_analysis_cache_desc,
                                            analysisStats.count,
                                            kb,
                                        ),
                                    )
                                },
                                onClick = {
                                    TrackAnalysisStore.clearAll(settingsContext)
                                    analysisStats = TrackAnalysisStore.cacheStats(settingsContext)
                                },
                            ),
                        )
                    }
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.skip_silence),
                            title = { Text(stringResource(R.string.skip_silence)) },
                            searchKey = R.string.skip_silence,
                            description = { Text(stringResource(R.string.skip_silence_desc)) },
                            trailingContent = {
                                ModernSwitch(
                                    checked = skipSilence,
                                    onCheckedChange = onSkipSilenceChange,
                                )
                            },
                            onClick = { onSkipSilenceChange(!skipSilence) },
                        ),
                    )
                    add(
                        Material3SettingsItem(
                            icon = painterResource(R.drawable.instant_silence),
                            title = { Text(stringResource(R.string.skip_silence_instant)) },
                            searchKey = R.string.skip_silence_instant,
                            enabled = skipSilence,
                            description = {
                                Text(stringResource(R.string.skip_silence_instant_desc))
                            },
                            trailingContent = {
                                ModernSwitch(
                                    checked = skipSilenceInstant,
                                    onCheckedChange = { onSkipSilenceInstantChange(it) },
                                    enabled = skipSilence,
                                )
                            },
                            onClick = {
                                if (skipSilence) onSkipSilenceInstantChange(!skipSilenceInstant)
                            },
                        ),
                    )
                },
        )

        Spacer(modifier = Modifier.height(27.dp))

        ExpressiveSettingGroup(
            title = stringResource(R.string.queue),
            items =
                listOf(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.queue_music),
                        title = { Text(stringResource(R.string.persistent_queue)) },
                        searchKey = R.string.persistent_queue,
                        description = { Text(stringResource(R.string.persistent_queue_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = persistentQueue,
                                onCheckedChange = onPersistentQueueChange,
                            )
                        },
                        onClick = { onPersistentQueueChange(!persistentQueue) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.playlist_add),
                        title = { Text(stringResource(R.string.auto_load_more)) },
                        searchKey = R.string.auto_load_more,
                        description = { Text(stringResource(R.string.auto_load_more_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = autoLoadMore,
                                onCheckedChange = onAutoLoadMoreChange,
                            )
                        },
                        onClick = { onAutoLoadMoreChange(!autoLoadMore) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.repeat),
                        title = {
                            Text(stringResource(R.string.disable_load_more_when_repeat_all))
                        },
                        searchKey = R.string.disable_load_more_when_repeat_all,
                        description = {
                            Text(stringResource(R.string.disable_load_more_when_repeat_all_desc))
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = disableLoadMoreWhenRepeatAll,
                                onCheckedChange = onDisableLoadMoreWhenRepeatAllChange,
                            )
                        },
                        onClick = {
                            onDisableLoadMoreWhenRepeatAllChange(!disableLoadMoreWhenRepeatAll)
                        },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.download),
                        title = { Text(stringResource(R.string.auto_download_on_like)) },
                        searchKey = R.string.auto_download_on_like,
                        description = { Text(stringResource(R.string.auto_download_on_like_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = autoDownloadOnLike,
                                onCheckedChange = onAutoDownloadOnLikeChange,
                            )
                        },
                        onClick = { onAutoDownloadOnLikeChange(!autoDownloadOnLike) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.similar),
                        title = { Text(stringResource(R.string.enable_similar_content)) },
                        searchKey = R.string.enable_similar_content,
                        description = { Text(stringResource(R.string.similar_content_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = similarContentEnabled,
                                onCheckedChange = similarContentEnabledChange,
                            )
                        },
                        onClick = { similarContentEnabledChange(!similarContentEnabled) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.shuffle),
                        title = { Text(stringResource(R.string.persistent_shuffle_title)) },
                        searchKey = R.string.persistent_shuffle_title,
                        description = { Text(stringResource(R.string.persistent_shuffle_desc)) },
                        trailingContent = {
                            ModernSwitch(
                                checked = persistentShuffleAcrossQueues,
                                onCheckedChange = onPersistentShuffleAcrossQueuesChange,
                            )
                        },
                        onClick = {
                            onPersistentShuffleAcrossQueuesChange(!persistentShuffleAcrossQueues)
                        },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.ic_shuffle),
                        title = { Text(stringResource(R.string.smart_shuffle_title)) },
                        description = { Text(stringResource(R.string.smart_shuffle_description)) },
                        searchKey = R.string.smart_shuffle_title,
                        trailingContent = {
                            ModernSwitch(checked = smartShuffle, onCheckedChange = setSmartShuffle)
                        },
                        onClick = { setSmartShuffle(!smartShuffle) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.shuffle_repeat),
                        title = { Text(stringResource(R.string.remember_shuffle_and_repeat)) },
                        searchKey = R.string.remember_shuffle_and_repeat,
                        description = {
                            Text(stringResource(R.string.remember_shuffle_and_repeat_desc))
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = rememberShuffleAndRepeat,
                                onCheckedChange = onRememberShuffleAndRepeatChange,
                            )
                        },
                        onClick = { onRememberShuffleAndRepeatChange(!rememberShuffleAndRepeat) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.playlist_shuffle),
                        title = { Text(stringResource(R.string.shuffle_playlist_first)) },
                        searchKey = R.string.shuffle_playlist_first,
                        description = {
                            Text(stringResource(R.string.shuffle_playlist_first_desc))
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = shufflePlaylistFirst,
                                onCheckedChange = onShufflePlaylistFirstChange,
                            )
                        },
                        onClick = { onShufflePlaylistFirstChange(!shufflePlaylistFirst) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.unique_queue),
                        title = {
                            Text(stringResource(R.string.prevent_duplicate_tracks_in_queue))
                        },
                        searchKey = R.string.prevent_duplicate_tracks_in_queue,
                        description = {
                            Text(stringResource(R.string.prevent_duplicate_tracks_in_queue_desc))
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = preventDuplicateTracksInQueue,
                                onCheckedChange = onPreventDuplicateTracksInQueueChange,
                            )
                        },
                        onClick = {
                            onPreventDuplicateTracksInQueueChange(!preventDuplicateTracksInQueue)
                        },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.skip_error),
                        title = { Text(stringResource(R.string.auto_skip_next_on_error)) },
                        searchKey = R.string.auto_skip_next_on_error,
                        description = {
                            Text(stringResource(R.string.auto_skip_next_on_error_desc))
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = autoSkipNextOnError,
                                onCheckedChange = onAutoSkipNextOnErrorChange,
                            )
                        },
                        onClick = { onAutoSkipNextOnErrorChange(!autoSkipNextOnError) },
                    ),
                ),
        )

        Spacer(modifier = Modifier.height(27.dp))

        ExpressiveSettingGroup(
            title = stringResource(R.string.misc),
            items =
                listOf(
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.stop_on_close),
                        title = { Text(stringResource(R.string.stop_music_on_task_clear)) },
                        searchKey = R.string.stop_music_on_task_clear,
                        trailingContent = {
                            ModernSwitch(
                                checked = stopMusicOnTaskClear,
                                onCheckedChange = onStopMusicOnTaskClearChange,
                            )
                        },
                        onClick = { onStopMusicOnTaskClearChange(!stopMusicOnTaskClear) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.volume_off_pause),
                        title = { Text(stringResource(R.string.pause_music_when_media_is_muted)) },
                        searchKey = R.string.pause_music_when_media_is_muted,
                        trailingContent = {
                            ModernSwitch(
                                checked = pauseOnMute,
                                onCheckedChange = onPauseOnMuteChange,
                            )
                        },
                        onClick = { onPauseOnMuteChange(!pauseOnMute) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.bluetooth),
                        title = { Text(stringResource(R.string.resume_on_bluetooth_connect)) },
                        searchKey = R.string.resume_on_bluetooth_connect,
                        trailingContent = {
                            ModernSwitch(
                                checked = resumeOnBluetoothConnect,
                                onCheckedChange = onResumeOnBluetoothConnectChange,
                            )
                        },
                        onClick = { onResumeOnBluetoothConnectChange(!resumeOnBluetoothConnect) },
                    ),
                    Material3SettingsItem(
                        icon = painterResource(R.drawable.screen_awake),
                        title = {
                            Text(stringResource(R.string.keep_screen_on_when_player_is_expanded))
                        },
                        searchKey = R.string.keep_screen_on_when_player_is_expanded,
                        description = {
                            Text(
                                stringResource(
                                    R.string.keep_screen_on_when_player_is_expanded_desc,
                                ),
                            )
                        },
                        trailingContent = {
                            ModernSwitch(
                                checked = keepScreenOn,
                                onCheckedChange = onKeepScreenOnChange,
                            )
                        },
                        onClick = { onKeepScreenOnChange(!keepScreenOn) },
                    ),
                ),
        )
        Spacer(modifier = Modifier.height(16.dp))
    }

    TopAppBar(
        title = { Text(stringResource(R.string.player_and_audio)) },
        navigationIcon = {
            IconButton(
                onClick = navController::navigateUp,
                onLongClick = navController::backToMain,
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        },
    )
}
