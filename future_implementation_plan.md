# VIVIN development roadmap

A living list of features and improvements planned for VIVIN. The goal is to make everyday listening better while keeping the app fast, lightweight and easy to use.

Priorities may change based on community feedback, feasibility and stability. Features will be implemented progressively, and there are no fixed release dates.

## Planned features

### Playback and audio

- [ ] **Audio device profiles:** Automatically apply the selected equalizer preset when switching between headphones, speakers or car audio.
- [ ] **Saved queues:** Save multiple listening sessions and resume them later.
- [ ] **Immersive stereo audio:** Explore an optional, adjustable DSP effect that creates a wider, more spacious headphone experience from ordinary stereo audio. Investigate stereo widening and headphone crossfeed, with conservative defaults and attention to vocal clarity, distortion and mono compatibility. This would be a psychoacoustic effect, not true surround or Atmos reconstruction, and should clearly indicate when audio offloading or passthrough prevents processing.
- [ ] **Sleep timer fade-out:** Gradually lower playback volume before the sleep timer stops the music.
- [ ] **Track bookmarks:** Save and revisit specific timestamps within songs and long mixes.

#### Crossfade & Transitions

Build on the existing **Standard Crossfade** and **Smart Crossfade** modes with a dedicated transition system. Keep all playback and transition handling within the existing Media3/ExoPlayer architecture.

**Phase 1 — Track Analysis & Adaptive Crossfade**

- Add a Room-backed `TrackAnalysis` cache containing `songId`, `version`, `durationMs`, `firstSoundMs`, `lastSoundMs`, `outroStartMs`, `fadeOutMs`, `quietIntroMs`, `loudnessLufs` and `analyzedAt`.
- Implement a throttled background `TrackAnalyzer` using `Dispatchers.IO`, `THREAD_PRIORITY_BACKGROUND`, and Android's `MediaExtractor` + `MediaCodec` for a mono, approximately 11 kHz streaming decode. Avoid additional dependencies and ML models.
- Analyze only the current track and the next queued track. Reuse local files and already-cached audio first; skip metered networks by default; cancel analysis on skip or stop; pause analysis during playback underruns; accept tracks between 20 seconds and 15 minutes; and cache analysis failures for 10 minutes to avoid repeated work.
- Detect and trim leading/trailing silence and estimate fade-out and quiet-intro regions. Use these results in `scheduleCrossfade()` and `CrossfadeMath.kt` to choose an adaptive transition start and duration, while retaining the configured duration as a limit or fallback.
- [x] Apply a `fullScale` anti-clipping clamp when combining outgoing and incoming audio when audio normalization is disabled.
- [ ] Make fallback behavior explicit when analysis is partially missing or unusable. The current implementation falls back to the configured crossfade window when neither track has usable analysis, but can still adapt using whichever track is available.

**Phase 2 — Beat Analysis & Reliable Beat Matching**

- Extend the same single-pass, approximately 11 kHz analysis decode to estimate classical BPM, BPM confidence and `firstBeatMs`.
- Upgrade `CrossfadeMath.beatSpeed()` to calculate a conservative, pitch-preserved playback-speed nudge, normally within ±3% and at most ±6%, using `PlaybackParameters`. Apply beat matching only when `bpmConfidence` is sufficient.
- Smoothly settle playback speed back to `1.0f` after the track swap, including cancellation and interrupted-transition paths.

**Phase 3 — Automix & Transition Styles**

- Add a `TransitionStyle` selector with `AUTO`, `BLEND` and `CUT` as the initial styles.
- Consider `BASS_SWAP` and `FILTER_OUT` later, only if they can be implemented cleanly through a minimal `TransitionFxAudioProcessor` without compromising Media3 playback stability or audio quality.

**Planned Settings UI — Crossfade & Transitions**

Create a dedicated **Crossfade & Transitions** `ExpressiveSettingGroup` in `PlayerSettings.kt`. Move the existing crossfade and silence-skip controls into this group and organize the controls around the transition workflow:

- [x] Master Crossfade switch, preserving the existing beta dialog and `AudioOffload` guard.
- [x] Transition mode selector: Standard, Smart and Adaptive.
- [ ] Add Automix as a transition mode.
- [x] Transition duration/range slider, curve selector and `CrossfadeCurvePreview`.
- [ ] Beat matching toggle. (Smart Crossfade currently performs its existing automatic tempo matching, but there is no separate setting.)
- [x] Gapless albums and Manual skip toggles.
- [x] Track analysis controls, including a mobile-data toggle that is OFF by default and an option to clear the analysis cache.
- [x] Silence skipping controls.

### Library and discovery

- [ ] **Playlist cleanup:** Find duplicate songs and unavailable tracks, with options to remove them.
- [ ] **Smart downloads:** Automatically maintain an offline selection of frequently played music.
- [ ] **Local music support:** Play music stored on the device alongside the streaming library.

### Design and experience

- [ ] **Listening heatmap:** Visualize listening activity over time with a calendar.
- [ ] **Customizable quick actions:** Choose which actions appear in the music player.
- [ ] **Interactive audio visualizer:** Add an optional, battery-conscious real-time audio visualization.
- [ ] **Enhanced download manager:** Improve download progress, failed-download recovery and storage management.
- [ ] **Settings cleanup:** Simplify existing options and make features easier to find without removing useful controls.

## Ideas to explore

These are longer-term ideas that need additional research and testing before implementation.

- [ ] **Cross-device synchronization:** Optionally sync library data, preferences and playback position through a self-hosted server, with privacy and security in mind.
- [ ] **Collaborative playlists:** Build and edit playlists with friends through VIVIN Sync.
- [ ] **Personal radio engine:** Generate personalized music mixes using listening habits and local preferences alongside existing recommendations.

## Got your own idea?

[Open an issue](https://github.com/jbuilds-g/vivi-next/issues/new) with your suggestion. Explain what you would like to see and how it would improve the listening experience. Please check existing issues and this roadmap first to avoid duplicates.

## Completed ✅

- [x] **Smart playlists:** Automatically create and update playlists using customizable rules, listening history and favorites.
- [x] **Smart Shuffle:** Reduce repetition, avoid recently played tracks and spread out songs from the same artist.
- [x] **Blocked artists and songs:** Exclude unwanted music from recommendations and automatic playback.
