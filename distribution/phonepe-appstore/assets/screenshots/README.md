# PhonePe App Store Screenshots

Canonical portrait screenshots (`1376 × 2981` px PNGs) are stored cleanly once in [`docs/media/screenshots/`](../../../docs/media/screenshots/) to avoid duplicating binary assets in Git:

1. [`01-static.png`](../../../docs/media/screenshots/01-static.png) — **Static Studio:** Light/Dark paired slots, image editor entry, Home/Lock/Both selector, Dark Mode Dimming slider.
2. [`02-live.png`](../../../docs/media/screenshots/02-live.png) — **Live Engine:** Dual Light/Dark video wallpaper slots, Fill/Fit scaling, trim/crop/rotate/mirror, muted audio engine.
3. [`03-discover.png`](../../../docs/media/screenshots/03-discover.png) — **Discover (Optional):** Shown when `UNSPLASH_PROXY_BASE_URL` or user personal key is configured.
4. [`04-saved.png`](../../../docs/media/screenshots/04-saved.png) — **Saved Library:** Favorites filter & saved wallpaper cards.

> **Review Accuracy Note:** If submitting the default release APK *without* an `UNSPLASH_PROXY_BASE_URL` configured, **Discover** and **Saved → Unsplash** are automatically hidden in the live app. In that configuration, upload `01-static.png`, `02-live.png`, and screenshots of the **Saved → Local**, **Static Editor**, and **Live Audio Settings** screens from the shipped release APK so every uploaded screenshot matches the exact live UI seen by reviewers.
