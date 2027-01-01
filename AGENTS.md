# DuskWall — Agent Build & Install Rules

## Distribution Variants (4 Coexisting APKs)
`app/build.gradle.kts` defines `flavorDimensions += "distribution"` with two flavors (`github` and `phonepe`) and two build types (`debug` and `release`). Every variant has a unique `applicationId`, so all 4 coexist side-by-side on the same device while keeping `phonepeRelease` at `com.duskwall.app` for PhonePe Appstore compatibility:

| Variant | Application ID | App Label | Icon Tint | Output APK |
| :--- | :--- | :--- | :--- | :--- |
| `githubDebug` | `com.duskwall.app.github.debug` | `DuskWall (GH Debug)` | Muted slate/teal | `DuskWall-github-debug-<versionName>.apk` |
| `githubRelease` | `com.duskwall.app.github` | `DuskWall (GitHub)` | Warm amber/indigo | `DuskWall-github-release-<versionName>.apk` |
| `phonepeDebug` | `com.duskwall.app.debug` | `DuskWall (Debug)` | Muted slate/teal | `DuskWall-phonepe-debug-<versionName>.apk` |
| `phonepeRelease` | `com.duskwall.app` | `DuskWall` | Warm amber/indigo | `DuskWall-phonepe-release-<versionName>.apk` |

- `BuildConfig.DISTRIBUTION_CHANNEL` (`"github"` or `"phonepe"`) and `BuildConfig.ALLOW_GITHUB_SELF_UPDATE` isolate GitHub vs. PhonePe Appstore behavior.

## Build & Unit Test Command
Use OpenJDK 17 (`JAVA_HOME`) and build all 4 variants in one pass:

```bash
./gradlew :app:testGithubDebugUnitTest :app:testPhonepeDebugUnitTest :app:assembleGithubDebug :app:assembleGithubRelease :app:assemblePhonepeDebug :app:assemblePhonepeRelease --no-daemon
```

## ADB Install Rules (Strict `--user 0` Only)
- **Install strictly to the primary user (`--user 0`) only:**
  ```bash
  adb install -r --user 0 <path-to-apk>
  ```
- **Do NOT use `--user all`.** DuskWall is a wallpaper app and must not be installed in Private Space or secondary user profiles.
- **Never hardcode an ADB device serial.** Always let `adb` target the attached device (or ask the user if multiple devices are connected).
- If installation fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, **report the signature mismatch to the user before uninstalling** the existing package.
