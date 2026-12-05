package com.timelock.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class TimeLockService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastForegroundPackage: String? = null
    private var receiverRegistered = false
    private lateinit var overlayManager: LockOverlayManager

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenUnlockedThisSession = false
                    temporarilyUnlockedPackage = null
                    lastForegroundPackage = null
                    val prefs = VaultPreferences(context)
                    if (prefs.screenLockEnabled && PermissionHelper.hasOverlayPermission(context)) {
                        overlayManager.show(LockScreenActivity.MODE_SCREEN_LOCK, null)
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    val prefs = VaultPreferences(context)
                    if (prefs.screenLockEnabled &&
                        PermissionHelper.hasOverlayPermission(context) &&
                        !screenUnlockedThisSession &&
                        !isLockActivityVisible
                    ) {
                        overlayManager.show(LockScreenActivity.MODE_SCREEN_LOCK, null)
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    val prefs = VaultPreferences(context)
                    if (prefs.screenLockEnabled &&
                        PermissionHelper.hasOverlayPermission(context) &&
                        !screenUnlockedThisSession &&
                        !isLockActivityVisible
                    ) {
                        overlayManager.hide()
                        overlayManager.show(LockScreenActivity.MODE_SCREEN_LOCK, null)
                    }
                }
            }
        }
    }

    private val appPollRunnable = object : Runnable {
        override fun run() {
            checkForegroundApp()
            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        overlayManager = LockOverlayManager(
            context = this,
            onUnlocked = { mode, lockedPkg ->
                if (mode == LockScreenActivity.MODE_SCREEN_LOCK) {
                    screenUnlockedThisSession = true
                } else if (mode == LockScreenActivity.MODE_APP_LOCK && lockedPkg != null) {
                    temporarilyUnlockedPackage = lockedPkg
                }
            },
            onRequestBiometricActivity = { mode, lockedPkg ->
                overlayManager.hide()
                launchLockActivity(mode = mode, lockedPackage = lockedPkg)
            },
            onBackInAppLock = {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(homeIntent)
            }
        )
        createNotificationChannel()
        startAsForeground()
        registerScreenReceiver()
        handler.post(appPollRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = VaultPreferences(this)
        if (!prefs.isServiceNeeded()) {
            overlayManager.hide()
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_HIDE_OVERLAY -> overlayManager.hide()
            ACTION_SHOW_OVERLAY_IF_LOCKED -> {
                val mode = intent.getStringExtra(LockScreenActivity.EXTRA_MODE) ?: LockScreenActivity.MODE_SCREEN_LOCK
                val pkg = intent.getStringExtra(LockScreenActivity.EXTRA_LOCKED_PACKAGE)
                if (mode == LockScreenActivity.MODE_SCREEN_LOCK && prefs.screenLockEnabled && !screenUnlockedThisSession) {
                    overlayManager.show(mode, null)
                } else if (mode == LockScreenActivity.MODE_APP_LOCK && pkg != null && pkg != temporarilyUnlockedPackage) {
                    overlayManager.show(mode, pkg)
                }
            }
        }

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
        handler.removeCallbacks(appPollRunnable)
        handler.post(appPollRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        handler.removeCallbacks(appPollRunnable)
        overlayManager.hide()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TimeLock Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Real-Time Screen Lock and App Lock active"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefs = VaultPreferences(this)
        val statusParts = mutableListOf<String>()
        if (prefs.screenLockEnabled) statusParts.add("Screen Lock ON")
        if (prefs.appLockEnabled && prefs.lockedPackages.isNotEmpty()) {
            statusParts.add("${prefs.lockedPackages.size} apps locked")
        }
        val contentText = if (statusParts.isEmpty()) {
            "Real-time Time PIN protection active"
        } else {
            statusParts.joinToString(" • ")
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TimeLock Active")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun checkForegroundApp() {
        val prefs = VaultPreferences(this)
        if (!prefs.appLockEnabled || prefs.lockedPackages.isEmpty()) return
        if (!PermissionHelper.hasUsageStatsPermission(this) || !PermissionHelper.hasOverlayPermission(this)) return

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!powerManager.isInteractive) return

        val currentPkg = getForegroundPackage() ?: return
        if (currentPkg == packageName) {
            temporarilyUnlockedPackage = null
            lastForegroundPackage = currentPkg
            return
        }

        if (currentPkg != lastForegroundPackage) {
            if (temporarilyUnlockedPackage != null && currentPkg != temporarilyUnlockedPackage) {
                temporarilyUnlockedPackage = null
            }
            lastForegroundPackage = currentPkg
        }

        if (currentPkg in prefs.lockedPackages &&
            currentPkg != temporarilyUnlockedPackage &&
            !isLockActivityVisible &&
            !overlayManager.isShowing
        ) {
            overlayManager.show(mode = LockScreenActivity.MODE_APP_LOCK, lockedPackage = currentPkg)
        }
    }

    private fun getForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val beginTime = endTime - 60_000L
        val events = usm.queryEvents(beginTime, endTime)
        val event = UsageEvents.Event()
        var latestPkg: String? = null
        var latestTime = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            val isResumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            if (isResumed && event.timeStamp >= latestTime) {
                latestTime = event.timeStamp
                latestPkg = event.packageName
            }
        }

        if (latestPkg != null) return latestPkg

        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, endTime - 60_000L, endTime)
        val recent = stats?.maxByOrNull { it.lastTimeUsed }
        if (recent != null && recent.lastTimeUsed > 0L) {
            return recent.packageName
        }

        return lastForegroundPackage
    }

    private fun launchLockActivity(mode: String, lockedPackage: String?) {
        val intent = Intent(this, LockScreenActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(LockScreenActivity.EXTRA_MODE, mode)
            if (lockedPackage != null) {
                putExtra(LockScreenActivity.EXTRA_LOCKED_PACKAGE, lockedPackage)
            }
        }
        startActivity(intent)
    }

    companion object {
        private const val CHANNEL_ID = "timelock_service_channel"
        private const val NOTIFICATION_ID = 1001
        private const val POLL_INTERVAL_MS = 450L

        const val ACTION_HIDE_OVERLAY = "com.timelock.app.ACTION_HIDE_OVERLAY"
        const val ACTION_SHOW_OVERLAY_IF_LOCKED = "com.timelock.app.ACTION_SHOW_OVERLAY_IF_LOCKED"

        @Volatile
        var isServiceRunning: Boolean = false

        @Volatile
        var isLockActivityVisible: Boolean = false

        @Volatile
        var screenUnlockedThisSession: Boolean = false

        @Volatile
        var temporarilyUnlockedPackage: String? = null

        fun syncServiceState(context: Context) {
            val prefs = VaultPreferences(context)
            val intent = Intent(context, TimeLockService::class.java)
            if (prefs.isServiceNeeded() && PermissionHelper.hasOverlayPermission(context)) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        }

        fun reShowOverlayIfStillLocked(context: Context, mode: String, lockedPackage: String?) {
            val prefs = VaultPreferences(context)
            if (!prefs.isServiceNeeded() || !PermissionHelper.hasOverlayPermission(context)) return
            val intent = Intent(context, TimeLockService::class.java).apply {
                action = ACTION_SHOW_OVERLAY_IF_LOCKED
                putExtra(LockScreenActivity.EXTRA_MODE, mode)
                if (lockedPackage != null) {
                    putExtra(LockScreenActivity.EXTRA_LOCKED_PACKAGE, lockedPackage)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
