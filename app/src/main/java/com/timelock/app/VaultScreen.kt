package com.timelock.app

import android.app.WallpaperManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener
import com.startapp.sdk.adsbase.StartAppAd
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VaultScreen(
    unlockedMethod: String,
    use24Hour: Boolean,
    autoLockOnBackground: Boolean,
    screenLockEnabled: Boolean,
    appLockEnabled: Boolean,
    autoPromptBiometric: Boolean,
    hideFingerprint: Boolean,
    fingerprintOnlyMode: Boolean,
    permissionPromptDismissed: Boolean,
    permissionState: PermissionState,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    lockedPackages: Set<String>,
    appCustomPins: Map<String, String>,
    notes: String,
    onToggle24Hour: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onToggleScreenLock: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleAutoPromptBiometric: (Boolean) -> Unit,
    onToggleHideFingerprint: (Boolean) -> Unit,
    onToggleFingerprintOnlyMode: (Boolean) -> Unit,
    onToggleAppPackage: (String, Boolean) -> Unit,
    onSetPinForApps: (Set<String>, String?) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBatteryPermission: () -> Unit,
    onDismissPermissionPrompt: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenScreenLockSettings: () -> Unit,
    onTestScreenLock: () -> Unit,
    onNotesChange: (String) -> Unit,
    onLockNow: () -> Unit
) {
    var activeTimePin by remember { mutableStateOf(TimePinHelper.getCurrentTimePin(use24Hour)) }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(use24Hour) {
        while (true) {
            activeTimePin = TimePinHelper.getCurrentTimePin(use24Hour)
            delay(1000L)
        }
    }

    val needsInitialSetup = !permissionState.notificationsGranted ||
        !permissionState.overlayGranted ||
        !permissionState.usageStatsGranted

    if (!permissionPromptDismissed && needsInitialSetup) {
        PermissionSetupDialog(
            permissionState = permissionState,
            onRequestNotificationPermission = onRequestNotificationPermission,
            onRequestOverlayPermission = onRequestOverlayPermission,
            onRequestUsagePermission = onRequestUsagePermission,
            onDismiss = onDismissPermissionPrompt
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1020))
            .padding(top = 28.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Settings",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Unlocked via $unlockedMethod",
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
            }

            Button(
                onClick = onLockNow,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Lock")
            }
        }

        // Live PIN Preview Card
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Current Active Time PIN",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp
                    )
                    Text(
                        text = "Updates every minute • ${lockedPackages.size} apps locked",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = activeTimePin,
                    color = Color(0xFF60A5FA),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.sp
                )
            }
        }

        // Tabs: Lock & Permissions | App Lock | Vault
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color(0xFF0F172A),
            contentColor = Color(0xFF60A5FA),
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Protection", fontSize = 13.sp) },
                icon = { Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Apps (${lockedPackages.size})", fontSize = 13.sp) },
                icon = { Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Vault", fontSize = 12.sp) },
                icon = { Icon(Icons.Rounded.Notes, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text("Ringtone", fontSize = 12.sp) },
                icon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> ProtectionTab(
                    use24Hour = use24Hour,
                    autoLockOnBackground = autoLockOnBackground,
                    screenLockEnabled = screenLockEnabled,
                    appLockEnabled = appLockEnabled,
                    autoPromptBiometric = autoPromptBiometric,
                    hideFingerprint = hideFingerprint,
                    fingerprintOnlyMode = fingerprintOnlyMode,
                    permissionState = permissionState,
                    onToggle24Hour = onToggle24Hour,
                    onToggleAutoLock = onToggleAutoLock,
                    onToggleScreenLock = onToggleScreenLock,
                    onToggleAppLock = onToggleAppLock,
                    onToggleAutoPromptBiometric = onToggleAutoPromptBiometric,
                    onToggleHideFingerprint = onToggleHideFingerprint,
                    onToggleFingerprintOnlyMode = onToggleFingerprintOnlyMode,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onRequestUsagePermission = onRequestUsagePermission,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onRequestBatteryPermission = onRequestBatteryPermission,
                    onOpenAppInfo = onOpenAppInfo,
                    onOpenScreenLockSettings = onOpenScreenLockSettings,
                    onTestScreenLock = onTestScreenLock
                )
                1 -> AppLockTab(
                    installedApps = installedApps,
                    isLoadingApps = isLoadingApps,
                    lockedPackages = lockedPackages,
                    appCustomPins = appCustomPins,
                    appLockEnabled = appLockEnabled,
                    onToggleAppPackage = onToggleAppPackage,
                    onSetPinForApps = onSetPinForApps,
                    onEnableAppLock = { onToggleAppLock(true) }
                )
                2 -> VaultNotesTab(
                    notes = notes,
                    onNotesChange = onNotesChange
                )
                3 -> RingtoneTab()
            }
        }

        StartIoBanner()
    }
}

@Composable
private fun StartIoBanner() {
    var adStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (adStatus != null) {
            Text(
                text = adStatus!!,
                color = Color(0xFF64748B),
                fontSize = 10.sp
            )
        }
        AndroidView(
            factory = { ctx ->
                Banner(
                    ctx,
                    object : BannerListener {
                        override fun onReceiveAd(banner: android.view.View?) {
                            adStatus = null
                        }

                        override fun onFailedToReceiveAd(banner: android.view.View?) {
                            adStatus = "Ad pending store verification"
                        }

                        override fun onImpression(banner: android.view.View?) = Unit

                        override fun onClick(banner: android.view.View?) = Unit
                    }
                ).apply {
                    runCatching {
                        loadAd(320, 50)
                        showBanner()
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .wrapContentHeight()
        )
    }
}

@Composable
private fun WallpaperCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { VaultPreferences(context) }
    var hasCustomWallpaper by remember { mutableStateOf(prefs.loadLockWallpaperBitmap(context) != null) }
    var wallpaperStatus by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var onlineResults by remember { mutableStateOf<List<OnlineWallpaperItem>>(emptyList()) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { prefs.saveLockWallpaper(context, uri) }
                hasCustomWallpaper = saved
                wallpaperStatus = if (saved) "Lock screen wallpaper updated!" else "Could not load image"
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Lock Screen Wallpaper",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (hasCustomWallpaper) "Custom wallpaper active on lock screen" else "Pick from mobile or search online by name",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { imagePicker.launch(arrayOf("image/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("From Mobile", fontSize = 12.sp)
                }

                if (hasCustomWallpaper) {
                    OutlinedButton(
                        onClick = {
                            prefs.clearLockWallpaper(context)
                            hasCustomWallpaper = false
                            wallpaperStatus = "Reset to default background"
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Reset", fontSize = 12.sp)
                    }
                }
            }

            // Online Search by Name (Free Wikimedia Commons API)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search online (nature, car, space...)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF60A5FA),
                        unfocusedBorderColor = Color(0xFF334155)
                    )
                )
                Button(
                    onClick = {
                        isSearching = true
                        wallpaperStatus = null
                        scope.launch {
                            val res = WallpaperSearchHelper.searchWallpapers(searchQuery)
                            isSearching = false
                            res.onSuccess { list ->
                                onlineResults = list
                                if (list.isEmpty()) wallpaperStatus = "No images found for '$searchQuery'"
                            }.onFailure {
                                wallpaperStatus = "Search failed: ${it.message}"
                            }
                        }
                    },
                    enabled = !isSearching,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isSearching) "..." else "Search", fontSize = 12.sp)
                }
            }

            if (onlineResults.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(onlineResults, key = { it.fullUrl }) { item ->
                        var thumbBitmap by remember(item.thumbUrl) { mutableStateOf<android.graphics.Bitmap?>(null) }
                        LaunchedEffect(item.thumbUrl) {
                            thumbBitmap = WallpaperSearchHelper.loadBitmap(item.thumbUrl)
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 86.dp, height = 130.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E293B))
                                .clickable {
                                    scope.launch {
                                        wallpaperStatus = "Applying wallpaper..."
                                        val ok = withContext(Dispatchers.IO) {
                                            prefs.saveLockWallpaperFromUrl(context, item.fullUrl)
                                        }
                                        hasCustomWallpaper = ok
                                        wallpaperStatus = if (ok) "Online wallpaper applied!" else "Failed to download image"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumbBitmap != null) {
                                Image(
                                    bitmap = thumbBitmap!!.asImageBitmap(),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color(0xFF60A5FA),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }
                }
            }

            if (hasCustomWallpaper) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    val bmp = prefs.loadLockWallpaperBitmap(context) ?: return@runCatching false
                                    WallpaperManager.getInstance(context).setBitmap(bmp)
                                    true
                                }.getOrDefault(false)
                            }
                            wallpaperStatus = if (ok) "Applied as phone wallpaper!" else "Failed to set phone wallpaper"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Set as Phone Home/Lock Wallpaper", fontSize = 12.sp)
                }
            }

            if (wallpaperStatus != null) {
                Text(
                    text = wallpaperStatus!!,
                    color = Color(0xFF34D399),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun ProtectionTab(
    use24Hour: Boolean,
    autoLockOnBackground: Boolean,
    screenLockEnabled: Boolean,
    appLockEnabled: Boolean,
    autoPromptBiometric: Boolean,
    hideFingerprint: Boolean,
    fingerprintOnlyMode: Boolean,
    permissionState: PermissionState,
    onToggle24Hour: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onToggleScreenLock: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleAutoPromptBiometric: (Boolean) -> Unit,
    onToggleHideFingerprint: (Boolean) -> Unit,
    onToggleFingerprintOnlyMode: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestBatteryPermission: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenScreenLockSettings: () -> Unit,
    onTestScreenLock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Real-Time Lock Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Real-Time Lock Controls",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                SettingToggleRow(
                    title = "Real-Time Screen Lock",
                    subtitle = "Optional: Keep OFF if you use phone Fingerprint + App Lock",
                    checked = screenLockEnabled,
                    onCheckedChange = onToggleScreenLock
                )

                SettingToggleRow(
                    title = "App Lock Protection",
                    subtitle = "Require Time PIN or Fingerprint for selected apps",
                    checked = appLockEnabled,
                    onCheckedChange = onToggleAppLock
                )

                SettingToggleRow(
                    title = "Hide Fingerprint",
                    subtitle = "ON by default — turn OFF to use your enrolled original fingerprint",
                    checked = hideFingerprint,
                    onCheckedChange = onToggleHideFingerprint
                )

                SettingToggleRow(
                    title = "Fingerprint-Only Mode",
                    subtitle = "Hide PIN keypad and show only Fingerprint (when enrolled)",
                    checked = fingerprintOnlyMode,
                    onCheckedChange = onToggleFingerprintOnlyMode
                )

                SettingToggleRow(
                    title = "Auto-Prompt Fingerprint",
                    subtitle = "Open biometric scan automatically on lock screen",
                    checked = autoPromptBiometric,
                    onCheckedChange = onToggleAutoPromptBiometric
                )

                SettingToggleRow(
                    title = "24-Hour Time PIN",
                    subtitle = "Use 21:05 -> 2105 instead of 0905",
                    checked = use24Hour,
                    onCheckedChange = onToggle24Hour
                )

                SettingToggleRow(
                    title = "Auto-Lock Vault on Background",
                    subtitle = "Lock this app when switching away",
                    checked = autoLockOnBackground,
                    onCheckedChange = onToggleAutoLock
                )

                OutlinedButton(
                    onClick = onOpenScreenLockSettings,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Open Phone Screen Lock Settings (Set to None/Swipe)")
                }

                OutlinedButton(
                    onClick = onTestScreenLock,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Preview Real-Time Lock Screen")
                }
            }
        }

        WallpaperCard()

        // Required Permissions Card
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Required Android Permissions",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                PermissionRow(
                    title = "Display Over Other Apps",
                    subtitle = "Required for Real-Time Screen Lock & App Lock",
                    granted = permissionState.overlayGranted,
                    onGrantClick = onRequestOverlayPermission
                )

                PermissionRow(
                    title = "Usage Access",
                    subtitle = "Required for App Lock (if blocked, tap App Info -> ⋮ -> Allow restricted settings)",
                    granted = permissionState.usageStatsGranted,
                    onGrantClick = onRequestUsagePermission
                )

                PermissionRow(
                    title = "Notifications",
                    subtitle = "Keeps background lock protection running",
                    granted = permissionState.notificationsGranted,
                    onGrantClick = onRequestNotificationPermission
                )

                PermissionRow(
                    title = "Unrestricted Battery",
                    subtitle = "Prevents Android from stopping TimeLock in background",
                    granted = permissionState.batteryOptimizationIgnored,
                    onGrantClick = onRequestBatteryPermission
                )

                OutlinedButton(
                    onClick = onOpenAppInfo,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Open App Info (Lockscreen & Background Pop-up)")
                }
            }
        }
    }
}

@Composable
private fun PermissionSetupDialog(
    permissionState: PermissionState,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val (title, description, action) = when {
        !permissionState.notificationsGranted -> Triple(
            "Allow Notifications",
            "Tap Allow so TimeLock can keep App Lock & Fingerprint protection active.",
            onRequestNotificationPermission
        )
        !permissionState.overlayGranted -> Triple(
            "Allow Display Over Other Apps",
            "Turn ON 'Display over other apps' for TimeLock so it can lock your selected apps.",
            onRequestOverlayPermission
        )
        else -> Triple(
            "Allow Usage Access",
            "Turn ON 'Usage access' for TimeLock to detect when you open a locked app. App Lock will turn ON automatically.",
            onRequestUsagePermission
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131C31),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Text(description, fontSize = 14.sp) },
        confirmButton = {
            Button(
                onClick = action,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
            ) {
                Text("Allow Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
private fun AppLockTab(
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    lockedPackages: Set<String>,
    appCustomPins: Map<String, String>,
    appLockEnabled: Boolean,
    onToggleAppPackage: (String, Boolean) -> Unit,
    onSetPinForApps: (Set<String>, String?) -> Unit,
    onEnableAppLock: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showPinDialog by remember { mutableStateOf(false) }

    if (showPinDialog && selectedPackages.isNotEmpty()) {
        SetCustomPinDialog(
            appCount = selectedPackages.size,
            onSavePin = { pin ->
                onSetPinForApps(selectedPackages, pin)
                selectedPackages = emptySet()
                showPinDialog = false
            },
            onDismiss = { showPinDialog = false }
        )
    }

    val filteredApps = remember(installedApps, searchQuery, lockedPackages) {
        val query = searchQuery.trim().lowercase()
        installedApps
            .filter {
                query.isEmpty() ||
                    it.label.lowercase().contains(query) ||
                    it.packageName.lowercase().contains(query)
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.packageName in lockedPackages }
                    .thenBy { it.label.lowercase() }
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!appLockEnabled) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App Lock is currently OFF",
                        color = Color(0xFFFBBF24),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Button(
                        onClick = onEnableAppLock,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Turn On", fontSize = 12.sp)
                    }
                }
            }
        }

        if (selectedPackages.isEmpty()) {
            Text(
                text = "Select 1 or more apps below, then tap Set PIN or Time PIN",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
        }

        if (selectedPackages.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A8A)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedPackages.size} selected",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { showPinDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Set PIN", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                onSetPinForApps(selectedPackages, null)
                                selectedPackages = emptySet()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Time PIN", fontSize = 12.sp, color = Color.White)
                        }
                        TextButton(onClick = { selectedPackages = emptySet() }) {
                            Text("Clear", fontSize = 12.sp, color = Color(0xFFCBD5E1))
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search installed apps...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF60A5FA),
                unfocusedBorderColor = Color(0xFF334155)
            )
        )

        if (isLoadingApps) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF60A5FA))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isLocked = app.packageName in lockedPackages
                    val isSelected = app.packageName in selectedPackages
                    val customPin = appCustomPins[app.packageName]
                    val bitmap = remember(app.packageName) {
                        runCatching { app.icon?.toBitmap(width = 72, height = 72)?.asImageBitmap() }.getOrNull()
                    }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                isSelected -> Color(0xFF1E3A8A)
                                isLocked -> Color(0xFF172554)
                                else -> Color(0xFF131C31)
                            }
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = selectedPackages.toMutableSet()
                                if (isSelected) next.remove(app.packageName) else next.add(app.packageName)
                                selectedPackages = next
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    val next = selectedPackages.toMutableSet()
                                    if (checked) next.add(app.packageName) else next.remove(app.packageName)
                                    selectedPackages = next
                                }
                            )
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isLocked) {
                                        if (customPin != null) "Locked • Custom PIN ($customPin)" else "Locked • Time PIN"
                                    } else {
                                        app.packageName
                                    },
                                    color = if (isLocked) Color(0xFF93C5FD) else Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Switch(
                                checked = isLocked,
                                onCheckedChange = { checked -> onToggleAppPackage(app.packageName, checked) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetCustomPinDialog(
    appCount: Int,
    onSavePin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131C31),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = { Text("Set 4-Digit PIN ($appCount apps)", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter a 4-digit password for the selected apps. You can select other apps later and give them a different password.",
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { value ->
                        if (value.length <= 4 && value.all { it.isDigit() }) {
                            pinInput = value
                        }
                    },
                    placeholder = { Text("4-digit PIN (e.g. 1234)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF60A5FA),
                        unfocusedBorderColor = Color(0xFF334155)
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSavePin(pinInput) },
                enabled = pinInput.length == 4,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
private fun RingtoneTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var clipTitle by remember { mutableStateOf("TimeLock_Ringtone") }
    var durationMs by remember { mutableStateOf(30_000L) }
    var trimRange by remember { mutableStateOf(0f..30f) }
    var isPlaying by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isDownloadingUrl by remember { mutableStateOf(false) }
    var directUrl by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        isPlaying = false
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    LaunchedEffect(isPlaying, trimRange) {
        while (isPlaying) {
            val mp = mediaPlayer ?: break
            val endMs = (trimRange.endInclusive * 1000f).toInt()
            val shouldStop = runCatching { mp.isPlaying && mp.currentPosition >= endMs }.getOrDefault(false)
            if (shouldStop) {
                stopPlayback()
                break
            }
            delay(200L)
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            stopPlayback()
            selectedUri = uri
            val info = RingtoneHelper.readAudioInfo(context, uri)
            clipTitle = info.title
            durationMs = info.durationMs
            val totalSec = (info.durationMs / 1000f).coerceAtLeast(2f)
            trimRange = 0f..totalSec.coerceAtMost(30f)
            statusMessage = null
        }
    }

    fun formatSec(sec: Float): String {
        val total = sec.toInt().coerceAtLeast(0)
        val m = total / 60
        val s = total % 60
        return "%d:%02d".format(m, s)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Ringtone Cutter & Setter",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pick any downloaded audio (MP3/M4A) or video reel (MP4), cut the exact part you want, and set it as your mobile ringtone.",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp
                )

                Button(
                    onClick = { pickerLauncher.launch(arrayOf("audio/*", "video/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (selectedUri == null) "Choose Audio or Video File" else "Change File")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = directUrl,
                        onValueChange = { directUrl = it },
                        placeholder = { Text("Or paste direct .mp3 / .mp4 URL", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = Color(0xFF334155)
                        )
                    )
                    Button(
                        onClick = {
                            val raw = directUrl.trim()
                            if (raw.isBlank()) {
                                statusMessage = "Paste a direct .mp3 or .mp4 URL first"
                                return@Button
                            }
                            val trimmed = if (raw.startsWith("http://") || raw.startsWith("https://")) {
                                raw
                            } else {
                                "https://$raw"
                            }
                            val lower = trimmed.lowercase()
                            if (lower.contains("youtube.com") || lower.contains("youtu.be") || lower.contains("instagram.com")) {
                                statusMessage = "YouTube/Instagram webpage links cannot be downloaded directly. Save the audio/video to your phone first, then tap Choose Audio or Video File."
                            } else {
                                val resolvedUrl = Regex("drive\\.google\\.com/file/d/([^/]+)")
                                    .find(trimmed)?.groupValues?.getOrNull(1)
                                    ?.let { id -> "https://drive.google.com/uc?export=download&id=$id" }
                                    ?: trimmed
                                stopPlayback()
                                isDownloadingUrl = true
                                statusMessage = "Loading audio..."
                                scope.launch {
                                    val downloadResult = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val conn = (java.net.URL(resolvedUrl).openConnection() as java.net.HttpURLConnection).apply {
                                                requestMethod = "GET"
                                                instanceFollowRedirects = true
                                                setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
                                                connectTimeout = 10000
                                                readTimeout = 20000
                                            }
                                            val code = conn.responseCode
                                            val contentType = conn.contentType?.lowercase() ?: ""
                                            if (code !in 200..299) {
                                                conn.disconnect()
                                                throw IllegalStateException("HTTP $code")
                                            }
                                            if (contentType.contains("text/html")) {
                                                conn.disconnect()
                                                throw IllegalStateException("Link returned a webpage, not an audio/video file")
                                            }
                                            val ext = if (contentType.contains("mpeg") || resolvedUrl.lowercase().contains(".mp3")) {
                                                "mp3"
                                            } else {
                                                "mp4"
                                            }
                                            val dest = java.io.File(context.cacheDir, "ringtone_download.$ext")
                                            conn.inputStream.use { input ->
                                                dest.outputStream().use { out -> input.copyTo(out) }
                                            }
                                            conn.disconnect()
                                            Uri.fromFile(dest)
                                        }
                                    }
                                    isDownloadingUrl = false
                                    downloadResult.onSuccess { downloadedUri ->
                                        selectedUri = downloadedUri
                                        val info = RingtoneHelper.readAudioInfo(context, downloadedUri)
                                        clipTitle = info.title
                                        durationMs = info.durationMs
                                        val totalSec = (info.durationMs / 1000f).coerceAtLeast(2f)
                                        trimRange = 0f..totalSec.coerceAtMost(30f)
                                        statusMessage = "Loaded! Adjust Start/End and tap Preview or Set Ringtone"
                                    }.onFailure { err ->
                                        statusMessage = "URL error: ${err.message}"
                                    }
                                }
                            }
                        },
                        enabled = !isDownloadingUrl,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (isDownloadingUrl) "..." else "Load", fontSize = 12.sp)
                    }
                }
            }
        }

        if (selectedUri != null) {
            val totalSeconds = (durationMs / 1000f).coerceAtLeast(2f)

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = clipTitle,
                        onValueChange = { clipTitle = it },
                        label = { Text("Ringtone Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = Color(0xFF334155)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Start: ${formatSec(trimRange.start)}",
                            color = Color(0xFF93C5FD),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "End: ${formatSec(trimRange.endInclusive)} / ${formatSec(totalSeconds)}",
                            color = Color(0xFF93C5FD),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    RangeSlider(
                        value = trimRange,
                        onValueChange = { range ->
                            if (range.endInclusive - range.start >= 1f) {
                                trimRange = range
                            }
                        },
                        valueRange = 0f..totalSeconds
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isPlaying) {
                                    stopPlayback()
                                } else {
                                    runCatching {
                                        stopPlayback()
                                        statusMessage = null
                                        val uri = selectedUri!!
                                        val startMs = (trimRange.start * 1000f).toInt()
                                        val mp = MediaPlayer().apply {
                                            setAudioAttributes(
                                                AudioAttributes.Builder()
                                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                                    .build()
                                            )
                                            val pfd = runCatching {
                                                context.contentResolver.openFileDescriptor(uri, "r")
                                            }.getOrNull()
                                            if (pfd != null) {
                                                pfd.use { setDataSource(it.fileDescriptor) }
                                            } else {
                                                setDataSource(context, uri)
                                            }
                                            setOnPreparedListener { player ->
                                                player.seekTo(startMs)
                                                player.start()
                                            }
                                            setOnCompletionListener {
                                                stopPlayback()
                                            }
                                            setOnErrorListener { _, _, _ ->
                                                stopPlayback()
                                                statusMessage = "Unable to play this file format"
                                                true
                                            }
                                            prepareAsync()
                                        }
                                        mediaPlayer = mp
                                        isPlaying = true
                                    }.onFailure {
                                        stopPlayback()
                                        statusMessage = "Preview error: ${it.message}"
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPlaying) "Stop" else "Preview")
                        }

                        Button(
                            onClick = {
                                if (!RingtoneHelper.canWriteSettings(context)) {
                                    statusMessage = "Allow 'Modify system settings' and tap Set Ringtone again"
                                    context.startActivity(RingtoneHelper.writeSettingsIntent(context))
                                } else {
                                    isSaving = true
                                    statusMessage = null
                                    scope.launch {
                                        val result = RingtoneHelper.trimAndSetRingtone(
                                            context = context,
                                            sourceUri = selectedUri!!,
                                            ringtoneName = clipTitle,
                                            startMs = (trimRange.start * 1000f).toLong(),
                                            endMs = (trimRange.endInclusive * 1000f).toLong()
                                        )
                                        isSaving = false
                                        statusMessage = result.getOrElse { "Failed: ${it.message}" }
                                    }
                                }
                            },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (isSaving) "Saving..." else "Set Ringtone")
                        }
                    }

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage!!,
                            color = if (statusMessage!!.contains("success", ignoreCase = true)) {
                                Color(0xFF34D399)
                            } else {
                                Color(0xFFFBBF24)
                            },
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultNotesTab(
    notes: String,
    onNotesChange: (String) -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = {
                runCatching { StartAppAd.showAd(context) }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Support App (Show Ad)")
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131C31)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Private Notes",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = onNotesChange,
                    modifier = Modifier.fillMaxSize(),
                    placeholder = { Text("Write private notes here...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color(0xFFE2E8F0),
                        focusedBorderColor = Color(0xFF60A5FA),
                        unfocusedBorderColor = Color(0xFF334155)
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onGrantClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) Color(0xFF34D399) else Color(0xFFFBBF24),
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    color = Color(0xFF94A3B8),
                    fontSize = 11.sp
                )
            }
        }

        if (granted) {
            Text(
                text = "Granted",
                color = Color(0xFF34D399),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        } else {
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Grant", fontSize = 12.sp)
            }
        }
    }
}
