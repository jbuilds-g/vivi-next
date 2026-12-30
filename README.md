# VIVIN

A free, open-source YouTube Music client for Android, built with Kotlin and Material 3 Expressive. VIVIN focuses on music discovery, customizable playback, synced lyrics and a personalized listening experience.

An independent fork of [VIVI Music](https://github.com/vivizzz007/vivi-music), maintained by [jbuilds-g](https://github.com/jbuilds-g).

[![License](https://img.shields.io/github/license/jbuilds-g/vivi-next)](LICENSE)
[![Release](https://img.shields.io/github/v/release/jbuilds-g/vivi-next?logo=github&label=Release)](https://github.com/jbuilds-g/vivi-next/releases)
[![Platform](https://img.shields.io/badge/Platform-Android-brightgreen?logo=android)](https://www.android.com/)
[![Downloads](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fjbuilds-g%2Fvivi-next%2Fmain%2F.github%2Fbadges%2Ffork-downloads.json&logo=github)](https://github.com/jbuilds-g/vivi-next/releases)
[![Stars](https://img.shields.io/github/stars/jbuilds-g/vivi-next?logo=github&label=Stars)](https://github.com/jbuilds-g/vivi-next/stargazers)

> **AI disclosure:** This fork uses AI to assist with code development.

## Downloads

Requires **Android 8.0 or newer**.

| Channel     | Download                                                                                        |
| ----------- | ----------------------------------------------------------------------------------------------- |
| Stable      | [Latest stable release](https://github.com/jbuilds-g/vivi-next/releases/latest)                 |
| Development | [Development prerelease](https://github.com/jbuilds-g/vivi-next/releases/tag/development-build) |

Choose the signed **GMS** APK for Google Play Services integration, including Google Cast, or the **FOSS** APK for a build without Google Play Services. Development builds may contain unfinished features.

<details>
<summary><strong>Moving from Vivi Music</strong></summary>

Export a backup from **Backup and restore** in the original app, then restore the `.backup` file in VIVIN. Your library and compatible preferences can be transferred. Sign in again and download your offline music in the new installation.

</details>

## Features

<details>
<summary><img src=".github/readme/icons/playback.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Playback &amp; audio</strong></summary>

| Feature                            | Description                                                                                                                                                                                                                                                                |
| ---------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Music streaming**                | Ad-free audio playback from YouTube Music and YouTube.                                                                                                                                                                                                                     |
| **Audio quality**                  | Automatic, high and low streaming quality options, plus adaptive network streaming.                                                                                                                                                                                        |
| **JioSaavn (via vivimusic, beta)** | Optional alternative source (audio streaming, search, and decryption logic obtained from [Vivi Music](https://github.com/vivizzz007/vivi-music)) with 96, 160 or 320 kbps audio and automatic YouTube Music fallback. Matched tracks may differ from the original version. |
| **Crossfade (beta)**               | Configurable transition duration and curve, optional fades when skipping tracks, and a gapless album exclusion.                                                                                                                                                            |
| **Smart Crossfade (beta)**         | Adapts transitions using audio analysis, silence detection and compatible tempos.                                                                                                                                                                                          |
| **ViviEqualizer**                  | Simple and advanced equalizers, built-in and custom presets, imported EQ profiles and system equalizer support on compatible devices.                                                                                                                                      |
| **Audio processing**               | Volume normalization, silence skipping, instant silence skipping, optional audio offload and hardware playback processing.                                                                                                                                                 |
| **Playback controls**              | Adjustable speed and pitch, progressive seeking, shuffle, repeat and a sleep timer that can stop at the end of a track.                                                                                                                                                    |
| **SponsorBlock**                   | Automatically skip selected sponsored or non-music segments on supported tracks.                                                                                                                                                                                           |
| **Background playback**            | Media notifications, lock screen controls, Bluetooth resume, pause on mute and optional stop on task removal.                                                                                                                                                              |

</details>

<details>
<summary><img src=".github/readme/icons/library.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Discovery, library &amp; queue</strong></summary>

| Feature                    | Description                                                                                                                                                |
| -------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Home & recommendations** | Quick Picks, Daily Discover, community playlists, similar recommendations, forgotten favorites and recently played music, with configurable home ordering. |
| **Explore**                | Discover charts, trending music, new releases, moods and genres, and music videos.                                                                         |
| **Search & radio**         | Search the online catalog and saved library; create radio queues and mixes from music you enjoy.                                                           |
| **Personal library**       | Save songs, albums, artists and playlists, with sorting, filtering and list or grid views.                                                                 |
| **Playlist management**    | Create and edit playlists, set custom covers, rearrange songs and select multiple tracks.                                                                  |
| **Speed dial**             | Pin favorite music for quick access.                                                                                                                       |
| **Persistent queue**       | Play next, add to queue, reorder and remove tracks, prevent duplicates and resume playback after reopening the app.                                        |
| **Queue automation**       | Automatic queue continuation, optional repeat-all exclusion, skip playback errors and persistent shuffle or repeat settings.                               |
| **Automatic playlists**    | Quickly access liked, downloaded, cached and most-played songs.                                                                                            |

</details>

<details>
<summary><img src=".github/readme/icons/lyrics.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Lyrics</strong></summary>

| Feature                         | Description                                                                                                                                                                                                                |
| ------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Synced lyrics**               | Word-by-word karaoke-style, line-synced and plain lyrics, depending on availability.                                                                                                                                       |
| **Interactive lyrics**          | Automatic scrolling, lyric tap-to-seek, swipe to change track, animations, positioning and timing adjustment.                                                                                                              |
| **Lyrics management**           | Search, edit and refetch lyrics, with configurable provider priority and synchronization preferences.                                                                                                                      |
| **Lyrics providers**            | LRCLIB, LrcRed, LrcCx, Better Lyrics, Better Lyrics Portato, KuGou, Unison, Bini Lyrics, Lyricsify, Spotify, PaxSenix, YouTube subtitles, YouTube Music, Genius and YouLyPlus.                                             |
| **Translation & transcription** | Optional translation and transcription with configurable API providers, including OpenRouter, AIMLAPI, OpenAI, Perplexity, Claude, Gemini, xAI, Mistral, DeepL and custom endpoints. Provider credentials may be required. |
| **Romanization**                | Convert supported non-Latin scripts into Latin characters, with configurable languages.                                                                                                                                    |

</details>

<details>
<summary><img src=".github/readme/icons/appearance.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Appearance &amp; player customization</strong></summary>

| Feature                         | Description                                                                                                                      |
| ------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| **Material 3 Expressive**       | Expressive components, tactile controls, animations, refined cards and a customizable Android interface.                         |
| **Material You**                | System dynamic colors, album-art-based colors and selectable color palettes.                                                     |
| **Themes**                      | Light, dark, system and AMOLED black options, including a pure-black mini player.                                                |
| **Player layouts**              | Switch between traditional and Apple Music-inspired layouts for the full player and mini player.                                 |
| **Player backgrounds**          | Default, gradient, blur, glow and animated background styles.                                                                    |
| **Artwork & controls**          | Customize artwork size, corners, crop, shadows, rotating artwork, button and slider styles, and playback gestures.               |
| **Navigation & library layout** | Slim or floating navigation, frosted surfaces, default tab, grid sizes, density, album layouts and swipe gestures in song lists. |
| **Typography & app icons**      | Google Sans Flex, system fonts, imported TTF or OTF fonts, font weights and selectable launcher icons.                           |
| **Display options**             | High refresh rate, landscape scaling, keep-screen-on while the player is expanded and configurable interface visibility.         |

</details>

<details>
<summary><img src=".github/readme/icons/motion.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Motion artwork &amp; visual effects</strong></summary>

| Feature                | Description                                                                                                       |
| ---------------------- | ----------------------------------------------------------------------------------------------------------------- |
| **Motion artwork**     | Animated cover art from Apple Music, Tidal or the Vivi Music artwork library, selected automatically or manually. |
| **Spotify Canvas**     | Looping videos for supported tracks when connected to Spotify.                                                    |
| **Artist visuals**     | Artist background videos, descriptions, subscriber counts and monthly listener counts where available.            |
| **Bandwidth controls** | Load motion artwork over Wi-Fi only and manage its cache separately.                                              |

</details>

<details>
<summary><img src=".github/readme/icons/integrations.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Accounts &amp; integrations</strong></summary>

| Feature                    | Description                                                                                                         |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------- |
| **YouTube Music account**  | Optional sign-in and individual synchronization of songs, albums, artists and playlists.                            |
| **Spotify imports**        | Connect Spotify and import playlists or liked songs by matching them to the YouTube Music catalog.                  |
| **Playlist import**        | Import playlists from CSV and online M3U files.                                                                     |
| **Listen Together**        | Create or join listening rooms, synchronize playback and optionally volume, suggest tracks and manage participants. |
| **Discord Rich Presence**  | Display the music you're playing on your Discord profile.                                                           |
| **Last.fm & ListenBrainz** | Optional scrobbling, now-playing updates and like synchronization.                                                  |
| **Android Auto**           | Browse your music and control playback from compatible car displays.                                                |
| **Google Cast**            | Cast music to supported devices with the GMS edition.                                                               |

</details>

<details>
<summary><img src=".github/readme/icons/statistics.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Recognition, statistics &amp; widgets</strong></summary>

| Feature                  | Description                                                                                                          |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------- |
| **Music recognition**    | Identify music playing nearby using Shazam-powered matching, with recognition history and access to matching tracks. |
| **Listening history**    | Browse your previous listening activity.                                                                             |
| **Listening statistics** | See top songs, artists and albums across different time periods.                                                     |
| **Wrapped**              | Review your yearly listening highlights.                                                                             |
| **Home screen widgets**  | Music player and turntable widgets with adaptive layouts and playback controls.                                      |

</details>

<details>
<summary><img src=".github/readme/icons/offline.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Offline, backup &amp; updates</strong></summary>

| Feature                        | Description                                                                                                                                                                                                                                |
| ------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Offline listening**          | Download songs and playlists for offline playback, with optional automatic downloads when liking tracks.                                                                                                                                   |
| **Storage management**         | Separate limits and clearing controls for music, images, motion artwork and Spotify Canvas caches.                                                                                                                                         |
| **Selective backup & restore** | Choose which categories to back up, including your library, listening history and preferences. Login credentials and API keys are excluded by default, but can be included with optional password protection for the sensitive data entry. |
| **Automatic backups**          | Optional weekly and pre-update backups that exclude sensitive credentials.                                                                                                                                                                 |
| **In-app updater**             | Choose stable or development updates, automatic or manual checks, notifications, verified APK downloads and version history.                                                                                                               |
| **Repair mode**                | Refresh stale playback links and temporary caches to troubleshoot playback and display problems without deleting your library.                                                                                                             |

</details>

<details>
<summary><img src=".github/readme/icons/privacy.svg" width="24" height="24" align="absmiddle" alt=""> <strong>Content controls &amp; privacy</strong></summary>

| Feature                      | Description                                                                                                                                                                                                                                                                        |
| ---------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Content preferences**      | Filter explicit content, videos and Shorts, and configure your content language and region.                                                                                                                                                                                        |
| **AI channel filtering**     | Hide or skip music associated with channels on [Override92's AiSList](https://aisloplist.com/) ([CC BY-NC 4.0](https://creativecommons.org/licenses/by-nc/4.0/)). Matching runs locally using channel IDs and names, not audio analysis; name matches can produce false positives. |
| **Private history controls** | Pause or clear playback and search history, and optionally block screenshots.                                                                                                                                                                                                      |
| **Network controls**         | Data saver, IP version selection and configurable proxy options.                                                                                                                                                                                                                   |

</details>

## Showcase

<details>
<summary><strong>View app showcase</strong></summary>

These showcase images were created for the upstream project. Current VIVIN builds may look different.

![Home, artist, library, album and equalizer](assets/Banner/NEW%20BANNER%202s.png)
![Dynamic theming and synced lyrics](assets/Banner/NEW%20BANNER%203.png)
![Player layouts](assets/Banner/NEW%20BANNER%204.png)
![Wrapped, integrations and offline listening](assets/Banner/NEW%20BANNER%205.png)
![App overview](assets/Banner/NEW%20BANNER%206.png)

</details>

## Android Auto

<details>
<summary><strong>Setup if VIVIN does not appear</strong></summary>

1. Open Android Auto settings on your phone.
2. Tap the version information several times to enable developer settings.
3. Open the menu and select **Developer settings**.
4. Enable **Unknown sources**, then restart Android Auto and reconnect to your car.

Menu locations may vary by Android Auto version.

</details>

## Player configuration service

VIVIN uses its maintained fork of [InnerTubeX](https://github.com/jbuilds-g/innertubex) for YouTube and YouTube Music API access and playback stream extraction. The fork provides the player-configuration interfaces used by the host app; VIVIN supplies the remote configuration source through the separate [vivi-next-configs](https://github.com/jbuilds-g/vivi-next-configs) repository. InnerTubeX itself does not depend on that repository or its Workers.

The configuration service publishes the player configuration endpoint through two Cloudflare Worker environments:

- **Development builds:** [Development player configurations](https://vivi-next-configs-development.jbuilds.workers.dev/player_configs.json), backed by the `development` branch.
- **Release builds:** [Production player configurations](https://vivi-next-configs.jbuilds.workers.dev/player_configs.json), backed by the `main` branch.

VIVIN's `PlayerConfigStore.kt` selects the development Worker for debug builds and the production Worker for release builds. Keeping this service separate lets its configuration pipeline and deployment be maintained independently of the Android app.

## Support & contributing

- [Development roadmap](future_implementation_plan.md): see what we're working on and what's planned.
- [Report bugs](https://github.com/jbuilds-g/vivi-next/issues) and [share ideas](https://github.com/jbuilds-g/vivi-next/discussions).
- Contributions are welcome. Please read the [project guidelines](rules.md) and [contributor instructions](AGENTS.md) before opening a pull request.

## Privacy & disclaimer

Library data, listening history, preferences and downloads are stored on your device. Streaming, account synchronization, lyrics, artwork and optional integrations communicate with the services needed to provide those features. See the [privacy policy](docs/privacy/PRIVACY.md) for details.

VIVIN is an independent project and is not affiliated with or endorsed by YouTube, Google or other integrated services. Their respective trademarks and service terms apply.

## Credits

- [VIVI Music](https://github.com/vivizzz007/vivi-music) by [Vividh P Ashokan](https://github.com/vivizzz007) and contributors, the upstream project.
- [Metrolist](https://github.com/mostafaalagamy/Metrolist) by Mostafa Alagamy, the foundation that inspired Vivi Music.
- [Zemer cipher](https://github.com/ZemerTeam/zemer-cipher) for playback.
- [AM-Lyrics](https://github.com/binimum/am-lyrics), [Better Lyrics](https://github.com/better-lyrics/better-lyrics) and [YouLyPlus](https://github.com/ibratabian17/YouLyPlus) for lyrics.
- [Unison](https://github.com/better-lyrics/unison) for motion artwork and visualizations.
- [SponsorBlock](https://github.com/ajayyy/SponsorBlock) for segment skipping.
- [Aldeic](https://t.me/Aldeic) for the original showcase banners.

## License

VIVIN is licensed under [GPL-3.0](LICENSE). See [rules.md](rules.md) for project reuse guidelines.
