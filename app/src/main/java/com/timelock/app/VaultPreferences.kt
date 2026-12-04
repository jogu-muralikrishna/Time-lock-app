package com.timelock.app

import android.content.Context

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

    var fingerprintEnabled: Boolean
        get() = prefs.getBoolean(KEY_FINGERPRINT_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_FINGERPRINT_ENABLED, value).apply()

    var fingerprintOnlyMode: Boolean
        get() = prefs.getBoolean(KEY_FINGERPRINT_ONLY_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_FINGERPRINT_ONLY_MODE, value).apply()

    var permissionPromptDismissed: Boolean
        get() = prefs.getBoolean(KEY_PERMISSION_PROMPT_DISMISSED, false)
        set(value) = prefs.edit().putBoolean(KEY_PERMISSION_PROMPT_DISMISSED, value).apply()

    var lockedPackages: Set<String>
        get() = prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, value.toSet()).apply()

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
        private const val KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"
        private const val KEY_FINGERPRINT_ONLY_MODE = "fingerprint_only_mode"
        private const val KEY_PERMISSION_PROMPT_DISMISSED = "permission_prompt_dismissed"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
        private const val KEY_NOTES = "vault_notes"
    }
}
