# DuskWall — Theme-Aware Light & Dark Wallpapers

> **Play Store Title:** `DuskWall: Theme-Aware Wallpapers`  
> **Package ID:** `com.duskwall.app`  
> **License:** Proprietary — All Rights Reserved ([LICENSE](LICENSE))

**DuskWall** is a privacy-first, Play Store–compliant Android wallpaper engine built with **Kotlin** and **Jetpack Compose (Material 3)**. It automatically pairs separate **Light Mode** and **Dark Mode** static images or live video wallpapers and switches them cleanly whenever Android changes system theme.

---

## Walkthrough Video

[![DuskWall App Walkthrough Preview](docs/media/walkthrough-preview.gif)](https://github.com/pritamlone/DuskWall/blob/main/docs/media/duskwall-walkthrough.mp4)

> Click the preview above to watch the full 1080p walkthrough video, or open [`docs/media/duskwall-walkthrough.mp4`](docs/media/duskwall-walkthrough.mp4) ([direct raw stream/download](https://github.com/pritamlone/DuskWall/raw/main/docs/media/duskwall-walkthrough.mp4)).

---

## Screenshots

| Static Tab | Live Tab | Discover Tab | Saved Library |
| :---: | :---: | :---: | :---: |
| <img src="docs/media/screenshots/01-static.png" width="210" alt="DuskWall Static tab" /> | <img src="docs/media/screenshots/02-live.png" width="210" alt="DuskWall Live tab" /> | <img src="docs/media/screenshots/03-discover.png" width="210" alt="DuskWall Discover tab" /> | <img src="docs/media/screenshots/04-saved.png" width="210" alt="DuskWall Saved tab" /> |

---

## Key Features

- **Dual Light & Dark Static Wallpapers (`Static`):**
  - Side-by-side Light and Dark wallpaper slots supporting Android Photo Picker (`PickVisualMedia`), single-file selection (`OpenDocument`), and random **Folder Shuffle** (`OpenDocumentTree`).
  - Built-in **Static Image Editor** (`Crop & Framing`, `Rotate 90°` steps, `Flip H/V`, `Brightness`, `Contrast`, `Saturation`, and `Background Blur`) plus a live **Dark Mode Dimming (`0%–60%`)** black scrim slider.
  - Pre-baked atomic PNG cache (`light_ready.tmp` -> `light_ready.png`) serialized through a single `Mutex` and `WorkManager` expedited sync so Light/Dark switches apply in <300 ms without rollbacks or OOM crashes.
- **Dual Light & Dark Live Video Wallpapers (`Live`):**
  - Custom `DuskWallLiveService` (`WallpaperService.Engine`) powered by **AndroidX Media3 (`ExoPlayer`)** + a unified **OpenGL ES `SurfaceTexture` renderer** (`VideoSurfaceGlRenderer`).
  - Non-destructive **Trim (start/end ms)**, **Pinch-Zoom & Pan Crop**, **4-way Rotation (`0°`/`90°`/`180°`/`270°`)**, and **Horizontal Mirror** per mode.
  - Playback speed (`0.5x`–`1.25x`), `Fill` / `Fit` scaling, OLED Dark dimming scrim, **Smooth Crossfade Loop**, **Battery Saver auto-pause**, and launcher **Double-Tap Pause/Resume**.
  - Strictly muted by default (`handleAudioFocus = false`), with optional smart **Live Audio** controls in Settings (volume slider + automatic mute during external media playback, Bluetooth/wired/speaker routing filters, and Silent/Vibrate mode).
- **Screen Target Isolation (`Home` | `Lock` | `Both`):**
  - Static mode isolates `FLAG_SYSTEM` and `FLAG_LOCK` writes cleanly—updating Lock Screen static wallpapers never overwrites an active Home Screen live wallpaper.
  - Live mode checks the exact active screen target before bypassing Android's `ACTION_CHANGE_LIVE_WALLPAPER` chooser.
- **System Integration & Reliability:**
  - **Quick Settings Tile (`DuskWallTileService`)** and **Jetpack Glance Home Screen Widget (`DuskWallWidget`)** for instant status checks, folder shuffle, and live-aware sync.
  - Guided **App Setup & Onboarding** flow and top-of-settings reliability checklist (`POST_NOTIFICATIONS` optional toggle, Battery optimization shortcut, Auto-Revoke shortcut, OEM Lock Screen Carousel check).
- **Optional Unsplash Discovery & Saved Library:**
  - Dual-mode key architecture: zero static developer API keys in `release` APKs. Automatically enables **Discover** and **Saved → Unsplash** only when a serverless proxy (`UNSPLASH_PROXY_BASE_URL` — see [`unsplash-proxy/`](unsplash-proxy/)), a `debug` `local.properties` key, or a user-entered personal key (encrypted via Android Keystore) is present.
  - Room-backed **Saved** history (`Local` + `Unsplash`) with quick `Favorite`, `Set Light`, `Set Dark`, and `Remove` actions, plus Unsplash photographer attribution with UTM links and download-location tracking.

---

## Privacy & Play Store Compliance

- **Zero invasive permissions:** Does **not** request `READ_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, `AccessibilityService`, `SYSTEM_ALERT_WINDOW`, or `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
- **Manifest permissions declared:** `SET_WALLPAPER`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, and optional `POST_NOTIFICATIONS`.
- All wallpaper URIs, transforms, and optional user keys stay strictly on-device. See [`docs/PRIVACY_POLICY.md`](docs/PRIVACY_POLICY.md) and [`docs/PLAY_STORE_METADATA.md`](docs/PLAY_STORE_METADATA.md).

---

## Tech Stack & Architecture

- **Language & Build:** Kotlin `2.1.10`, Android Gradle Plugin `8.8.2`, `minSdk 26`, `compileSdk 35`, `targetSdk 35`
- **UI:** Jetpack Compose, Material 3 (Edge-to-Edge, Dynamic Color), Navigation Compose, Coil 3
- **Architecture:** Clean Architecture + MVVM (`UI -> ViewModel -> UseCases -> Repository`)
- **Persistence:** Jetpack DataStore (Preferences), Room (`2.6.1` with KSP), Android Keystore AES encryption
- **Media & Background:** AndroidX Media3 ExoPlayer (`1.5.1`), OpenGL ES 2.0 `SurfaceTexture`, Jetpack WorkManager (`2.10.0`), Jetpack Glance (`1.1.1`)
- **Networking:** Retrofit (`2.11.0`), OkHttp (`4.12.0`), Kotlinx Serialization (`1.8.0`)

---

## Build & Local Setup

1. **Android SDK configuration:**
   Ensure `local.properties` points to your local Android SDK (`sdk.dir=...`). See [`local.properties.example`](local.properties.example).
2. **Optional Unsplash configuration:**
   - **Local Debug Testing:** Add `UNSPLASH_ACCESS_KEY=your_key` to gitignored `local.properties` (stripped automatically from `release` builds).
   - **Production Proxy:** Deploy [`unsplash-proxy/worker.js`](unsplash-proxy/worker.js) to Cloudflare Workers and set `UNSPLASH_PROXY_BASE_URL=https://your-worker.workers.dev/` in `local.properties`.
   - If neither is configured, release builds cleanly hide **Discover** and **Saved → Unsplash** while keeping all local **Static**, **Live**, and **Saved → Local** workflows active.
3. **Optional Release Signing:**
   Copy [`keystore.properties.example`](keystore.properties.example) to gitignored `keystore.properties` and configure your `.jks` path and credentials.
4. **Build & Test:**
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ./gradlew assembleRelease
   ```
   Release builds output a minified, resource-shrunk APK at `app/build/outputs/apk/release/DuskWall-v1.0.0-release.apk`.

---

## Copyright & License

**Copyright (c) 2026 Pritam Ramesh Lone. All Rights Reserved.**

This repository and its contents are strictly proprietary. No permission is granted to copy, modify, distribute, sublicense, or create derivative works from any source code or assets in this repository without prior written authorization from the Copyright Holder. See [`LICENSE`](LICENSE) for full terms.
