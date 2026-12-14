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
    <img src="https://img.shields.io/badge/Release-v1.0.0_APK-9BB1FF?style=for-the-badge&logo=android&logoColor=0E1018&labelColor=181C2B" alt="Latest Release APK" />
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
  <img src="docs/media/walkthrough-preview.gif" alt="DuskWall App Walkthrough Preview — Click to open interactive video player with Play/Pause and progress bar controls" width="88%" />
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
    (<a href="https://github.com/pritamlone/DuskWall/raw/main/docs/media/duskwall-walkthrough.mp4">direct 1080p MP4 stream</a>).
  </sub>
</p>

</div>

---

<h2 id="screenshots">Screenshots</h2>

<table>
  <thead>
    <tr>
      <th align="center">Static Pairs</th>
      <th align="center">Live Video Engine</th>
      <th align="center">Discover <em>(Optional)</em></th>
      <th align="center">Local Library</th>
      <th align="center">OLED &amp; Cloud Vault</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><img src="docs/media/screenshots/01.jpeg" width="165" alt="DuskWall Dual Light and Dark Wallpapers screen" /></td>
      <td align="center"><img src="docs/media/screenshots/02.jpeg" width="165" alt="DuskWall Live Video Wallpapers screen" /></td>
      <td align="center"><img src="docs/media/screenshots/03.jpeg" width="165" alt="DuskWall Explore Curated Unsplash Images screen" /></td>
      <td align="center"><img src="docs/media/screenshots/04.jpeg" width="165" alt="DuskWall Organized Local and Cloud Library screen" /></td>
      <td align="center"><img src="docs/media/screenshots/05.jpeg" width="165" alt="DuskWall Curated OLED and Cloud Vault screen" /></td>
    </tr>
    <tr>
      <td align="center"><sub>Independent Light/Dark static slots, editor &amp; OLED dimming</sub></td>
      <td align="center"><sub>Muted dual video slots, Fill/Fit scaling, trim &amp; framing</sub></td>
      <td align="center"><sub>Curated Unsplash feeds when proxy or key is configured</sub></td>
      <td align="center"><sub>Saved Light/Dark local pairs &amp; Favorites filter</sub></td>
      <td align="center"><sub>Curated OLED &amp; Unsplash vault with attribution</sub></td>
    </tr>
  </tbody>
</table>

---

<h2 id="download-apk">Download APK</h2>

> Pre-built signed Android APKs are available directly through **GitHub Releases**:

| Build Variant | Recommended For | Download |
| :--- | :--- | :--- |
| **`DuskWall-v1.0.0-release.apk`** | **Daily use** — R8 minified, resource-shrunk, signed release build | [**Download Release APK**](https://github.com/pritamlone/DuskWall/releases/latest) |
| **`DuskWall-v1.0.0-debug.apk`** | **Testing & diagnostics** — Unminified debug build | [**Download Debug APK**](https://github.com/pritamlone/DuskWall/releases/latest) |

---

<h2 id="features">Features</h2>

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Automatic Light &amp; Dark Static Switcher</h3>
      <ul>
        <li><strong>Dual Theme Slots:</strong> Independent Light and Dark wallpapers via Android Photo Picker, Document Browser (<code>OpenDocument</code>), or Folder Shuffle (<code>OpenDocumentTree</code>).</li>
        <li><strong>Built-In Image Editor:</strong> Screen-fit/fill/aspect crop presets, <code>90°</code> rotation, horizontal &amp; vertical flip, brightness, contrast, saturation, and Gaussian background blur.</li>
        <li><strong>Dark Mode Dimming (0%–60%):</strong> Composited black scrim previewed in real time and baked directly into cached PNGs.</li>
        <li><strong>Sub-300 ms Atomic Sync:</strong> Pre-baked <code>.tmp</code> → <code>.png</code> cache serialized through a Kotlin <code>Mutex</code> and expedited <code>WorkManager</code> so theme switches never roll back.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Dual Live Video Wallpaper Engine (<code>DuskWallLiveService</code>)</h3>
      <ul>
        <li><strong>Media3 + OpenGL ES Surface:</strong> Smooth hardware-accelerated video playback with instant crossfades on Light ↔ Dark transitions.</li>
        <li><strong>Per-Mode Transform Editor:</strong> Start/end millisecond trim, pinch-to-zoom &amp; pan framing, 4-way rotation (<code>0°</code>/<code>90°</code>/<code>180°</code>/<code>270°</code>), and horizontal mirror.</li>
        <li><strong>Smart Playback &amp; Battery Guard:</strong> Speed pills (<code>0.5x</code>–<code>1.25x</code>), <code>Fill</code>/<code>Fit</code> scaling, Smooth Crossfade Loop, Battery Saver pause, and launcher double-tap pause/resume.</li>
        <li><strong>Audio-Safe Routing:</strong> Strictly muted by default (<code>handleAudioFocus = false</code>) with optional volume slider and auto-mute on external media, Bluetooth, wired headsets, or silent/vibrate.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Screen Isolation &amp; System Shortcuts</h3>
      <ul>
        <li><strong>Exact Target Control (<code>Home</code> | <code>Lock</code> | <code>Both</code>):</strong> Applying a Lock Screen static wallpaper strictly isolates <code>FLAG_LOCK</code> and preserves an active Home Screen live wallpaper.</li>
        <li><strong>Live-Aware Quick Actions:</strong> Quick Settings Tile (<code>DuskWallTileService</code>) and Jetpack Glance Widget (<code>DuskWallWidget</code>) refresh live wallpapers instead of overwriting them.</li>
        <li><strong>Reliability Checklist:</strong> First-launch onboarding and top-of-settings diagnostics for notifications, battery optimization, auto-revoke, and OEM Lock Screen carousels.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Saved Library &amp; Optional Discover</h3>
      <ul>
        <li><strong>Unified Saved Tab:</strong> Room-backed history for local images/videos with expandable <em>Favorites</em> pills and one-tap <em>Set Light</em> / <em>Set Dark</em> actions.</li>
        <li><strong>Zero-Key Release Protection:</strong> Release APKs contain zero hardcoded Unsplash developer keys. When no proxy or personal key is set, both <em>Discover</em> and <em>Saved → Unsplash</em> stay hidden.</li>
        <li><strong>Bring Your Own Key / Edge Proxy:</strong> Supports encrypted personal Unsplash keys (Android Keystore AES) or server-side proxy injection via <code>unsplash-proxy/</code>.</li>
      </ul>
    </td>
  </tr>
</table>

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

4. **Run Tests &amp; Build APKs**
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ./gradlew assembleRelease
   ```
   Outputs:
   - `app/build/outputs/apk/debug/DuskWall-v1.0.0-debug.apk`
   - `app/build/outputs/apk/release/DuskWall-v1.0.0-release.apk`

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
