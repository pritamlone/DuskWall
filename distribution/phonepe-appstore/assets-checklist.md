# PhonePe App Store — Assets & Submission Checklist

## 1. Creative Asset Specifications & Repository Locations

| Asset Type | Console Spec | Ready File / Source Reference | Notes |
| :--- | :--- | :--- | :--- |
| **App Icon** | `512 × 512` px, 32-bit PNG, max `1 MB`, no manual corner rounding | [`assets/icon/duskwall-store-icon-512.png`](assets/icon/duskwall-store-icon-512.png) | Unmasked full-bleed render matching `ic_launcher_background.xml` + `ic_launcher_foreground.xml` with motif centered inside safe area. |
| **Feature Graphic** | `1024 × 500` px PNG/JPEG (no alpha) | [`assets/feature-graphic/duskwall-feature-1024x500.png`](assets/feature-graphic/duskwall-feature-1024x500.png) | High-contrast dusk banner showcasing DuskWall wordmark and core capabilities. |
| **Phone Screenshots** | 2–8 screenshots (`JPEG` or opaque `PNG`, portrait 9:16 / mobile) | [`assets/screenshots/README.md`](assets/screenshots/README.md) → [`docs/media/screenshots/`](../../docs/media/screenshots/) | `01-static.png`, `02-live.png`, `03-discover.png`, `04-saved.png` (`1376 × 2981` px). See screenshot README note regarding optional Discover/Unsplash visibility. |
| **Promo Video** | Optional MP4 walkthrough / YouTube or direct upload | [`assets/promo-video/README.md`](assets/promo-video/README.md) → [`docs/media/duskwall-walkthrough.mp4`](../../docs/media/duskwall-walkthrough.mp4) | `1920 × 1080` H.264 MP4 (`53s`, fast-start). |

---

## 2. Pre-Submission Release Build & Verification Checklist

- [ ] **Build Signed Release APK / AAB cleanly from `main`:**
  ```bash
  ./gradlew testDebugUnitTest assembleRelease --no-daemon
  ```
  Verify output exists at:
  `app/build/outputs/apk/release/DuskWall-v1.0.0-release.apk`
  *(Optional bundle if requested by console: `./gradlew bundleRelease`)*
- [ ] **Verify APK Signature & Package Identity:**
  ```bash
  apksigner verify --verbose app/build/outputs/apk/release/DuskWall-v1.0.0-release.apk
  ```
  Confirm:
  - Package Name (`applicationId`): `com.duskwall.app`
  - `versionCode`: `1`
  - `versionName`: `1.0.0`
  - `minSdk`: `26` (Android 8.0+)
  - `targetSdk`: `35` (Android 15)
- [ ] **Audit Release Security & Permissions:**
  - Verify `BuildConfig.UNSPLASH_ACCESS_KEY == ""` in release builds (zero embedded static API keys).
  - Verify `AndroidManifest.xml` declares only `SET_WALLPAPER`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, and optional `POST_NOTIFICATIONS`.
  - Confirm zero restricted permissions (`READ_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, `AccessibilityService`, `SYSTEM_ALERT_WINDOW`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`).
- [ ] **On-Device Smoke Check on Physical Android Hardware:**
  - Fresh install `DuskWall-v1.0.0-release.apk` (`adb install -r`) and step through FTUX onboarding checklist.
  - Test Static Light/Dark selection, Dimming slider, and `Home` / `Lock` / `Both` isolation.
  - Test Live Video selection, trim/crop/rotate/mirror, and `DuskWallLiveService` theme switching.
  - Confirm **Discover** and **Saved → Unsplash** remain cleanly hidden in release builds when no `UNSPLASH_PROXY_BASE_URL` or custom user key is configured.

---

## 3. PhonePe App Store Developer Console Entry Steps

1. Sign in to the **PhonePe App Store Developer Console** (`https://developer.phonepeappstore.com/` or `https://developer.indusappstore.com/`).
2. Select **Create App / Add Application** and enter package `com.duskwall.app`.
3. Paste metadata from [`listing.md`](listing.md) / [`metadata.json`](metadata.json):
   - **App Name:** `DuskWall — Auto Light & Dark Wallpapers`
   - **Short Description:** `Auto-switch Light & Dark static and live video wallpapers with OLED dimming.`
   - **Full Description:** Copy from `listing.md`
   - **Category:** `Personalization`
   - **What's New (`v1.0.0`):** Copy from [`release-notes.txt`](release-notes.txt)
4. Set **Privacy Policy URL** to `https://pritamlone.github.io/DuskWall/` (or raw/blob link to [`docs/PRIVACY_POLICY.md`](../../docs/PRIVACY_POLICY.md)) and declare **Zero Personal Data Collection / No Ads / No IAP**.
5. Upload graphics from `distribution/phonepe-appstore/assets/icon/duskwall-store-icon-512.png`, `assets/feature-graphic/duskwall-feature-1024x500.png`, and selected screenshots from `docs/media/screenshots/`.
6. Upload signed `app/build/outputs/apk/release/DuskWall-v1.0.0-release.apk`, confirm content rating (**Everyone / 3+**), and submit for review.
