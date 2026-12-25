# Ribo Food & Drink Tracker

A private, offline Android app for manually organizing and tracking food and drink consumption.

## Highlights

- Kotlin, Jetpack Compose, Material 3, Navigation Compose, and MVVM
- Unlimited nested categories, products, and flavors, including quick creation during photo saving
- Global and per-item photo galleries with fullscreen swipe viewing
- `+1` / guarded `-1` recording with editable consumption history
- Custom CameraX experience with Solo and Duo modes, countdown, flash, camera switching, gallery import, preview, and local photo storage
- Weekly, monthly, and yearly hierarchical statistics with photo viewing
- Room persistence and a non-destructive database migration path
- DataStore preferences for appearance and camera settings
- Seven global presets, Midnight dark mode by default, custom colors, gradients, spacing, elevation, borders, and component rounding
- Samsung/Android themed-icon support through an adaptive monochrome icon layer
- No account, internet connection, cloud service, AI recognition, or automatic categorization

## Requirements

- Android 8.0 (API 26) or newer
- Android Studio with a current Android SDK, or JDK 21 and Gradle Wrapper

## Build

```bash
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

Run automated checks with:

```bash
./gradlew testDebugUnitTest lintRelease
```

Instrumentation tests require an Android emulator or connected device:

```bash
./gradlew connectedDebugAndroidTest
```

## Signed release build

Release signing is intentionally configured through environment variables so no signing key or password is stored in the repository:

```bash
export RIBO_KEYSTORE=/absolute/path/to/release.jks
export RIBO_STORE_PASSWORD='…'
export RIBO_KEY_ALIAS='…'
export RIBO_KEY_PASSWORD='…'
./gradlew assembleRelease
```

Keep the production keystore and credentials outside the repository and backed up securely. APK updates must use the same signing key.

## Installation

1. Download the APK from the latest GitHub Release.
2. Transfer it to an Android device.
3. Open it from Files and allow installation from that source if prompted.

Or with USB debugging:

```bash
adb install -r app-release.apk
```

## Testing

The project includes local unit tests for tracker logic and date boundaries, plus instrumentation tests for Room persistence, navigation, category expansion, CameraX Solo/Duo workflows, photos, statistics integration, and preferences persistence.

CameraX behavior is hardware-dependent. Devices without simultaneous front/rear support use the sequential Duo fallback. Physical-device testing is still recommended for OEM camera implementations and flash behavior.

## Privacy

All inventory records, events, appearance preferences, camera settings, and photos remain in the app's private device storage. The app does not upload user data.

## License

MIT — see [LICENSE](LICENSE).
