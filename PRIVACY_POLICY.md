# Privacy Policy — Smart Lock

**Effective Date:** December 5, 2026

Smart Lock respects your privacy. This policy explains what information the app accesses and how it is used.

## 1. Permissions Used on Your Device
- **Display Over Other Apps (`SYSTEM_ALERT_WINDOW`):** Used only to display the lock screen over the device wake screen or locked apps.
- **Usage Access (`PACKAGE_USAGE_STATS`):** Checked locally on your device to detect when a user-selected locked app is opened. Your app-usage history is never uploaded to any server.
- **Modify System Settings (`WRITE_SETTINGS`) & Set Wallpaper (`SET_WALLPAPER`):** Used only when you choose to set a ringtone or wallpaper from the app.
- **Notifications (`POST_NOTIFICATIONS`):** Keeps the background lock protection notification active.
- **Biometric (`USE_BIOMETRIC` / `USE_FINGERPRINT`):** Verified locally by Android's hardware keystore. Fingerprints are never read or stored by Smart Lock.

## 2. Local Data
Your PIN settings, locked app selections, custom wallpapers, and private notes are stored locally on your device and are never uploaded.

## 3. Basic Device Diagnostics
When the app opens, it sends basic non-personal device diagnostics (anonymous install ID, device model, Android version, screen resolution, battery level, RAM/storage stats, network type, and public IP address) to Firebase Realtime Database solely to measure active installs and compatibility.

## 4. Contact
For questions about this Privacy Policy, contact the developer via the GitHub repository:
https://github.com/jogu-muralikrishna/Time-lock-app
