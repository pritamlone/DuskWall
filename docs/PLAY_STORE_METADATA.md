# Google Play Console Store Listing Draft — DuskWall

> **Status:** Pre-release draft. DuskWall is **not yet published on Google Play Store**.

## App Details
- **Planned Play Store Title:** `DuskWall: Theme-Aware Wallpapers`
- **Package Name:** `com.duskwall.app`
- **Category:** Personalization
- **Content Rating:** Everyone

---

## Short Description (80 chars max)
Pair Light and Dark wallpapers that switch automatically with your Android theme.

---

## Full Description
**DuskWall** keeps your home screen and lock screen in sync with your day. Pair one wallpaper for Light Mode and another for Dark Mode, and DuskWall automatically updates your wallpaper whenever Android switches system theme.

**Designed for effortless personalization:**
- **Light & Dark Pairing:** Assign separate wallpapers for daytime and nighttime with a clean split-card studio.
- **Dark Mode Dimming (0%–60%):** Gently dim your Dark Mode wallpaper with a real-time preview slider for comfortable late-night viewing.
- **Folder Shuffle Rotation:** Link any folder via Android's system document picker to rotate a fresh wallpaper each time Light or Dark Mode activates.
- **Home, Lock, or Both:** Choose exactly which screens DuskWall updates.
- **Quick Settings Tile & Home Widget:** Check your active theme state, shuffle a folder wallpaper, or jump straight to Android Display Settings from Quick Settings or your home screen.
- **Zero Storage Permissions:** DuskWall uses Android Photo Picker and Storage Access Framework, accessing only the photos and folders you explicitly choose.

*Optional Unsplash Integration:* When enabled via a configured server proxy or your own personal Unsplash developer Access Key, DuskWall lets you browse curated wallpapers, bookmark pairs locally, and credit photographers directly on Unsplash.

---

## Data Safety Declaration Summary

| Question | Answer | Notes |
|---|---|---|
| Does your app collect or share any user data? | **No** | DuskWall has no user accounts, analytics SDKs, crash telemetry SDKs, or ad networks. |
| Is data encrypted in transit? | **Yes** (if optional Unsplash discovery is enabled) | All Unsplash API / proxy requests use HTTPS. |
| Can users request data deletion? | **N/A (Local-only)** | All wallpaper URIs, bookmarks, and optional user-entered API keys are stored strictly on-device and deleted on uninstall or via Clear Slot / Clear Key. |
| Permissions Used | `SET_WALLPAPER`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` | Zero `READ_EXTERNAL_STORAGE`, `MANAGE_EXTERNAL_STORAGE`, `ACCESSIBILITY_SERVICE`, or `SYSTEM_ALERT_WINDOW`. |
