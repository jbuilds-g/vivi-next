# VIVIN development roadmap

A living list of features and improvements planned for VIVIN. The goal is to make everyday listening better while keeping the app fast, lightweight and easy to use.

Priorities may change based on community feedback, feasibility and stability. Features will be implemented progressively, and there are no fixed release dates.

## Planned features

### Playback and audio

- [ ] **Audio device profiles:** Automatically apply the selected equalizer preset when switching between headphones, speakers or car audio.
- [ ] **Saved queues:** Save multiple listening sessions and resume them later.
- [ ] **Immersive stereo audio:** Explore an optional, adjustable DSP effect that creates a wider, more spacious headphone experience from ordinary stereo audio. Investigate stereo widening and headphone crossfeed, with conservative defaults and attention to vocal clarity, distortion and mono compatibility. This would be a psychoacoustic effect, not true surround or Atmos reconstruction, and should clearly indicate when audio offloading or passthrough prevents processing.
- [ ] **Adaptive crossfade:** Analyze a track's ending and adjust when the crossfade begins so the transition better follows its natural fade-out, rather than relying only on a fixed duration. Keep the configured duration as a maximum or fallback, and detect sustained changes near the end to avoid triggering on quiet bridges, pauses or other intentional drops in volume.
- [ ] **Sleep timer fade-out:** Gradually lower playback volume before the sleep timer stops the music.
- [ ] **Track bookmarks:** Save and revisit specific timestamps within songs and long mixes.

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
