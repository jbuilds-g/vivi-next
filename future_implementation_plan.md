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

The initial implementation is complete and listed under **Completed**. It uses a versioned, file-backed JSON cache rather than Room. The analyzer estimates leading/trailing silence, fade-outs and quiet intros, and Adaptive Crossfade uses those estimates to adjust transition timing and duration. It falls back to the configured window when neither track has usable analysis. The originally proposed `loudnessLufs` field is not currently collected.

**Phase 2 — Beat Analysis & Reliable Beat Matching**

The BPM-analysis and analysis-backed beat-matching core is implemented:

- Upgrade `TrackAnalysis` to v2 in the existing file-backed JSON cache, adding `bpm`, `bpmConfidence` and `firstBeatOffsetMs` (the stored phase field; not `firstBeatMs`).
- Extend the existing single-pass, approximately 11 kHz `MediaExtractor`/`MediaCodec` decode with a roughly 100 Hz onset-strength envelope. Estimate BPM and confidence using autocorrelation, then extract the first-beat phase offset from the onset envelope.
- Implement `CrossfadeMath.beatSpeedWithAnalysis()`: use live beat measurements when both are available, otherwise use sufficiently confident cached BPM/phase data; fold half/double-time BPM differences and apply a conservative, pitch-preserved speed nudge bounded to ±6%.

**Remaining Phase 2 work:**

- [ ] Add an explicit smooth post-swap speed settle back to `1.0f` for cancellation and interrupted-transition paths. The current fade correction eases toward normal speed before handoff, but `MusicService.kt` does not yet provide a dedicated post-swap/cancellation settle path.

**Phase 3 — Automix & Transition Styles**

- [ ] Add a `TransitionStyle` selector with `AUTO`, `BLEND` and `CUT` as the initial styles.
- [ ] Add `AUTOMIX` as a transition mode.
- [ ] Consider `BASS_SWAP` and `FILTER_OUT` later as optional styles, only if they can be implemented cleanly through a minimal `TransitionFxAudioProcessor` without compromising Media3 playback stability or audio quality.

**Remaining Settings UI work — Crossfade & Transitions**

The dedicated **Crossfade & Transitions** `ExpressiveSettingGroup` and Standard, Smart and Adaptive mode selector are already implemented. The remaining additions are:

- [ ] Add Automix as a transition mode.
- [ ] Add a separate beat-matching toggle. Smart Crossfade currently performs automatic tempo matching, but there is no separate setting.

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
- [x] **Smart Crossfade improvements:** Preload the incoming track, use real-time silence and audio-level measurements to balance the blend, apply conservative beat-based tempo matching, and handle buffering and playback-speed changes without losing the transition.
- [x] **Adaptive Crossfade and Phase 2 beat analysis:** Add the versioned v2 file-backed JSON `TrackAnalysis` cache and background single-pass `MediaExtractor`/`MediaCodec` analysis for silence edges, fade-outs, quiet intros, BPM, BPM confidence and first-beat phase (`firstBeatOffsetMs`). Use autocorrelation on the onset-strength envelope and `CrossfadeMath.beatSpeedWithAnalysis()` for confidence-gated, octave-folded, pitch-preserved beat matching with a ±6% limit. Make `isPlayerBuffering` volatile in `MusicService.kt` so the background `TrackAnalyzer` reads the buffering state safely across threads. Adaptive Crossfade uses the analysis to adjust transition timing and duration, falls back to the configured window when neither track has usable analysis, and clamps overlapping gains when audio normalization is disabled.
- [x] **Crossfade & Transitions settings:** Add a dedicated settings group, Standard/Smart/Adaptive mode selector, metered-network analysis opt-in and analysis-cache clearing.
