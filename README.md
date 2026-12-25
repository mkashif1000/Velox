# Velox

> **Watch 4K videos while they download.** A native Android sequential multi-connection downloader & LibVLC cinema player in one app.

**Velox** merges a high-speed **sliding-window sequential downloader** with a **LibVLC cinema player**, letting you start watching large 4K, HDR, Dolby, and multi-audio videos almost immediately while they download locally to your device.

## Key Features

- **Watch While Downloading**: Multi-connection sequential download engine (OkHttp + positional `FileChannel` writes) paired with a local `127.0.0.1` loopback HTTP Range proxy so playback runs strictly from your local file on disk — with full pause/resume persistence and Firefox external downloader integration.
- **Flagship LibVLC Player**: Always-landscape playback with 4K/Dolby/multi-audio track switching, embedded & external subtitles (5 style presets, outline, opacity, shadow, position & sync delay), HW/SW decoding modes, smooth Hold-to-2x speed, gesture brightness & volume, cumulative skip counter, PiP, and persistent player settings across all videos.
- **Automatic Cinema Library**: Zero-click server filename probing, universal Movie / TV Show / Season / Episode / Quality badge detection (`4K`, `1080p`, `DV`, `WEB-DL`, `HEVC`, `Atmos`), automatic poster / cast / synopsis / episode matching, grouped TV Shows, Continue Watching, saved links, and one-tap link updates for expired URLs.
- **Built-in Auto-Updater**: Checks GitHub Releases automatically on launch (and manually in Settings) and installs new versions directly inside the app.

## Download

Grab the latest APK from [GitHub Releases](https://github.com/mkashif1000/Velox/releases/latest).

## Building from Source

```bash
./gradlew assembleRelease
```

Requires JDK 17 and Android SDK 34.
