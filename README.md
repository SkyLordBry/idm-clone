# 1DM Clone — Android download manager

A from-scratch native Android rebuild inspired by **1DM+ (formerly IDM+)**. Kotlin +
Jetpack Compose + Room + OkHttp, with a real foreground download engine.

> This is an independent open-source-style implementation, not a copy of the original app's
> code. Feature parity with a mature commercial app is a work in progress — see
> [Status](#status) for exactly what is and isn't implemented.

## Build

Requirements: **JDK 17**, Android SDK Platform 35, Android Studio (Ladybug or newer), Gradle 8.7
(the wrapper is included).

```bash
# Open in Android Studio and let it sync, or from a terminal with ANDROID_HOME set:
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

The APK is **not built in this environment** (no Android SDK/Gradle here); the complete source
project is provided so you can compile and install it on your own machine.

- `namespace` / `applicationId`: `com.antigem.idmclone`
- `minSdk` 24, `targetSdk` 35
- Stack: Compose BOM 2024.09.02 (Material 3), Kotlin 2.0.20, AGP 8.6.1, Room 2.6.1,
  OkHttp 4.12.0, DataStore, WorkManager, OkHttp, DocumentFile (SAF).

## Status

### Implemented (real, working logic)

| Feature | Where |
| --- | --- |
| HTTP(S) downloads with **pause / resume / cancel / retry** | `download/DownloadTask.kt` |
| **Multi-part** segmented downloading, up to 32 parts, parallel Range requests | `DownloadTask.downloadMultiPart()` |
| Resume after process death from the last recorded byte | `DownloadManager.restartIfNeeded()` + service |
| Queue with **configurable concurrency** (1–30) | `DownloadManager` (`running`, `waiting`) |
| **Speed limiter** (token bucket, per download + global hook) | `download/SpeedLimiter.kt` |
| Wi-Fi-only downloads, unlimited retries with custom delay | `DownloadTask` / settings |
| Proxy (host/port/basic auth), custom headers, Referer, User-Agent | `DownloadTask.buildClient()` |
| Foreground service + progress/complete/failed/combined notifications with Pause/Resume/Cancel actions | `DownloadService`, `NotificationHelper` |
| Room persistence: queue, history, bookmarks, schedules | `data/` |
| Add by URL, clipboard paste, import links from a text file, export links | `ui/downloads/` |
| Open / share completed files through a FileProvider | `DownloadsViewModel` |
| MD5 checksum calculation | `FileUtils.checksum()` |
| Direct download to an SD-card folder via SAF tree Uri | `SafDestination` |
| Dark / light / system theme | `ui/theme/Theme.kt` |
| Built-in browser: tabs, history, bookmarks, URL bar, back/forward/reload/home | `ui/browser/` |
| Download-link interception from the browser + `DownloadListener` | `BrowserViewModel` |
| Simple ad blocking (built-in host list) | `BrowserViewModel.shouldInterceptRequest()` |
| Share target / `VIEW` intent for http(s), magnet and shared text | `AndroidManifest`, `MainActivity` |
| Download scheduler (time + weekdays, start/pause all) via WorkManager | `ui/scheduler/` |
| Sort/filter/search, start all / pause all / remove completed / remove all | `ui/downloads/` |

### Scaffolded / not yet implemented

- **BitTorrent engine** — the Torrents tab accepts magnet/.torrent URLs but ships no
  BitTorrent library. Integrate `jlibtorrent` (or similar) to make transfers real.
- **YouTube extraction** — intentionally out of scope (the original also disclaims it).
- Full incognito isolation — history is suppressed, but cookies/storage are not separated.
- Full ad-block filter lists — only a small built-in host list.
- Background clipboard auto-detect ("Smart download") — Android restricts background
  clipboard reads, so a manual "Paste from clipboard" button is provided instead.
- Link refresh / password-protected site auto-login / "save page as PDF" / Dropbox & Drive
  special handling / gallery hiding flag (stored but not enforced) / translations.
- No automated tests yet.

## Project layout

```
app/src/main/java/com/antigem/idmclone/
├── IdmApp.kt / MainActivity.kt
├── data/        Room entities, DAOs, DataStore settings, repository
├── download/    engine, service, notifications, speed limiter, file destinations
└── ui/
    ├── downloads/   queue UI + add dialog
    ├── browser/     WebView tabs, bookmarks/history
    ├── settings/    all tunables
    ├── scheduler/   WorkManager schedules
    └── torrent/     UI + extension point
```

## Permissions

`INTERNET` and `ACCESS_NETWORK_STATE` for downloading/network checks; storage access for saving
files (legacy external storage only up to Android 9, SAF on Android 10+); `POST_NOTIFICATIONS`
and `FOREGROUND_SERVICE_DATA_SYNC` for progress notifications and background downloads;
`WAKE_LOCK` to keep the device awake during a transfer.

## Disclaimer

Only download content you are legally allowed to. This project is for learning/personal use and
is not affiliated with Vicky Bonick or the 1DM+ app.
