package com.timelock.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = VaultPreferences(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val lifecycleOwner = LocalLifecycleOwner.current

                var isUnlocked by remember { mutableStateOf(false) }
                var unlockedMethod by remember { mutableStateOf("Time PIN") }
                var use24Hour by remember { mutableStateOf(prefs.use24Hour) }
                var autoLock by remember { mutableStateOf(prefs.autoLockOnBackground) }
                var notes by remember { mutableStateOf(prefs.vaultNotes) }
                var biometricError by remember { mutableStateOf<String?>(null) }
                var biometricStatus by remember {
                    mutableStateOf(BiometricHelper.checkAvailability(this))
                }

                // Refresh biometric availability & auto-lock when returning from background.
                DisposableEffect(lifecycleOwner, autoLock) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                biometricStatus = BiometricHelper.checkAvailability(this@MainActivity)
                            }
                            Lifecycle.Event.ON_STOP -> {
                                if (autoLock) {
                                    isUnlocked = false
                                }
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                if (isUnlocked) {
                    VaultScreen(
                        unlockedMethod = unlockedMethod,
                        use24Hour = use24Hour,
                        autoLockOnBackground = autoLock,
                        notes = notes,
                        onToggle24Hour = { enabled ->
                            use24Hour = enabled
                            prefs.use24Hour = enabled
                        },
                        onToggleAutoLock = { enabled ->
                            autoLock = enabled
                            prefs.autoLockOnBackground = enabled
                        },
                        onNotesChange = { updated ->
                            notes = updated
                            prefs.vaultNotes = updated
                        },
                        onLockNow = {
                            biometricError = null
                            isUnlocked = false
                        }
                    )
                } else {
                    LockScreen(
                        use24Hour = use24Hour,
                        biometricStatus = biometricStatus,
                        onUnlockSuccess = { method ->
                            biometricError = null
                            unlockedMethod = method
                            isUnlocked = true
                        },
                        onRequestBiometric = {
                            biometricError = null
                            BiometricHelper.showPrompt(
                                activity = this@MainActivity,
                                onSuccess = {
                                    unlockedMethod = "Fingerprint"
                                    isUnlocked = true
                                },
                                onError = { error ->
                                    biometricError = error
                                }
                            )
                        },
                        biometricError = biometricError
                    )
                }
            }
        }
    }
}
