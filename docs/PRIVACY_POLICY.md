# Privacy Policy for DuskWall

**Effective Date:** December 11, 2026  
**App Name:** DuskWall: Theme-Aware Wallpapers (`com.duskwall.app`)

## 1. Overview
DuskWall is a privacy-first Android personalization utility that synchronizes your device wallpaper with Android's Light and Dark system themes. DuskWall does not collect, sell, rent, or share personal information.

## 2. Local Storage & Media Access
- **Zero Broad Storage Permissions:** DuskWall does not request `READ_EXTERNAL_STORAGE` or `MANAGE_EXTERNAL_STORAGE`.
- **Android Photo Picker & Folder Selection:** When you select a photo via Android Photo Picker or link a folder via Storage Access Framework (`OpenDocumentTree`), DuskWall accesses only the specific files or directory you explicitly grant.
- **On-Device Persistence:** Selected wallpaper files, folder URIs, dimming preferences, and bookmarked wallpapers are stored strictly locally on your device using Android Jetpack DataStore and Room.

## 3. Optional Network & Unsplash Requests
- If you enable or use the optional Unsplash integration (via a developer-configured HTTPS proxy or your own personal Unsplash Access Key), DuskWall sends search queries and image download requests over HTTPS to Unsplash or the configured proxy endpoint.
- If you enter a personal Unsplash Access Key, it is encrypted on-device using Android Keystore (`AES-256-GCM`) and is never transmitted to any third party other than Unsplash API requests you initiate.
- If neither a proxy nor a personal Access Key is configured, DuskWall operates 100% offline with your local photos and folders.

## 4. Third-Party SDKs & Analytics
DuskWall contains **no** advertising SDKs, behavioral tracking SDKs, or third-party analytics services.

## 5. Data Retention & Deletion
All preferences, local wallpaper copies, bookmarks, and encrypted keys remain on your device until you clear them in the app or uninstall DuskWall.

## 6. Contact
If you have questions about this Privacy Policy, open an issue at: `https://github.com/pritamlone/DuskWall/issues`
