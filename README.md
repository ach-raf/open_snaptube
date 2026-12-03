# OpenSnaptube

[![CI](https://github.com/ach-raf/open_snaptube/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/ach-raf/open_snaptube/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/ach-raf/open_snaptube?include_prereleases)](https://github.com/ach-raf/open_snaptube/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](#license)

A lean Android media downloader powered by on-device **yt-dlp**. Paste or share a link to download video, audio, single images, or whole galleries from yt-dlp-supported sites (YouTube, Instagram, X, and more). Everything runs locally on your phone — no backend, no tracking, no plugin APKs.

## Screenshots

<table>
<tr>
<td width="25%" align="center"><img src="screenshots/home-preview.png" alt="Home screen showing a YouTube 4K link preview, format picker, and Download button"><br><b>Link preview</b><br>Paste or share a URL, inspect metadata, pick format &amp; quality.</td>
<td width="25%" align="center"><img src="screenshots/downloads-dark.png" alt="Downloads screen in dark theme with search, type filters, queue, and gallery browse chip"><br><b>Downloads (Dark)</b><br>Search, filter by type, retry failures, browse multi-file galleries.</td>
<td width="25%" align="center"><img src="screenshots/downloads-light.png" alt="Downloads screen in light theme"><br><b>Downloads (Light)</b><br>Light, Dark, and System appearance modes.</td>
<td width="25%" align="center"><img src="screenshots/login.png" alt="In-app site login screen for Instagram, YouTube, or any custom site"><br><b>Site login</b><br>In-app login captures cookies locally for private posts.</td>
</tr>
</table>

## What it does

- **Video, Audio, Image & Gallery** — auto-detects media type from the link preview; supports multi-item carousels and galleries with an item picker so you only download what you want.
- **Format & quality controls** — video quality cap (Best / 1080p / 720p / 480p) and container (`mp4`, `mkv`, `webm`), or audio extraction (`m4a`, `mp3`, `opus`) with bitrate and cover art. Direct images save as-is without lossy re-encoding.
- **Share sheet integration** — share any link straight from YouTube, Instagram, or your browser into OpenSnaptube.
- **In-app cookie login** — sign in to Instagram, YouTube, or any custom site inside the app; cookies stay on-device and are passed automatically for private or age-restricted content.
- **Clean storage** — publishes downloads via Android MediaStore into `Downloads/OpenSnaptube` (folder name editable in Settings). No "All files access" permission required.
- **Bundled on-device runtime** — ships Python 3.14, FFmpeg, and Deno inside the APK, with a manual yt-dlp update button in Settings (no background update checks).

## Install

Requires **Android 8.0+** (API 26) on an **arm64-v8a** device.

1. Download `open-snaptube-<version>-release.apk` from [Releases](https://github.com/ach-raf/open_snaptube/releases) (a `.sha256` checksum sits next to it).
2. Open the APK on your phone and allow "Install unknown apps" if prompted.
3. On first launch, the app extracts the bundled Python, FFmpeg, and Deno runtimes (~60 MB) — this runs once and takes a few seconds.

## Build from source

Requires JDK 17+ and the Android SDK (`local.properties` → `sdk.dir=…`).

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

To build a signed release APK locally, place your keystore and `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in `keystore/` (gitignored) and run:

```bash
./gradlew :app:assembleRelease
```

## License

**GPL-3.0** — see [LICENSE](LICENSE).

The on-device yt-dlp runtime engine (`app/src/main/java/com/open/snaptube/engine/`) — `RuntimeManager`, bundled Python/FFmpeg/Deno package loaders, and the yt-dlp updater — is ported from [YTDLnis](https://github.com/deniscerri/ytdlnis) (GPL-3.0).
