# TimeLock (Android)

An Android app (Kotlin + Jetpack Compose) featuring a **real-time dynamic time-based PIN**, **Real-Time Screen Lock**, **App Lock** for installed apps, and a **front-screen animated fingerprint scanner**.

## Features
- **Real-Time Time PIN (`HHmm`)**: Automatically updates every minute to match the device clock (e.g. `12:01` -> `1201`). Supports both **12-hour** (`0905` for 9:05 PM) and **24-hour** (`2105`) modes.
- **Real-Time Screen Lock**: Uses a foreground service (`TimeLockService`) and `Display over other apps` permission to show the TimeLock screen when your phone wakes up.
- **App Lock ("Apps" tab)**: Uses `Usage Access` + `Display over other apps` permissions to lock any selected installed app with the real-time Time PIN or fingerprint.
- **Front-Screen Fingerprint Scanner**: Displays a pulsing in-display style fingerprint scanner on the front of the lock screen (with optional auto-prompt). Tapping it launches Android's `BiometricPrompt` to authenticate with your device's fingerprint sensor (including side-mounted power-button sensors).
- **Private Vault**: Stores private notes locally and supports auto-locking when the app moves to the background.

> **Android Hardware & OS Notes**:
> - Android does not allow third-party apps to replace the system's built-in lockscreen PIN, so Real-Time Screen Lock operates as a custom lock screen overlay on wake.
> - On devices with a **side-mounted** hardware fingerprint sensor, tapping the front on-screen scanner opens the system biometric prompt, which still reads your finger on the physical side sensor.

## How to Run on Your Android Mobile
1. Open **Android Studio** and select **Open** -> `Time-lock-app-main`.
2. Let Gradle sync and download dependencies, or push to GitHub to build `app-debug.apk` via `.github/workflows/build-apk.yml`.
3. Install the APK on your phone, unlock TimeLock with the current time PIN, and grant **Display Over Other Apps**, **Usage Access**, and **Notifications** in the **Protection** tab.
