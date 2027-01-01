<div align="center">

<img src="docs/media/duskwall-banner.png" alt="DuskWall — Theme-Aware Light & Dark Wallpaper Engine" width="100%" />

<br /><br />

<img src="docs/media/duskwall-icon.png" alt="DuskWall App Icon" width="76" />

<h1>DuskWall — Automatic Light &amp; Dark Mode Wallpaper App for Android</h1>

<p>
  <strong>An Android dark mode wallpaper app and automatic light and dark mode wallpaper switcher built with Kotlin &amp; Jetpack Compose</strong>
</p>

<p>
  <a href="https://github.com/pritamlone/DuskWall/releases/latest">
    <img src="https://img.shields.io/badge/Release-v3.0.0_APK-9BB1FF?style=for-the-badge&logo=android&logoColor=0E1018&labelColor=181C2B" alt="Latest Release APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B_(API_26–35)-F5B971?style=for-the-badge&labelColor=181C2B" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=181C2B" alt="Kotlin 2.1.10" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white&labelColor=181C2B" alt="Jetpack Compose Material 3" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-All_Rights_Reserved-E57373?style=for-the-badge&labelColor=181C2B" alt="Proprietary — All Rights Reserved" />
  </a>
</p>

<p>
  <em>Available as a direct Android APK release on <a href="https://github.com/pritamlone/DuskWall/releases">GitHub Releases</a>.</em>
</p>

<p>
  <a href="#walkthrough">Walkthrough</a> •
  <a href="#screenshots">Screenshots</a> •
  <a href="#download-apk">Download APK</a> •
  <a href="#features">Features</a> •
  <a href="#privacy--architecture">Privacy &amp; Architecture</a> •
  <a href="#build-from-source">Build</a> •
  <a href="#credits">Credits</a> •
  <a href="#license">License</a>
</p>

</div>

---

## Overview

**DuskWall** (`com.duskwall.app`) is a privacy-first **Android dark mode wallpaper app** and **automatic light and dark mode wallpaper switcher** built with **Kotlin & Jetpack Compose**. It pairs distinct **Light Mode** and **Dark Mode** static images—or powers a **dual live video wallpaper engine**—and switches your Home and Lock screen wallpapers automatically whenever Android toggles system theme.

Designed as a responsive **Jetpack Compose wallpaper engine**, DuskWall pairs high-contrast **OLED wallpaper** dimming (`0%–60%`) with zero invasive storage permissions, pre-baking static bitmaps atomically and rendering live videos smoothly via **Media3 ExoPlayer** and OpenGL ES.

---

<h2 id="walkthrough">Walkthrough</h2>

<div align="center">

<a href="https://pritamlone.github.io/DuskWall/#walkthrough">
  <img src="docs/media/walkthrough-preview.gif" alt="DuskWall App Walkthrough Preview — Click to open interactive video player with Play/Pause and progress bar controls" width="250" />
</a>

<p>
  <a href="https://pritamlone.github.io/DuskWall/#walkthrough">
    <img src="https://img.shields.io/badge/Watch_Interactive_Video-Play_%2F_Pause_%26_Seek_Controls-9BB1FF?style=for-the-badge&logo=youtube&logoColor=F5B971&labelColor=181C2B" alt="Watch Interactive Walkthrough Video" />
  </a>
</p>

<p>
  <sub>
    Open the <a href="https://pritamlone.github.io/DuskWall/#walkthrough"><strong>Interactive Walkthrough Player</strong></a> for full <strong>Play / Pause, Progress Bar Scrubbing, ±5s Skip, and Speed Controls</strong>, or open
    <a href="https://github.com/pritamlone/DuskWall/blob/main/docs/media/duskwall-walkthrough.mp4"><code>docs/media/duskwall-walkthrough.mp4</code></a>
    (<a href="https://github.com/pritamlone/DuskWall/raw/main/docs/media/duskwall-walkthrough.mp4">direct MP4 stream, 23 MB</a>).
  </sub>
</p>

</div>

---

<h2 id="screenshots">Screenshots</h2>

<p align="center">
  <a href="docs/media/screenshots/01.png"><img src="docs/media/screenshots/01.png" width="155" alt="DuskWall Static tab Light and Dark wallpaper switcher preview" /></a>
  <a href="docs/media/screenshots/02.png"><img src="docs/media/screenshots/02.png" width="155" alt="DuskWall Live Video Wallpapers Light and Dark dual engine preview" /></a>
  <a href="docs/media/screenshots/03.png"><img src="docs/media/screenshots/03.png" width="155" alt="DuskWall Unified Saved Library Light and Dark themes preview" /></a>
  <a href="docs/media/screenshots/04.png"><img src="docs/media/screenshots/04.png" width="155" alt="DuskWall Quick Favorites Filter in Saved library preview" /></a>
</p>

1. **Static Pairs** — Independent Light/Dark static slots, built-in image editor, target selector (`Home`, `Lock`, `Both`), and OLED dimming.
2. **Live Video Engine** — Battery-safe muted dual video slots, `Fill` / `Fit` scaling, trim, framing, and audio routing.
3. **Unified Saved Library** — Saved history for local static images and live videos with instant `Set Light` and `Set Dark` actions.
4. **Quick Favorites Filter** — One-tap expandable *Favorites* drawer to jump straight to preferred Light and Dark wallpapers.

---

<h2 id="download-apk">Download APK</h2>

> Pre-built signed Android APKs are available directly through **GitHub Releases**:

| APK Release | Recommended For |
| :--- | :--- |
| [**`DuskWall-github-release-3.0.0.apk`**](https://github.com/pritamlone/DuskWall/releases/latest/download/DuskWall-github-release-3.0.0.apk) | **Daily use (GitHub)** — R8-shrunk, signed release with GitHub update checks |
| [**`DuskWall-github-debug-3.0.0.apk`**](https://github.com/pritamlone/DuskWall/releases/latest/download/DuskWall-github-debug-3.0.0.apk) | **Testing (GitHub)** — Unminified debug build (side-by-side install) |
| [**`DuskWall-phonepe-release-3.0.0.apk`**](https://github.com/pritamlone/DuskWall/releases/latest/download/DuskWall-phonepe-release-3.0.0.apk) | **PhonePe Appstore** — R8-shrunk, signed store release (`com.duskwall.app`) |
| [**`DuskWall-phonepe-debug-3.0.0.apk`**](https://github.com/pritamlone/DuskWall/releases/latest/download/DuskWall-phonepe-debug-3.0.0.apk) | **Testing (PhonePe)** — Unminified debug build (side-by-side install) |
| [**`SHA256SUMS.txt`**](https://github.com/pritamlone/DuskWall/releases/latest/download/SHA256SUMS.txt) | **Verification** — SHA-256 checksums for all artifacts |

---

<h2 id="features">Features</h2>

### Automatic Light &amp; Dark Static Switcher
- **Dual Theme Slots:** Independent Light and Dark wallpapers via Android Photo Picker, Document Browser (`OpenDocument`), or Folder Shuffle (`OpenDocumentTree`).
- **Built-In Image Editor:** Screen-fit/fill/aspect crop presets, `90°` rotation, horizontal &amp; vertical flip, brightness, contrast, saturation, and Gaussian background blur.
- **Dark Mode Dimming (`0%–60%`):** Composited black scrim previewed in real time and baked directly into cached PNGs.
- **Sub-300 ms Atomic Sync:** Pre-baked `.tmp` → `.png` cache serialized through a Kotlin `Mutex` and expedited `WorkManager` so theme switches never roll back.

### Dual Live Video Wallpaper Engine (`DuskWallLiveService`)
- **Media3 + OpenGL ES Surface:** Smooth hardware-accelerated video playback with instant crossfades on Light ↔ Dark transitions.
- **Per-Mode Transform Editor:** Start/end millisecond trim, pinch-to-zoom &amp; pan framing, 4-way rotation (`0°` / `90°` / `180°` / `270°`), and horizontal mirror.
- **Smart Playback &amp; Battery Guard:** Speed pills (`0.5x`–`1.25x`), `Fill` / `Fit` scaling, Smooth Crossfade Loop, Battery Saver pause, and launcher double-tap pause/resume.
- **Audio-Safe Routing:** Strictly muted by default (`handleAudioFocus = false`) with optional volume slider and auto-mute on external media, Bluetooth, wired headsets, or silent/vibrate.

### Screen Isolation &amp; System Shortcuts
- **Exact Target Control (`Home` | `Lock` | `Both`):** Applying a Lock Screen static wallpaper strictly isolates `FLAG_LOCK` and preserves an active Home Screen live wallpaper.
- **Live-Aware Quick Actions:** Quick Settings Tile (`DuskWallTileService`) and Jetpack Glance Widget (`DuskWallWidget`) refresh live wallpapers instead of overwriting them.
- **Reliability Checklist:** First-launch onboarding and top-of-settings diagnostics for notifications, battery optimization, auto-revoke, and OEM Lock Screen carousels.

### Saved Library &amp; Optional Discover
- **Unified Saved Tab:** Room-backed history for local images/videos with expandable *Favorites* pills and one-tap *Set Light* / *Set Dark* actions.
- **Zero-Key Release Protection:** Release APKs contain zero hardcoded Unsplash developer keys. When no proxy or personal key is set, both *Discover* and *Saved → Unsplash* stay hidden.
- **Bring Your Own Key / Edge Proxy:** Supports encrypted personal Unsplash keys (Android Keystore AES) or server-side proxy injection via `unsplash-proxy/`.

---

<h2 id="privacy--architecture">Privacy &amp; Architecture</h2>

### Privacy-First Design
- **Zero Restricted Permissions:** Does **not** request `READ_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, `AccessibilityService`, `SYSTEM_ALERT_WINDOW`, or `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
- **Minimal Manifest Scope:** Declares only `SET_WALLPAPER`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, and optional `POST_NOTIFICATIONS`.
- **100% On-Device State:** All URIs, transforms, bookmarks, and optional encrypted keys stay strictly local on your device. See [`docs/PRIVACY_POLICY.md`](docs/PRIVACY_POLICY.md).

### Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Language &amp; Build** | Kotlin `2.1.10`, Android Gradle Plugin `8.8.2`, `minSdk 26`, `compileSdk 35`, `targetSdk 35` |
| **UI &amp; Navigation** | Jetpack Compose, Material 3 (Edge-to-Edge, Dynamic Color), Navigation Compose, Coil 3 |
| **Architecture** | Clean Architecture + MVVM (`UI → ViewModel → UseCases → Repository`), `SavedStateHandle`, `Mutex` |
| **Media &amp; Graphics** | AndroidX Media3 ExoPlayer (`1.5.1`), OpenGL ES `SurfaceTexture` Renderer, Canvas Bitmap Pipeline |
| **Persistence &amp; Async** | Jetpack DataStore (Preferences), Room (`2.6.1` + KSP), Android Keystore, WorkManager (`2.10.0`), Glance (`1.1.1`) |
| **Networking** | Retrofit (`2.11.0`), OkHttp (`4.12.0`), Kotlinx Serialization (`1.8.0`), Cloudflare Worker edge proxy (`unsplash-proxy/`) |

---

<h2 id="build-from-source">Build from Source</h2>

1. **Configure Android SDK**
   Verify `local.properties` points to your Android SDK (`sdk.dir=...`). See [`local.properties.example`](local.properties.example).

2. **Optional: Enable Unsplash Discovery**
   - *Local debug only:* add `UNSPLASH_ACCESS_KEY=your_key` to gitignored `local.properties` (automatically stripped in `release` builds).
   - *Production proxy:* deploy [`unsplash-proxy/worker.js`](unsplash-proxy/worker.js) to Cloudflare Workers and set `UNSPLASH_PROXY_BASE_URL=https://your-worker.workers.dev/` in `local.properties`.

3. **Optional: Release Signing**
   Copy [`keystore.properties.example`](keystore.properties.example) to gitignored `keystore.properties` and set your `.jks` path and passwords.

4. **Run Tests &amp; Build All 4 APKs**
   ```bash
   ./gradlew :app:testGithubDebugUnitTest :app:testPhonepeDebugUnitTest \
     :app:assembleGithubDebug :app:assembleGithubRelease \
     :app:assemblePhonepeDebug :app:assemblePhonepeRelease --no-daemon
   ```
   Outputs:
   - `app/build/outputs/apk/github/debug/DuskWall-github-debug-3.0.0.apk`
   - `app/build/outputs/apk/github/release/DuskWall-github-release-3.0.0.apk`
   - `app/build/outputs/apk/phonepe/debug/DuskWall-phonepe-debug-3.0.0.apk`
   - `app/build/outputs/apk/phonepe/release/DuskWall-phonepe-release-3.0.0.apk`

---

<h2 id="credits">Credits &amp; Open-Source Acknowledgments</h2>

**DuskWall** (`com.duskwall.app`) is designed and built by **Pritam Ramesh Lone** ([`@pritamlone`](https://github.com/pritamlone)). We gratefully acknowledge the following open-source libraries, toolchains, and services used to build and test DuskWall (all open-source dependencies remain under their respective upstream licenses):

| Project / Tool | Authors / Maintainers | Purpose in DuskWall | License |
| :--- | :--- | :--- | :--- |
| [**Kotlin**, **Compose Compiler**, **Kotlinx Serialization**, &amp; **Coroutines Test**](https://github.com/JetBrains/kotlin) | [JetBrains](https://github.com/JetBrains) | Core language (`2.1.10`), JSON DTO serialization (`1.8.0`), coroutine unit testing (`1.10.1`) | Apache-2.0 |
| [**Android Gradle Plugin (`8.8.2`)** &amp; **Android SDK (`compileSdk 35`)**](https://developer.android.com/build) | Google / Android | Build system, R8 shrinking, resource optimization, Edge-to-Edge APIs | Apache-2.0 |
| [**KSP (Kotlin Symbol Processing)**](https://github.com/google/ksp) | Google | Annotation processing for Room database (`2.1.10-1.0.31`) | Apache-2.0 |
| [**Jetpack Compose BOM (`2025.02.00`)**, **Material 3**, &amp; **Material Icons Extended**](https://developer.android.com/compose) | Google / Android Jetpack | Declarative UI, Dynamic Color theming, Material iconography | Apache-2.0 |
| [**AndroidX Core KTX**, **Activity Compose**, **Lifecycle**, &amp; **Navigation Compose**](https://github.com/androidx/androidx) | Google / Android Jetpack | Modern activity/lifecycle/ViewModel (`SavedStateHandle`) &amp; screen navigation | Apache-2.0 |
| [**AndroidX DataStore**, **Room (`2.6.1`)**, **WorkManager (`2.10.0`)**, **DocumentFile**, &amp; **Glance (`1.1.1`)**](https://github.com/androidx/androidx) | Google / Android Jetpack | Local preferences, bookmark/history SQLite DB, expedited background sync, SAF folders, app widget | Apache-2.0 |
| [**AndroidX Media3 / ExoPlayer (`1.5.1`)**](https://github.com/androidx/media) | Google / Android Media Team | Hardware-accelerated video decoding &amp; `WallpaperService` playback | Apache-2.0 |
| [**Coil 3 (`coil-compose`, `coil-network-okhttp`, `3.1.0`)**](https://github.com/coil-kt/coil) | Colin White &amp; Coil Contributors | Asynchronous image loading &amp; caching | Apache-2.0 |
| [**Retrofit (`2.11.0`)** &amp; **OkHttp (`4.12.0`)**](https://github.com/square/retrofit) | [Square, Inc.](https://github.com/square) | Type-safe HTTPS client &amp; Kotlinx Serialization converter (`converter-kotlinx-serialization`, `logging-interceptor`) | Apache-2.0 |
| [**JUnit 4 (`4.13.2`)**](https://github.com/junit-team/junit4) | JUnit Team | JVM unit test runner | EPL-1.0 |
| [**Unsplash API**](https://unsplash.com/developers) &amp; [**Cloudflare Workers**](https://workers.cloudflare.com/) | Unsplash &amp; Cloudflare | Optional photography discovery with photographer attribution &amp; serverless proxy template (`unsplash-proxy/`) | Unsplash API Guidelines |

---

<h2 id="license">Copyright &amp; License</h2>

> **Copyright © 2026 Pritam Ramesh Lone. All Rights Reserved.**

This repository and all source code, binaries, UI designs, graphics, media assets, and documentation are strictly **proprietary**. No permission is granted to copy, reproduce, modify, distribute, sublicense, or create derivative works—in whole or in part—without prior written authorization from the Copyright Holder. See [`LICENSE`](LICENSE) for full terms.
