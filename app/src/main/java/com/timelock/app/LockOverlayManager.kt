package com.timelock.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

class LockOverlayManager(
    private val context: Context,
    private val onUnlocked: (mode: String, lockedPackage: String?) -> Unit,
    private val onRequestBiometricActivity: (mode: String, lockedPackage: String?) -> Unit,
    private val onBackInAppLock: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var rootView: FrameLayout? = null
    private var currentMode: String = LockScreenActivity.MODE_SCREEN_LOCK
    private var currentLockedPackage: String? = null
    private var enteredPin: String = ""
    private var isErrorState: Boolean = false

    private var clockTextView: TextView? = null
    private var dateTextView: TextView? = null
    private var subtitleTextView: TextView? = null
    private var statusTextView: TextView? = null
    private val dotViews = ArrayList<View>(4)

    private val clockRunnable = object : Runnable {
        override fun run() {
            val prefs = VaultPreferences(context)
            val now = Calendar.getInstance()
            clockTextView?.text = TimePinHelper.getFormattedClock(prefs.use24Hour, now)
            dateTextView?.text = TimePinHelper.getFormattedDate(now)
            handler.postDelayed(this, 500L)
        }
    }

    val isShowing: Boolean
        get() = rootView != null

    fun show(mode: String, lockedPackage: String?) {
        currentMode = mode
        currentLockedPackage = lockedPackage
        enteredPin = ""
        isErrorState = false

        if (rootView != null) {
            updateHeaderAndDots()
            return
        }

        if (!PermissionHelper.hasOverlayPermission(context)) return

        val container = buildOverlayView()
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        runCatching {
            windowManager.addView(container, params)
            rootView = container
            updateHeaderAndDots()
            handler.removeCallbacks(clockRunnable)
            handler.post(clockRunnable)
        }
    }

    fun hide() {
        handler.removeCallbacks(clockRunnable)
        val view = rootView ?: return
        rootView = null
        dotViews.clear()
        runCatching {
            windowManager.removeViewImmediate(view)
        }
    }

    private fun buildOverlayView(): FrameLayout {
        val root = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    if (currentMode == LockScreenActivity.MODE_APP_LOCK) {
                        hide()
                        onBackInAppLock()
                    }
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        root.isFocusableInTouchMode = true
        root.requestFocus()
        val prefs = VaultPreferences(context)
        val wallpaperBitmap = prefs.loadLockWallpaperBitmap(context)
        if (wallpaperBitmap != null) {
            val wallpaperView = ImageView(context).apply {
                setImageBitmap(wallpaperBitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            root.addView(
                wallpaperView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            val scrim = View(context).apply {
                setBackgroundColor(Color.parseColor("#73000000"))
            }
            root.addView(
                scrim,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        } else {
            root.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.parseColor("#0B1020"),
                    Color.parseColor("#111936"),
                    Color.parseColor("#0A0E1A")
                )
            )
        }

        val mainColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(44), dp(24), dp(28))
        }

        val subtitle = TextView(context).apply {
            setTextColor(Color.parseColor("#60A5FA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }
        subtitleTextView = subtitle
        mainColumn.addView(subtitle)

        val clock = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 36f)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        clockTextView = clock
        mainColumn.addView(clock)

        val date = TextView(context).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
        }
        dateTextView = date
        mainColumn.addView(date)

        mainColumn.addView(SpaceView(0, dp(22)))

        val biometricAvailable = BiometricHelper.checkAvailability(context) == BiometricStatus.Available
        val showFingerprint = prefs.fingerprintEnabled && biometricAvailable
        val showPinKeypad = !prefs.fingerprintOnlyMode || !showFingerprint

        dotViews.clear()
        if (showPinKeypad) {
            val promptLabel = TextView(context).apply {
                text = "Enter PIN"
                setTextColor(Color.parseColor("#CBD5E1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                gravity = Gravity.CENTER
            }
            mainColumn.addView(promptLabel)

            mainColumn.addView(SpaceView(0, dp(14)))

            // 4 PIN Dots
            val dotsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            repeat(4) { index ->
                val dot = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
                        if (index > 0) marginStart = dp(18)
                    }
                }
                dotViews.add(dot)
                dotsRow.addView(dot)
            }
            mainColumn.addView(dotsRow)

            val status = TextView(context).apply {
                text = " "
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(14))
            }
            statusTextView = status
            mainColumn.addView(status)

            // Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("CLR", "0", "⌫")
            )
            for (rowDigits in rows) {
                val rowLayout = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    setPadding(0, dp(6), 0, dp(6))
                }
                rowDigits.forEachIndexed { idx, label ->
                    val isAction = label == "CLR" || label == "⌫"
                    val btn = createKeypadButton(label, isAction) {
                        handleKeyPress(label)
                    }
                    val lp = LinearLayout.LayoutParams(dp(68), dp(68)).apply {
                        if (idx > 0) marginStart = dp(24)
                    }
                    rowLayout.addView(btn, lp)
                }
                mainColumn.addView(rowLayout)
            }
        } else {
            mainColumn.addView(SpaceView(0, dp(60)))
            val fpOnlyPrompt = TextView(context).apply {
                text = "Use your fingerprint to unlock"
                setTextColor(Color.parseColor("#CBD5E1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                gravity = Gravity.CENTER
            }
            mainColumn.addView(fpOnlyPrompt)
            mainColumn.addView(SpaceView(0, dp(40)))
        }

        if (showFingerprint) {
            mainColumn.addView(SpaceView(0, dp(16)))

            // Front Fingerprint Scanner Button
            val fpButton = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(70), dp(70))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#331D4ED8"))
                    setStroke(dp(2), Color.parseColor("#60A5FA"))
                }
                setOnClickListener {
                    onRequestBiometricActivity(currentMode, currentLockedPackage)
                }
            }
            val fpIcon = ImageView(context).apply {
                setImageResource(R.drawable.ic_fingerprint)
                layoutParams = FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER)
            }
            fpButton.addView(fpIcon)
            mainColumn.addView(fpButton)

            val fpLabel = TextView(context).apply {
                text = "Tap to verify fingerprint"
                setTextColor(Color.parseColor("#93C5FD"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, 0)
            }
            mainColumn.addView(fpLabel)
        }

        root.addView(
            mainColumn,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        return root
    }

    private fun createKeypadButton(
        label: String,
        isAction: Boolean,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(if (isAction) Color.parseColor("#94A3B8") else Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label == "CLR") 14f else 24f)
            typeface = if (isAction) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            if (!isAction) {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#BF1E293B"))
                    setStroke(dp(1), Color.parseColor("#334155"))
                }
            }
            setOnClickListener { onClick() }
        }
    }

    private fun handleKeyPress(label: String) {
        if (isErrorState) return
        when (label) {
            "CLR" -> {
                enteredPin = ""
                statusTextView?.text = " "
                updateDots()
            }
            "⌫" -> {
                if (enteredPin.isNotEmpty()) {
                    enteredPin = enteredPin.dropLast(1)
                    updateDots()
                }
            }
            else -> {
                if (enteredPin.length >= 4) return
                enteredPin += label
                updateDots()

                if (enteredPin.length == 4) {
                    val prefs = VaultPreferences(context)
                    val customPin = if (currentMode == LockScreenActivity.MODE_APP_LOCK) {
                        prefs.getPinForApp(currentLockedPackage)
                    } else {
                        null
                    }
                    val expected = customPin ?: TimePinHelper.getCurrentTimePin(prefs.use24Hour)
                    if (enteredPin == expected) {
                        val mode = currentMode
                        val pkg = currentLockedPackage
                        hide()
                        onUnlocked(mode, pkg)
                    } else {
                        isErrorState = true
                        statusTextView?.setTextColor(Color.parseColor("#F87171"))
                        statusTextView?.text = "Incorrect PIN"
                        updateDots()
                        handler.postDelayed({
                            enteredPin = ""
                            isErrorState = false
                            statusTextView?.setTextColor(Color.parseColor("#94A3B8"))
                            statusTextView?.text = " "
                            updateDots()
                        }, 650L)
                    }
                }
            }
        }
    }

    private fun updateHeaderAndDots() {
        if (currentMode == LockScreenActivity.MODE_APP_LOCK && currentLockedPackage != null) {
            subtitleTextView?.visibility = View.VISIBLE
            subtitleTextView?.text = "Locked App: ${AppListHelper.getAppLabel(context, currentLockedPackage!!)}"
        } else {
            subtitleTextView?.visibility = View.GONE
        }
        statusTextView?.setTextColor(Color.parseColor("#94A3B8"))
        statusTextView?.text = " "
        updateDots()
    }

    private fun updateDots() {
        dotViews.forEachIndexed { index, view ->
            val filled = index < enteredPin.length
            val fillColor = when {
                isErrorState -> Color.parseColor("#EF4444")
                filled -> Color.parseColor("#60A5FA")
                else -> Color.TRANSPARENT
            }
            val borderColor = when {
                isErrorState -> Color.parseColor("#EF4444")
                filled -> Color.parseColor("#60A5FA")
                else -> Color.parseColor("#475569")
            }
            view.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(fillColor)
                setStroke(dp(2), borderColor)
            }
        }
    }

    private fun SpaceView(widthPx: Int = 0, heightPx: Int = 0): View {
        return View(context).apply {
            layoutParams = LinearLayout.LayoutParams(widthPx, heightPx)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
