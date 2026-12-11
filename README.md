# READERv1

A Kotatsu-inspired manga and manhwa reader for Android built with Kotlin and Jetpack Compose, featuring a **pitch-black AMOLED + Liquid Glass** aesthetic and subtle *Omniscient Reader's Viewpoint* `[System]` UI accents.

## Features

- **AMOLED + Customizable Themes:** Pitch-black `#000000` canvas, selectable accent palettes (`Void & Glow`, `Star Stream`, `Crimson`, `Emerald`, `Amethyst`, `Material You`), adjustable Liquid Glass intensity (Haze blur on Android 12+ with clean translucent fallback).
- **Library & Progress Tracking:** 4-column library grid with circular reading-progress meters, category tabs (`All`, `Reading`, `Plan to Read`, `Completed`), Play button resume, auto-marking prior chapters read, SQLite history & bookmarks, and **Fourth Wall** incognito reading mode.
- **Reader Modes & Image Quality:** Webtoon vertical strip, Page LTR, and Page RTL modes, quality selector (`Max Quality`, `Medium`, `Data Saver`), and per-page/per-chapter bookmarking.
- **Sources & Mihon Extensions:**
  - Built-in sources: `MangaDex`, `WeebCentral`, `MangaPill`, plus local `.cbz` / folder SAF archive import.
  - Global search across all enabled sources with persistent search history.
  - In-app Mihon/Keiyoushi extension repo sync (`index.pb` / JSON repos) and sandboxed DEX loading without Android package installer prompts.
- **Alerts & Self-Updater:** Built-in chapter update alerts and GitHub Releases updater targeting `Alone-Mods/Reader`.

## Tech Stack

- **Language:** Kotlin (JVM 17)
- **UI:** Jetpack Compose, Material 3, Haze glassmorphism, Coil
- **Networking:** OkHttp 5 (`brotli`, `zstd`, `dnsoverhttps`), Jsoup, `kotlinx-serialization` (JSON + Protobuf)
- **Min SDK:** 26 (Android 8.0) | **Target / Compile SDK:** 35

## Building

```powershell
# Debug build
.\gradlew.bat assembleDebug

# Release build (requires keystore.properties copied from keystore.properties.example for signing)
.\gradlew.bat assembleRelease
```

## Releases

Create a `keystore.properties` locally from `keystore.properties.example` (never commit `.jks`, `.keystore`, or `keystore.properties`), build `assembleRelease`, and attach the signed `.apk` to a non-prerelease GitHub Release tag (e.g. `v0.1.0`) so the in-app updater can detect it.
