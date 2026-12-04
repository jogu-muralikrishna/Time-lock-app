package com.timelock.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun LockScreen(
    use24Hour: Boolean,
    biometricStatus: BiometricStatus,
    subtitleLabel: String = "Locked",
    fingerprintEnabled: Boolean = true,
    fingerprintOnlyMode: Boolean = false,
    expectedCustomPin: String? = null,
    onUnlockSuccess: (method: String) -> Unit,
    onRequestBiometric: () -> Unit,
    onOpenBiometricSettings: () -> Unit = {},
    biometricError: String?
) {
    val haptic = LocalHapticFeedback.current
    var enteredPin by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var currentTimeText by remember { mutableStateOf("") }
    var currentDateText by remember { mutableStateOf("") }

    // Update live clock every 500ms so the time-based PIN is always in sync in real time.
    LaunchedEffect(use24Hour) {
        while (true) {
            val now = Calendar.getInstance()
            currentTimeText = TimePinHelper.getFormattedClock(use24Hour, now)
            currentDateText = TimePinHelper.getFormattedDate(now)
            delay(500L)
        }
    }

    LaunchedEffect(biometricError) {
        if (biometricError != null) {
            statusMessage = biometricError
        }
    }

    LaunchedEffect(isError) {
        if (isError) {
            delay(650L)
            enteredPin = ""
            isError = false
            statusMessage = null
        }
    }

    fun onDigitPressed(digit: String) {
        if (isError || enteredPin.length >= 4) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val nextPin = enteredPin + digit
        enteredPin = nextPin

        if (nextPin.length == 4) {
            val expectedPin = expectedCustomPin ?: TimePinHelper.getCurrentTimePin(use24Hour)
            if (nextPin == expectedPin) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onUnlockSuccess(if (expectedCustomPin != null) "Custom PIN" else "Time PIN ($expectedPin)")
            } else {
                isError = true
                statusMessage = "Incorrect PIN"
            }
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0B1020),
            Color(0xFF111936),
            Color(0xFF0A0E1A)
        )
    )

    val showPinKeypad = !fingerprintOnlyMode || !fingerprintEnabled || biometricStatus != BiometricStatus.Available
    val showFingerprint = fingerprintEnabled
    val context = LocalContext.current
    val wallpaperBitmap = remember {
        VaultPreferences(context).loadLockWallpaperBitmap(context)?.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        if (wallpaperBitmap != null) {
            Image(
                bitmap = wallpaperBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Clock & Optional App Label (no lock logo)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 20.dp)
            ) {
                if (subtitleLabel.isNotBlank()) {
                    Text(
                        text = subtitleLabel,
                        color = Color(0xFF93C5FD),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = currentTimeText,
                color = Color.White,
                fontSize = 36.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 1.sp
            )
            Text(
                text = currentDateText,
                color = Color(0xFF94A3B8),
                fontSize = 13.sp
            )
        }

        // PIN Dots & Status Message
        if (showPinKeypad) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Enter PIN",
                    color = Color(0xFFCBD5E1),
                    fontSize = 14.sp
                )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { index ->
                    val filled = index < enteredPin.length
                    val dotColor by animateColorAsState(
                        targetValue = when {
                            isError -> Color(0xFFEF4444)
                            filled -> Color(0xFF60A5FA)
                            else -> Color.Transparent
                        },
                        label = "dotColor"
                    )
                    val borderColor = when {
                        isError -> Color(0xFFEF4444)
                        filled -> Color(0xFF60A5FA)
                        else -> Color(0xFF475569)
                    }
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(2.dp, borderColor, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = statusMessage ?: " ",
                    color = if (isError) Color(0xFFF87171) else Color(0xFF94A3B8),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Numeric Keypad
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            rows.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { digit ->
                        KeypadDigitButton(
                            label = digit,
                            onClick = { onDigitPressed(digit) }
                        )
                    }
                }
            }

            // Bottom Keypad Row: Clear, 0, Backspace
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (!isError) {
                                enteredPin = ""
                                statusMessage = null
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CLR",
                        color = Color(0xFF94A3B8),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                KeypadDigitButton(
                    label = "0",
                    onClick = { onDigitPressed("0") }
                )

                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (!isError && enteredPin.isNotEmpty()) {
                                enteredPin = enteredPin.dropLast(1)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Backspace",
                        tint = Color(0xFFCBD5E1),
                        modifier = Modifier.size(24.dp)
                    )
                }
                }
            }
        } else {
            Text(
                text = statusMessage ?: "Use your fingerprint to unlock",
                color = Color(0xFFCBD5E1),
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
        }

        // Front In-Display Style Fingerprint Scanner
        if (showFingerprint) {
            FrontFingerprintScanner(
                biometricStatus = biometricStatus,
                onTap = {
                    when (biometricStatus) {
                        BiometricStatus.Available -> {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRequestBiometric()
                        }
                        BiometricStatus.NoneEnrolled -> {
                            statusMessage = "No fingerprint enrolled — opening Settings"
                            onOpenBiometricSettings()
                        }
                        BiometricStatus.Unavailable -> {
                            statusMessage = "Fingerprint hardware unavailable on this device"
                        }
                    }
                }
            )
        } else {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }
}

@Composable
private fun FrontFingerprintScanner(
    biometricStatus: BiometricStatus,
    onTap: () -> Unit
) {
    val isReady = biometricStatus == BiometricStatus.Available
    val pulseTransition = rememberInfiniteTransition(label = "fpPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isReady) 1.15f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(88.dp)
        ) {
            if (isReady) {
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                        .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(CircleShape)
                    .background(
                        if (isReady) Color(0xFF1D4ED8).copy(alpha = 0.32f)
                        else Color(0xFF1E293B)
                    )
                    .border(
                        width = 2.dp,
                        color = if (isReady) Color(0xFF60A5FA) else Color(0xFF475569),
                        shape = CircleShape
                    )
                    .clickable(onClick = onTap),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = "Front Fingerprint Scanner",
                    tint = if (isReady) Color(0xFF93C5FD) else Color(0xFF64748B),
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = when (biometricStatus) {
                BiometricStatus.Available -> "Tap to verify fingerprint"
                BiometricStatus.NoneEnrolled -> "No fingerprint enrolled • Tap to open Settings"
                BiometricStatus.Unavailable -> "Biometric unavailable"
            },
            color = if (isReady) Color(0xFF93C5FD) else Color(0xFF94A3B8),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun KeypadDigitButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(Color(0xFF1E293B).copy(alpha = 0.75f))
            .border(1.dp, Color(0xFF334155), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Normal,
            style = MaterialTheme.typography.headlineMedium
        )
    }
}
