# OpenSnaptube

A lean Android downloader powered by on-device yt-dlp: videos, audio, single images and
galleries from any yt-dlp-supported site (YouTube, Instagram, ...), with cookies management
for private content.

Ported from [YTDLnis](https://github.com/deniscerri/ytdlnis) (GPL-3.0): the yt-dlp runtime
engine (`app/src/main/java/com/open/snaptube/engine/`) — RuntimeManager, bundled
python/ffmpeg/deno packages, yt-dlp updater — and the cookies management approach.
This project is therefore **GPL-3.0** as well (see LICENSE).

## What it does

- Paste or share a URL → pick Video / Audio / Image / Gallery → download with progress
  notification.
- Video: merged best video+audio (quality cap selectable), mp4/mkv/webm.
- Audio: extracted to m4a/mp3/opus with optional bitrate, embedded cover art.
- Image: direct image URLs download as-is (no lossy post-processing).
- Gallery: every image of a post/album (e.g. Instagram multi-image posts), numbered per entry.
- Cookies: import a Netscape `cookies.txt` per site, enable/disable per site, merged into one
  file passed to yt-dlp — this is what unlocks private/logged-in content.
- yt-dlp update button (stable channel, official GitHub releases).
- Bundled runtimes: Python 3.14 + FFmpeg + Deno (the JS runtime recent yt-dlp versions need
  for YouTube). No external "plugin APKs" needed.

## Requirements

- arm64-v8a device (ABI filter set for v1; the bundled deno build has no 32-bit libs).
- "All files access" permission, so yt-dlp can write into the download folder
  (default `/storage/emulated/0/Download/OpenSnaptube`, configurable in Settings).
- First launch extracts the runtimes (~60 MB) — that takes a moment.

## Build

Requires JDK 17+ and the Android SDK (`local.properties` → `sdk.dir=…`).

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
./gradlew :app:installDebug
```

## License

GPL-3.0. See [LICENSE](LICENSE). Engine portions ported from YTDLnis; image downloads are
first-class (unlike YTDLnis, image files are never filtered out of results).
