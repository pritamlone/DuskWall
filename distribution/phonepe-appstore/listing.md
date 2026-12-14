# PhonePe App Store Listing — DuskWall

> Store metadata for publishing **DuskWall** (`com.duskwall.app`) on **PhonePe App Store** (formerly Indus Appstore).

---

## App Identity

| Field | Value |
| :--- | :--- |
| **App Title** | `DuskWall — Auto Light & Dark Wallpapers` |
| **Package Name** | `com.duskwall.app` |
| **Version** | `1.0.0` (`versionCode: 1`) |
| **Supported Android Versions** | Android 8.0 Oreo – Android 15 (`minSdk: 26`, `targetSdk: 35`) |
| **Primary Category** | Personalization / Customization |
| **Content Rating** | Everyone / Rated 3+ (All Ages) |
| **Pricing** | Free (No Ads, No In-App Purchases) |
| **Privacy Policy & Support URL** | `https://pritamlone.github.io/DuskWall/` |
| **Source Policy** | Proprietary — All Rights Reserved |

---

## Short Description (76 / 80 characters)

```text
Auto-switch Light & Dark static and live video wallpapers with OLED dimming.
```

---

## Full Description

**DuskWall** automatically pairs your **Light Mode** and **Dark Mode** wallpapers so your phone looks sharp all day and comfortable on your eyes at night—every time Android switches between Light and Dark theme.

Whether you prefer minimalist photos, crisp OLED art, or looping live video wallpapers, DuskWall handles switching silently and reliably with zero battery drain or intrusive permissions.

### Key Features

• **Automatic Light & Dark Wallpaper Switching**
Set one wallpaper for daytime (Light Mode) and another for nighttime (Dark Mode). Whenever Android schedules or toggles Dark Theme, DuskWall updates your wallpaper cleanly in under 300 ms.

• **Static Images & Live Video Wallpapers**
Pair high-resolution images in the **Static** studio, or set dual MP4 loops in the **Live** tab powered by hardware-accelerated playback (`DuskWallLiveService`).

• **OLED Dark Mode Dimming (0% – 60%)**
Apply a smooth, adjustable black dimming scrim onto your Dark Mode static or video wallpaper to reduce late-night glare and save battery on AMOLED / OLED screens.

• **Home Screen, Lock Screen, or Both**
Target your **Home Screen**, **Lock Screen**, or **Both** independently—Static Lock Screen updates never overwrite your active Home Screen live wallpaper.

• **Built-In Static & Live Editors**
- **Static Editor:** Crop & frame presets (`Fill`, `Screen Fit`, `9:16`, `16:9`), 90° rotation, horizontal/vertical flip, brightness, contrast, saturation, and background blur.
- **Live Video Editor:** Non-destructive start/end trim, pinch-to-zoom & pan framing, 4-way rotation (`0°`/`90°`/`180°`/`270°`), mirror flip, playback speed (`0.5x`–`1.25x`), smooth loop fade, and Battery Saver auto-pause.

• **Smart Muted Audio & Gesture Controls**
Live video wallpapers are muted by default so they never interrupt your music, reels, or calls. Optional audio settings let you enable sound with automatic muting on calls, media playback, Bluetooth/wired headsets, or Silent/Vibrate mode, plus double-tap home screen pause/play.

• **Folder Shuffle & Offline Local Library**
Link any device folder via Android's system document picker to shuffle a fresh wallpaper each time Light or Dark Mode activates, and manage past picks in **Saved → Local** with instant Favorites filters.

• **Quick Settings Tile & Home Screen Widget**
Check your active theme mode, shuffle folder wallpapers, or jump to Display Settings straight from Quick Settings or a Material 3 Home Screen widget.

---

### Privacy-First & Permission Transparency

DuskWall is built to work **100% locally** with zero analytics, zero ad SDKs, and zero account sign-in:

- **Zero Broad Storage Access:** Never requests `READ_EXTERNAL_STORAGE` or `MANAGE_EXTERNAL_STORAGE`. Uses Android's privacy-preserving **Photo Picker** and **Storage Access Framework** so DuskWall only reads the exact photos, videos, or folders you pick.
- **Wallpaper (`SET_WALLPAPER`):** Used strictly to apply your chosen Light/Dark wallpaper to Home or Lock Screen.
- **Boot Sync (`RECEIVE_BOOT_COMPLETED`):** Re-checks system Dark/Light mode after phone restarts so your wallpaper stays in sync.
- **Network (`INTERNET`, `ACCESS_NETWORK_STATE`):** Used only if optional Unsplash discovery is enabled via a proxy URL or your own personal Unsplash developer key (stored encrypted in Android Keystore). Without it, DuskWall operates completely offline.
- **Notifications (`POST_NOTIFICATIONS` — Optional):** Used only for background sync alerts if allowed during setup.

---

## Search Tags & Keywords

`dark mode wallpaper`, `auto change wallpaper`, `light and dark wallpaper`, `live video wallpaper`, `oled wallpaper`, `amoled dark wallpaper`, `theme aware wallpaper`, `lock screen wallpaper changer`, `home screen customization`, `minimalist wallpaper app`
