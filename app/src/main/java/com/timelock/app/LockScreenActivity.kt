package com.timelock.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity

class LockScreenActivity : FragmentActivity() {

    private var mode: String = MODE_SCREEN_LOCK
    private var lockedPackage: String? = null
    private var unlockedThisActivity: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockWindow()
        readExtras(intent)

        val prefs = VaultPreferences(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var biometricError by remember { mutableStateOf<String?>(null) }
                val biometricStatus = remember { BiometricHelper.checkAvailability(this) }

                val appLabel = remember(lockedPackage, mode) {
                    if (mode == MODE_APP_LOCK && lockedPackage != null) {
                        "Locked App: ${AppListHelper.getAppLabel(this, lockedPackage!!)}"
                    } else {
                        "Screen Locked"
                    }
                }

                fun completeUnlock() {
                    unlockedThisActivity = true
                    if (mode == MODE_SCREEN_LOCK) {
                        TimeLockService.screenUnlockedThisSession = true
                    } else if (mode == MODE_APP_LOCK && lockedPackage != null) {
                        TimeLockService.temporarilyUnlockedPackage = lockedPackage
                    }
                    TimeLockService.isLockActivityVisible = false
                    finish()
                }

                // Prevent Back button from bypassing the lock screen
                BackHandler {
                    if (mode == MODE_APP_LOCK) {
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        startActivity(homeIntent)
                        TimeLockService.isLockActivityVisible = false
                        finish()
                    }
                }

                // Auto-trigger biometric prompt when lock screen opens if enabled
                LaunchedEffect(Unit) {
                    if (prefs.fingerprintEnabled &&
                        (prefs.autoPromptBiometric || prefs.fingerprintOnlyMode) &&
                        biometricStatus == BiometricStatus.Available
                    ) {
                        BiometricHelper.showPrompt(
                            activity = this@LockScreenActivity,
                            onSuccess = { completeUnlock() },
                            onError = { error -> biometricError = error }
                        )
                    }
                }

                val customPinForApp = remember(lockedPackage, mode) {
                    if (mode == MODE_APP_LOCK) prefs.getPinForApp(lockedPackage) else null
                }

                LockScreen(
                    use24Hour = prefs.use24Hour,
                    biometricStatus = biometricStatus,
                    subtitleLabel = appLabel,
                    fingerprintEnabled = prefs.fingerprintEnabled,
                    fingerprintOnlyMode = prefs.fingerprintOnlyMode,
                    expectedCustomPin = customPinForApp,
                    onUnlockSuccess = { completeUnlock() },
                    onRequestBiometric = {
                        biometricError = null
                        BiometricHelper.showPrompt(
                            activity = this@LockScreenActivity,
                            onSuccess = { completeUnlock() },
                            onError = { error -> biometricError = error }
                        )
                    },
                    onOpenBiometricSettings = {
                        startActivity(BiometricHelper.biometricEnrollIntent())
                    },
                    biometricError = biometricError
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    override fun onResume() {
        super.onResume()
        TimeLockService.isLockActivityVisible = true
    }

    override fun onPause() {
        super.onPause()
        TimeLockService.isLockActivityVisible = false
        if (!unlockedThisActivity && mode == MODE_SCREEN_LOCK) {
            TimeLockService.reShowOverlayIfStillLocked(this, mode, lockedPackage)
        }
    }

    private fun readExtras(intent: Intent?) {
        mode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_SCREEN_LOCK
        lockedPackage = intent?.getStringExtra(EXTRA_LOCKED_PACKAGE)
    }

    private fun configureLockWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_LOCKED_PACKAGE = "extra_locked_package"
        const val MODE_SCREEN_LOCK = "screen_lock"
        const val MODE_APP_LOCK = "app_lock"
    }
}
