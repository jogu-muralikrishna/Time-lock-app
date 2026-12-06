package com.timelock.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching {
            StartAppSDK.init(this, "211694535", false)
            StartAppAd.disableSplash()
        }

        val prefs = VaultPreferences(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val lifecycleOwner = LocalLifecycleOwner.current

                var isUnlocked by remember { mutableStateOf(false) }
                var shownUnlockAd by remember { mutableStateOf(false) }
                var unlockAdReady by remember { mutableStateOf(false) }
                val unlockAd = remember {
                    StartAppAd(this@MainActivity).apply {
                        runCatching {
                            loadAd(object : AdEventListener {
                                override fun onReceiveAd(ad: Ad) {
                                    unlockAdReady = true
                                }

                                override fun onFailedToReceiveAd(ad: Ad?) {
                                    unlockAdReady = false
                                }
                            })
                        }
                    }
                }

                LaunchedEffect(isUnlocked, unlockAdReady) {
                    if (isUnlocked && unlockAdReady && !shownUnlockAd) {
                        shownUnlockAd = true
                        runCatching { unlockAd.showAd() }
                    }
                }
                var unlockedMethod by remember { mutableStateOf("Time PIN") }
                var use24Hour by remember { mutableStateOf(prefs.use24Hour) }
                var autoLock by remember { mutableStateOf(prefs.autoLockOnBackground) }
                var screenLockEnabled by remember { mutableStateOf(prefs.screenLockEnabled) }
                var appLockEnabled by remember { mutableStateOf(prefs.appLockEnabled) }
                var autoPromptBiometric by remember { mutableStateOf(prefs.autoPromptBiometric) }
                var hideFingerprint by remember { mutableStateOf(prefs.hideFingerprint) }
                var fingerprintOnlyMode by remember { mutableStateOf(prefs.fingerprintOnlyMode) }
                var permissionPromptDismissed by remember { mutableStateOf(prefs.permissionPromptDismissed) }
                var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var isUpdating by remember { mutableStateOf(false) }
                var updateError by remember { mutableStateOf<String?>(null) }
                val appScope = rememberCoroutineScope()
                var pendingEnableScreenLock by remember { mutableStateOf(false) }
                var pendingEnableAppLock by remember { mutableStateOf(false) }
                var lockedPackages by remember { mutableStateOf(prefs.lockedPackages) }
                var appCustomPins by remember { mutableStateOf(prefs.getAppCustomPins()) }
                var notes by remember { mutableStateOf(prefs.vaultNotes) }
                var biometricError by remember { mutableStateOf<String?>(null) }
                var biometricStatus by remember {
                    mutableStateOf(BiometricHelper.checkAvailability(this))
                }
                var permissionState by remember {
                    mutableStateOf(PermissionHelper.getState(this))
                }
                var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
                var isLoadingApps by remember { mutableStateOf(true) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    permissionState = PermissionHelper.getState(this@MainActivity)
                }

                LaunchedEffect(Unit) {
                    TelemetryHelper.reportDeviceVisit(this@MainActivity)
                    availableUpdate = UpdateHelper.checkForUpdate(this@MainActivity)
                }

                // Load installed launchable apps off the main thread when unlocked
                LaunchedEffect(isUnlocked) {
                    if (isUnlocked && installedApps.isEmpty()) {
                        isLoadingApps = true
                        installedApps = withContext(Dispatchers.IO) {
                            AppListHelper.getLaunchableApps(this@MainActivity)
                        }
                        isLoadingApps = false
                    }
                }

                // Refresh permissions, biometric status & auto-lock when returning from background/settings
                DisposableEffect(lifecycleOwner, autoLock) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> {
                                biometricStatus = BiometricHelper.checkAvailability(this@MainActivity)
                                val updatedPerms = PermissionHelper.getState(this@MainActivity)
                                permissionState = updatedPerms
                                if (pendingEnableScreenLock && updatedPerms.overlayGranted) {
                                    pendingEnableScreenLock = false
                                    screenLockEnabled = true
                                    prefs.screenLockEnabled = true
                                }
                                if (pendingEnableAppLock && updatedPerms.allRequiredForAppLock) {
                                    pendingEnableAppLock = false
                                    appLockEnabled = true
                                    prefs.appLockEnabled = true
                                }
                                TimeLockService.syncServiceState(this@MainActivity)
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

                if (availableUpdate != null) {
                    val updateInfo = availableUpdate!!
                    AlertDialog(
                        onDismissRequest = { if (!isUpdating) availableUpdate = null },
                        containerColor = Color(0xFF131C31),
                        titleContentColor = Color.White,
                        textContentColor = Color(0xFFCBD5E1),
                        title = { Text("Update Available", fontWeight = FontWeight.SemiBold) },
                        text = {
                            Text(
                                text = updateError ?: "A newer version of Smart Lock is ready. Tap Update Now to download and install.",
                                fontSize = 14.sp
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    isUpdating = true
                                    updateError = null
                                    appScope.launch {
                                        val res = UpdateHelper.downloadAndInstall(this@MainActivity, updateInfo)
                                        isUpdating = false
                                        if (res.isSuccess) {
                                            availableUpdate = null
                                        } else {
                                            updateError = "Download failed: ${res.exceptionOrNull()?.message}"
                                        }
                                    }
                                },
                                enabled = !isUpdating,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                            ) {
                                Text(if (isUpdating) "Downloading..." else "Update Now")
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { availableUpdate = null },
                                enabled = !isUpdating
                            ) {
                                Text("Later", color = Color(0xFF94A3B8))
                            }
                        }
                    )
                }

                if (isUnlocked) {
                    VaultScreen(
                        unlockedMethod = unlockedMethod,
                        use24Hour = use24Hour,
                        autoLockOnBackground = autoLock,
                        screenLockEnabled = screenLockEnabled,
                        appLockEnabled = appLockEnabled,
                        autoPromptBiometric = autoPromptBiometric,
                        hideFingerprint = hideFingerprint,
                        fingerprintOnlyMode = fingerprintOnlyMode,
                        permissionPromptDismissed = permissionPromptDismissed,
                        permissionState = permissionState,
                        installedApps = installedApps,
                        isLoadingApps = isLoadingApps,
                        lockedPackages = lockedPackages,
                        appCustomPins = appCustomPins,
                        notes = notes,
                        onToggle24Hour = { enabled ->
                            use24Hour = enabled
                            prefs.use24Hour = enabled
                        },
                        onToggleAutoLock = { enabled ->
                            autoLock = enabled
                            prefs.autoLockOnBackground = enabled
                        },
                        onToggleScreenLock = { enabled ->
                            if (enabled && !permissionState.overlayGranted) {
                                pendingEnableScreenLock = true
                                startActivity(PermissionHelper.overlaySettingsIntent(this@MainActivity))
                            } else {
                                screenLockEnabled = enabled
                                prefs.screenLockEnabled = enabled
                                TimeLockService.syncServiceState(this@MainActivity)
                            }
                        },
                        onToggleAppLock = { enabled ->
                            when {
                                enabled && !permissionState.overlayGranted -> {
                                    pendingEnableAppLock = true
                                    startActivity(PermissionHelper.overlaySettingsIntent(this@MainActivity))
                                }
                                enabled && !permissionState.usageStatsGranted -> {
                                    pendingEnableAppLock = true
                                    startActivity(PermissionHelper.usageAccessSettingsIntent())
                                }
                                else -> {
                                    appLockEnabled = enabled
                                    prefs.appLockEnabled = enabled
                                    TimeLockService.syncServiceState(this@MainActivity)
                                }
                            }
                        },
                        onToggleAutoPromptBiometric = { enabled ->
                            autoPromptBiometric = enabled
                            prefs.autoPromptBiometric = enabled
                        },
                        onToggleHideFingerprint = { hidden ->
                            hideFingerprint = hidden
                            prefs.hideFingerprint = hidden
                            if (hidden) {
                                fingerprintOnlyMode = false
                                prefs.fingerprintOnlyMode = false
                            }
                        },
                        onToggleFingerprintOnlyMode = { enabled ->
                            fingerprintOnlyMode = enabled
                            prefs.fingerprintOnlyMode = enabled
                            if (enabled) {
                                hideFingerprint = false
                                prefs.hideFingerprint = false
                            }
                        },
                        onToggleAppPackage = { pkg, locked ->
                            val updated = lockedPackages.toMutableSet()
                            if (locked) {
                                updated.add(pkg)
                            } else {
                                updated.remove(pkg)
                                prefs.removeCustomPinForApp(pkg)
                                appCustomPins = prefs.getAppCustomPins()
                            }
                            lockedPackages = updated
                            prefs.lockedPackages = updated
                            TimeLockService.syncServiceState(this@MainActivity)
                        },
                        onSetPinForApps = { packages, pin ->
                            prefs.setCustomPinForApps(packages, pin)
                            lockedPackages = prefs.lockedPackages
                            appCustomPins = prefs.getAppCustomPins()
                            if (!appLockEnabled) {
                                if (permissionState.allRequiredForAppLock) {
                                    appLockEnabled = true
                                    prefs.appLockEnabled = true
                                } else if (!permissionState.overlayGranted) {
                                    pendingEnableAppLock = true
                                    startActivity(PermissionHelper.overlaySettingsIntent(this@MainActivity))
                                } else if (!permissionState.usageStatsGranted) {
                                    pendingEnableAppLock = true
                                    startActivity(PermissionHelper.usageAccessSettingsIntent())
                                }
                            }
                            TimeLockService.syncServiceState(this@MainActivity)
                        },
                        onRequestOverlayPermission = {
                            pendingEnableAppLock = true
                            startActivity(PermissionHelper.overlaySettingsIntent(this@MainActivity))
                        },
                        onDismissPermissionPrompt = {
                            permissionPromptDismissed = true
                            prefs.permissionPromptDismissed = true
                        },
                        onRequestUsagePermission = {
                            pendingEnableAppLock = true
                            startActivity(PermissionHelper.usageAccessSettingsIntent())
                        },
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onRequestBatteryPermission = {
                            startActivity(PermissionHelper.batteryOptimizationIntent(this@MainActivity))
                        },
                        onOpenAppInfo = {
                            startActivity(PermissionHelper.appDetailsSettingsIntent(this@MainActivity))
                        },
                        onOpenScreenLockSettings = {
                            startActivity(PermissionHelper.screenLockSettingsIntent(this@MainActivity))
                        },
                        onTestScreenLock = {
                            val testIntent = Intent(this@MainActivity, LockScreenActivity::class.java).apply {
                                putExtra(LockScreenActivity.EXTRA_MODE, LockScreenActivity.MODE_SCREEN_LOCK)
                            }
                            startActivity(testIntent)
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
                        subtitleLabel = "",
                        fingerprintEnabled = !hideFingerprint,
                        fingerprintOnlyMode = fingerprintOnlyMode,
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
                        onOpenBiometricSettings = {
                            startActivity(BiometricHelper.biometricEnrollIntent())
                        },
                        biometricError = biometricError
                    )
                }
            }
        }
    }
}
