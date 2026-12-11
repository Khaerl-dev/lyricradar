<div align="center">
  <img src="assets/lyric-radar-hero.png" alt="Lyric Radar Hero" width="100%" />

  <h1 id="lyric-radar">Lyric Radar</h1>

  <p>
    <strong>Real-time audio recognition and word-synced lyrics for Android — with on-device translation, smart Romanization, and album-adaptive themes.</strong>
  </p>

  <p>
    <a href="https://github.com/khaerl-dev/lyricradar/releases/latest">
      <img src="https://img.shields.io/badge/Download-ffffff?style=for-the-badge&logo=github&logoColor=181717" alt="Download" height="44" />
    </a>
    <br />
    <sub>or <a href="https://github.com/khaerl-dev/lyricradar/releases/latest/download/LyricRadar-v1.0.apk">Direct Download</a></sub>
  </p>
</div>

---

## ✨ Key Features

* **Live Audio Radar:** Identifies whatever song is playing around you in seconds and keeps word-synced lyrics locked to live playback with configurable recording (`6s` / `9s` / `12s`) and re-check (`30s` / `60s` / `90s`) intervals.
* **Album-Adaptive UI & Custom Accents:** Automatically extracts dominant colors from the active track's album cover (`Dynamic`), or lets you pick any custom accent color from an HSV color wheel (`Custom`).
* **On-Device Line-by-Line Translation:** Automatically detects song language and translates lyrics line by line right on your phone via Google ML Kit (~30 MB offline model — no lyric data ever leaves your device).
* **One-Tap Smart Romanization:** Instantly toggles phonetic Romanization alongside or beneath original scripts for Japanese, Korean, Hindi, Arabic, and other non-Latin languages.
* **Sync & Typography Controls:** Fine-tune lyric timing on the fly in `±0.5s` increments, pause/resume scroll, adjust lyric font size (`A-` / `A+`), and keep the screen awake during playback.
* **Recent Track History & Privacy First:** Quickly revisit recently identified songs and clear lyric caches or offline translation models anytime. Audio is fingerprinted on-device and never stored.

---

## 📱 Screenshots & Showcase

<p align="center">
  <img src="assets/lyric-radar-hero.png" alt="Lyric Radar Overview" width="100%" />
</p>

<p align="center">
  <img src="assets/lyric-radar-themes.png" alt="Album-Adaptive UI Themes" width="100%" />
</p>

<p align="center">
  <img src="assets/lyric-radar-features.png" alt="Core Capabilities" width="100%" />
</p>

<p align="center">
  <img src="assets/01-lyric-radar-real-time-sync.png" alt="Real-Time Sync" width="32%" />
  <img src="assets/02-lyric-radar-album-adaptive-ui.png" alt="Album-Adaptive UI" width="32%" />
  <img src="assets/03-lyric-radar-lyrics-translation.png" alt="Lyrics Translation" width="32%" />
  <br />
  <img src="assets/04-lyric-radar-lyrics-romanization.png" alt="Lyrics Romanization" width="32%" />
  <img src="assets/05-lyric-radar-settings-pink.png" alt="Dynamic Theme & History" width="32%" />
  <img src="assets/06-lyric-radar-settings-cyan.png" alt="Custom Accent & Intervals" width="32%" />
</p>

---

## 📲 Installation

1. Click [**Download**](#lyric-radar) above (or use [**Direct Download**](#lyric-radar)) to get the latest `.apk` file (`io.github.khaerldev.lyricradar`).
2. Open the downloaded `.apk` on your Android device.
3. If prompted, enable **Install from Unknown Sources** for your browser or file manager.
4. Launch **Lyric Radar**, grant microphone permission when requested, and tap the radar button while music is playing.

---

## 🔐 Permissions & Privacy

| Permission | Why It Is Needed |
| :--- | :--- |
| **Microphone (`RECORD_AUDIO`)** | Captures short ambient audio snippets (`6s`–`12s`) to generate an acoustic fingerprint for song identification. Raw audio is never recorded or saved. |
| **Internet (`INTERNET`)** | Queries acoustic fingerprint matches, fetches synced `.lrc` lyrics, and downloads optional ~30 MB offline ML Kit language models on first use. |
| **Network state (`ACCESS_NETWORK_STATE`)** | Lets the app check whether a connection exists before attempting recognition or lyrics, so failures show a clear message instead of a silent timeout. |
| **Wake Lock (`WAKE_LOCK`)** | Powers the optional **Keep screen on** toggle so your display stays awake while following live lyrics. |
| **Foreground service (`FOREGROUND_SERVICE`)** | Keeps the microphone session alive while a scan is running, including with the screen off. |
| **Microphone foreground service (`FOREGROUND_SERVICE_MICROPHONE`)** | Android 14+ requires this specific service type before the microphone may be used from a background service. |
| **Notifications (`POST_NOTIFICATIONS`)** | Shows the single, low-priority "Listening…" notification required by the foreground service. Denying it hides the notification but does not break recognition. |

**No location, contacts, storage, camera, or advertising permissions are requested.** Audio is fingerprinted on-device, sent once, and never stored.

---

## 🙏 Acknowledgments

* **Audio Recognition:** Powered by Shazam's public discovery endpoint (acoustic fingerprints are generated locally on-device, sent once, and never stored).
* **Synced Lyrics:** Sourced from [LRCLIB](https://lrclib.net/).
* **Offline Translation:** Powered by [Google ML Kit On-Device Translation](https://developers.google.com/ml-kit/language/translation).
