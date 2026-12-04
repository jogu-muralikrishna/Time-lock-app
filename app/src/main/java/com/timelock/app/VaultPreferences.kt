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

    var vaultNotes: String
        get() = prefs.getString(
            KEY_NOTES,
            "Welcome to TimeLock!\n\nYour PIN automatically updates every minute to match the current time (e.g. 12:01 -> 1201)."
        ) ?: ""
        set(value) = prefs.edit().putString(KEY_NOTES, value).apply()

    companion object {
        private const val KEY_USE_24_HOUR = "use_24_hour"
        private const val KEY_AUTO_LOCK = "auto_lock"
        private const val KEY_NOTES = "vault_notes"
    }
}
