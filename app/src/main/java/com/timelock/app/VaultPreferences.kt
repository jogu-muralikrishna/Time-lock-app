package com.timelock.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class VaultPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("timelock_prefs", Context.MODE_PRIVATE)

    var use24Hour: Boolean
        get() = prefs.getBoolean(KEY_USE_24_HOUR, false)
        set(value) = prefs.edit().putBoolean(KEY_USE_24_HOUR, value).apply()

    var autoLockOnBackground: Boolean
        get() = prefs.getBoolean(KEY_AUTO_LOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_LOCK, value).apply()

    var screenLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_LOCK_ENABLED, value).apply()

    var appLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, value).apply()

    var autoPromptBiometric: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PROMPT_BIOMETRIC, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_PROMPT_BIOMETRIC, value).apply()

    var hideFingerprint: Boolean
        get() = prefs.getBoolean(KEY_HIDE_FINGERPRINT, true)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_FINGERPRINT, value).apply()

    var fingerprintOnlyMode: Boolean
        get() = prefs.getBoolean(KEY_FINGERPRINT_ONLY_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_FINGERPRINT_ONLY_MODE, value).apply()

    var permissionPromptDismissed: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_PROMPT_DISMISSED, false)
        set(value) = prefs.edit().putBoolean(KEY_PERMISSION_PROMPT_DISMISSED, value).apply()

    var lastSeenReleaseDate: String
        get() = prefs.getString(KEY_LAST_RELEASE_DATE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_RELEASE_DATE, value).apply()

    fun getOrCreateInstallId(): String {
        val existing = prefs.getString(KEY_INSTALL_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_INSTALL_ID, created).apply()
        return created
    }

    fun saveLockWallpaper(context: Context, sourceUri: Uri): Boolean {
        return runCatching {
            val dest = File(context.filesDir, WALLPAPER_FILE_NAME)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun saveLockWallpaperFromUrl(context: Context, imageUrl: String): Boolean {
        return runCatching {
            val dest = File(context.filesDir, WALLPAPER_FILE_NAME)
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SmartLockAndroid/1.0")
                connectTimeout = 8000
                readTimeout = 8000
            }
            conn.inputStream.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            }
            conn.disconnect()
            true
        }.getOrDefault(false)
    }

    fun loadLockWallpaperBitmap(context: Context): Bitmap? {
        val file = File(context.filesDir, WALLPAPER_FILE_NAME)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun clearLockWallpaper(context: Context) {
        runCatching {
            val file = File(context.filesDir, WALLPAPER_FILE_NAME)
            if (file.exists()) file.delete()
        }
    }

    var lockedPackages: Set<String>
        get() = prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, value.toSet()).apply()

    fun getAppCustomPins(): Map<String, String> {
        val raw = prefs.getStringSet(KEY_APP_CUSTOM_PINS, emptySet()) ?: emptySet()
        val result = HashMap<String, String>()
        for (entry in raw) {
            val idx = entry.lastIndexOf('|')
            if (idx > 0 && idx < entry.length - 1) {
                result[entry.substring(0, idx)] = entry.substring(idx + 1)
            }
        }
        return result
    }

    fun getPinForApp(packageName: String?): String? {
        if (packageName == null) return null
        return getAppCustomPins()[packageName]
    }

    fun setCustomPinForApps(packages: Set<String>, pin: String?) {
        val map = getAppCustomPins().toMutableMap()
        val locked = lockedPackages.toMutableSet()
        for (pkg in packages) {
            locked.add(pkg)
            if (pin.isNullOrBlank()) {
                map.remove(pkg)
            } else {
                map[pkg] = pin
            }
        }
        saveCustomPinsMap(map)
        lockedPackages = locked
    }

    fun removeCustomPinForApp(packageName: String) {
        val map = getAppCustomPins().toMutableMap()
        if (map.remove(packageName) != null) {
            saveCustomPinsMap(map)
        }
    }

    private fun saveCustomPinsMap(map: Map<String, String>) {
        val encoded = map.entries.map { "${it.key}|${it.value}" }.toSet()
        prefs.edit().putStringSet(KEY_APP_CUSTOM_PINS, encoded).apply()
    }

    var vaultNotes: String
        get() = prefs.getString(
            KEY_NOTES,
            "Welcome to TimeLock!\n\nYour PIN automatically updates every minute to match the current time (e.g. 12:01 -> 1201)."
        ) ?: ""
        set(value) = prefs.edit().putString(KEY_NOTES, value).apply()

    fun isServiceNeeded(): Boolean = screenLockEnabled || (appLockEnabled && lockedPackages.isNotEmpty())

    companion object {
        private const val KEY_USE_24_HOUR = "use_24_hour"
        private const val KEY_AUTO_LOCK = "auto_lock"
        private const val KEY_SCREEN_LOCK_ENABLED = "screen_lock_enabled"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_AUTO_PROMPT_BIOMETRIC = "auto_prompt_biometric"
        private const val KEY_HIDE_FINGERPRINT = "hide_fingerprint"
        private const val KEY_FINGERPRINT_ONLY_MODE = "fingerprint_only_mode"
        private const val KEY_PERMISSION_PROMPT_DISMISSED = "permission_prompt_dismissed"
        private const val KEY_LAST_RELEASE_DATE = "last_release_date"
        private const val KEY_INSTALL_ID = "install_id"
        private const val WALLPAPER_FILE_NAME = "lock_wallpaper.jpg"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
        private const val KEY_APP_CUSTOM_PINS = "app_custom_pins"
        private const val KEY_NOTES = "vault_notes"
    }
}
