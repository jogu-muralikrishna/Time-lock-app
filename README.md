# TimeLock (Android)

An Android app (Kotlin + Jetpack Compose) with a **real-time dynamic time-based PIN** and a **front-screen fingerprint unlock button**.

## Features
- **Real-Time Time PIN (`HHmm`)**: Automatically updates every minute to match the device clock (e.g. `12:01` -> `1201`). Supports both **12-hour** (`0905` for 9:05 PM) and **24-hour** (`2105`) modes.
- **Front-Screen Fingerprint Button**: Displays a fingerprint button directly on the front lock screen UI. Tapping it launches Android's `BiometricPrompt`, which authenticates using your phone's fingerprint sensor (including side-mounted power-button sensors).
- **Private Vault**: Stores private notes locally and supports auto-locking when the app moves to the background.

## How to Run on Your Android Mobile
1. Open **Android Studio** and select **Open** -> `TimeLockApp`.
2. Let Gradle sync and download dependencies.
3. Connect your Android phone via USB (with **USB Debugging** enabled) and click **Run** (or build an APK via **Build > Build Bundle(s) / APK(s) > Build APK(s)**).
