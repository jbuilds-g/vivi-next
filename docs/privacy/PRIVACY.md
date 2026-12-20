# Privacy Policy & Terms of Service for VIVIN

VIVIN is maintained by [jbuilds-g](https://github.com/jbuilds-g) and is based on [the original Vivi Music project](https://github.com/vivizzz007/vivi-music), led by Vividh P Ashokan. This policy applies to the fork. The [original project's policy](https://github.com/vivizzz007/vivi-music/blob/main/docs/privacy/PRIVACY.md) is available for reference.

---

## 1. Core Privacy Principles

- **Zero Tracking**: VIVIN contains no analytics, telemetry, user profiling, advertising SDKs, or third-party trackers.
- **Local Library Storage**: The app stores its local library, history, downloads, and preferences on your device. Signing in or enabling an integration can exchange relevant data with the service you choose.
- **Direct Network Communication**: Streaming and metadata queries are sent directly from your device to official media servers. VIVIN does not route your music streaming through intermediary proxy servers that collect or monitor your listening habits.

---

## 2. Information We Handle

### A. Data Stored on Your Device
- **Playlists & Favorites**: Music playlists, pinned albums, artists, and liked songs you curate within the app.
- **Listening & Search History**: Search queries and playback history (which can be paused or cleared at any time in Settings > Privacy).
- **Downloaded Media**: Audio files downloaded for offline playback are kept solely within the storage location designated on your device.
- **Settings & Preferences**: Audio quality selections, UI theme, update check preferences, and custom configurations.
- **Optional Account Token**: If you choose to sign in to access your YouTube Music library, your authentication token is stored securely in private app storage on your device and is only used to authorize requests to YouTube Music.

### B. Network Communications
When using VIVIN, your device communicates with external endpoints strictly to provide application functionality:

- **Optional AI filtering** downloads public AiSList channel lists from GitHub. Matching happens on your device. Your library and listening history are never sent to AiSList.
- **YouTube Music / Google Endpoints**: Retrieves audio streams, album art, search results, and metadata. These requests originate directly from your IP address to Google/YouTube servers.
- **App Updates**: Automatic or manual update checks contact GitHub for this fork's releases or Actions builds, depending on the selected channel. Development downloads use Nightly Link to retrieve signed GitHub Actions archives.
- **About and Changelog**: Opening About loads public developer avatars from GitHub. Opening Changelog retrieves release notes from the fork.
- **Optional Integrations**:
  - **SponsorBlock**: If enabled, connects to the community SponsorBlock API to skip non-music segments.
  - **JioSaavn**: If enabled, streams audio and retrieves metadata directly from JioSaavn endpoints.
  - **Discord Rich Presence**: If enabled, shares current track details with Discord to display your activity.

None of these requests transmit your personal identifying information to VIVIN developers.

---

## 3. Permissions

VIVIN requests only minimal system permissions required to operate:
- **Notifications (`POST_NOTIFICATIONS`)**: Required on Android 13+ to show playback media controls in the system notification shade and to alert you of app updates.
- **Install Unknown Apps (`REQUEST_INSTALL_PACKAGES`)** *(GMS edition)*: Allows the built-in updater to seamlessly install verified APK updates when you request them.
- **Foreground Service**: Keeps music playing continuously in the background when the screen is turned off or when switching apps.

---

## 4. Terms of Service

1. **Free & Open Source**: VIVIN is distributed free of charge under the [GNU General Public License v3.0 (GPL-3.0)](https://github.com/jbuilds-g/vivi-music/blob/main/LICENSE). You are free to inspect, modify, and redistribute the source code in accordance with the license terms.
2. **As-Is Disclaimer**: VIVIN is provided "as is", without warranty of any kind, express or implied. The developers are not liable for any damages or data loss resulting from the use of this software.
3. **Third-Party Services**: VIVIN is an independent third-party client and is not affiliated with, endorsed by, or sponsored by Google LLC, YouTube, or any other media provider. Your use of third-party platforms remains subject to their respective terms and policies.

---

## 5. Changes to This Policy

Setup displays the policy bundled with the installed build. You can review the current policy and its revision history in [the fork repository](https://github.com/jbuilds-g/vivi-music/blob/main/docs/privacy/PRIVACY.md).

---

## 6. Community & Contact

- **GitHub**: [GitHub](https://github.com/jbuilds-g/vivi-music)
- **License**: [GNU GPL-3.0](https://github.com/jbuilds-g/vivi-music/blob/main/LICENSE)
- **Original lead developer**: [Vividh P Ashokan](https://github.com/vivizzz007)
- **Fork developer**: [jbuilds-g](https://github.com/jbuilds-g)
