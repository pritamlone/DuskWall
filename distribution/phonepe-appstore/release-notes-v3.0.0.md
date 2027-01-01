# DuskWall v3.0.0 — What's New & Fixed (PhonePe Appstore)

- **Liquid Glass Blur Toggle:** Switch between Normal Blur and a new frosted Liquid Glass Blur directly in the Live Video Editor's Tone tab—optimized for smooth 60fps playback across GPUs.
- **Faster Live Video Blur:** Rebuilt the OpenGL blur pipeline as a downsampled 3-pass separable Gaussian blur (~140x fewer YUV-to-RGB conversions per frame) with graceful fallback on older GPUs.
- **Independent Light & Dark Playback State:** Play/pause state and exact playback timestamps are now saved and restored separately for Light Mode and Dark Mode across theme switches, visibility/screen-off pauses, Battery Saver, and service restarts.
- **Live & Static Editor Parity:** Added Crop & Rotate (Fit, Fill, Free, 9:16, 16:9, 90° rotate, Flip H/V) and Tone & Blur (Brightness, Contrast, Saturation, Background Blur) to the Live Video Editor, and fixed the vertically stretched crop-preset pills bug and overflowing ratio chips.
- **Dedicated Settings Tab:** Promoted Settings to a clean bottom navigation tab with concise App Setup guidance, OEM battery hints, and flavor-clean About links.
- **Cross-Device & Inset Polish:** Improved edge-to-edge display cutout padding, multi-window/foldable wallpaper sizing, large font scaling (`heightIn` + `labelSmall`), keyboard (`imePadding`) support, and smoother tab/scroll transitions.
