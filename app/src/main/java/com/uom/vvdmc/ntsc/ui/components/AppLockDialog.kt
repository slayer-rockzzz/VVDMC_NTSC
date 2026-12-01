package com.uom.vvdmc.ntsc.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.HapticIntensity
import com.uom.vvdmc.ntsc.util.PinSecurityHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun Context.findFragmentActivity(): FragmentActivity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}

object AppLockManager {
    private const val PREFS_NAME = "app_lock_prefs"
    private const val KEY_IS_LOCKED = "is_locked"
    private const val KEY_PIN_CODE = "pin_code"
    private const val KEY_ADMIN_PIN_HASH = "admin_pin_hash"
    private const val KEY_ADMIN_PIN_LENGTH = "admin_pin_length"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
    const val AUTO_RELOCK_TIMEOUT_MS = 30_000L

    fun isLockEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_IS_LOCKED, false)
    }

    fun setLockEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IS_LOCKED, enabled)
            .apply()
    }

    fun getAdminPinHash(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedHash = prefs.getString(KEY_ADMIN_PIN_HASH, null)
        if (!storedHash.isNullOrBlank()) return storedHash
        val legacyPlain = prefs.getString(KEY_PIN_CODE, "1234").orEmpty().ifBlank { "1234" }
        return PinSecurityHelper.sha256Pin(legacyPlain)
    }

    fun getPinLength(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_ADMIN_PIN_LENGTH)) {
            return prefs.getInt(KEY_ADMIN_PIN_LENGTH, 4).coerceIn(4, 6)
        }
        val legacyPlain = prefs.getString(KEY_PIN_CODE, "1234").orEmpty().ifBlank { "1234" }
        return legacyPlain.length.coerceIn(4, 6)
    }

    fun verifyPin(context: Context, rawPin: String): Boolean {
        return PinSecurityHelper.verifyPin(rawPin, getAdminPinHash(context))
    }

    fun isDefaultPin(context: Context): Boolean {
        return verifyPin(context, "1234")
    }

    fun setPin(context: Context, pin: String) {
        val cleanPin = pin.trim().ifBlank { "1234" }
        val hash = PinSecurityHelper.sha256Pin(cleanPin)
        val len = cleanPin.length.coerceIn(4, 6)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ADMIN_PIN_HASH, hash)
            .putInt(KEY_ADMIN_PIN_LENGTH, len)
            .remove(KEY_PIN_CODE)
            .apply()
        FirebaseSyncManager.pushAdminPinHash(hash, len)
    }

    fun setSyncedAdminPinHash(context: Context, pinHash: String, pinLength: Int) {
        if (pinHash.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ADMIN_PIN_HASH, pinHash)
            .putInt(KEY_ADMIN_PIN_LENGTH, pinLength.coerceIn(4, 6))
            .remove(KEY_PIN_CODE)
            .apply()
    }

    fun isBiometricEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BIOMETRIC_ENABLED, true)
    }

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BIOMETRIC_ENABLED, enabled)
            .apply()
    }

    fun canAuthenticateBiometric(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        return biometricManager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }
}

@Composable
fun AppLockSettingsDialog(
    onLogoutAllAdminDevices: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isLocked by remember { mutableStateOf(AppLockManager.isLockEnabled(context)) }
    val isUsingDefaultPin = remember { AppLockManager.isDefaultPin(context) }
    var pinInput by remember { mutableStateOf("") }
    var isBiometricEnabled by remember { mutableStateOf(AppLockManager.isBiometricEnabled(context)) }
    val isBiometricHardwareAvailable = remember { AppLockManager.canAuthenticateBiometric(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Security & App Lock", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Admin & Sensitive Action PIN Setup (Always accessible & synced across devices)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(10.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Password, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Admin Security PIN (4–6 Digits)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        if (isUsingDefaultPin) {
                            Text(
                                text = "Default PIN (1234) is active — please set a custom Admin PIN.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                if (it.length <= 6 && it.all { char -> char.isDigit() }) {
                                    pinInput = it
                                }
                            },
                            label = { Text(if (isUsingDefaultPin) "Set New Admin PIN" else "Change Admin PIN (Optional)") },
                            placeholder = {
                                Text(if (isUsingDefaultPin) "Enter 4–6 digit PIN" else "PIN saved & synced — enter to change")
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Used for Admin Login, Sensitive Actions, and Startup App Lock across devices.",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                if (pinInput.isNotEmpty() && pinInput.length < 4) {
                                    Toast.makeText(context, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                                    return@OutlinedButton
                                }
                                AppLockManager.setLockEnabled(context, isLocked)
                                if (pinInput.length >= 4) {
                                    AppLockManager.setPin(context, pinInput)
                                }
                                AppLockManager.setBiometricEnabled(context, isBiometricEnabled)
                                onLogoutAllAdminDevices()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (pinInput.length >= 4) "Save PIN & Log Out All Devices" else "Log Out of All Devices",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Enable Startup App Lock", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            "Require PIN or Biometrics at startup",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isLocked,
                        onCheckedChange = {
                            AppHaptics.performHaptic(context)
                            isLocked = it
                        }
                    )
                }

                if (isLocked) {
                    // Biometric (Fingerprint / Face)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(10.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Biometric Unlock", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        if (isBiometricHardwareAvailable) {
                                            "Fingerprint / Face Unlock active"
                                        } else {
                                            "Hardware not enrolled on device"
                                        },
                                        fontSize = 11.sp,
                                        color = if (isBiometricHardwareAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Switch(
                                checked = isBiometricEnabled,
                                enabled = isBiometricHardwareAvailable,
                                onCheckedChange = {
                                    AppHaptics.performHaptic(context)
                                    isBiometricEnabled = it
                                }
                            )
                        }
                    }

                    Text(
                        text = "Both PIN and Biometric remain active simultaneously for quick, secure authentication.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 15.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    AppHaptics.performHaptic(context)
                    if (pinInput.isNotEmpty() && pinInput.length < 4) {
                        Toast.makeText(context, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val prevLocked = AppLockManager.isLockEnabled(context)
                    val prevBio = AppLockManager.isBiometricEnabled(context)
                    val pinChanged = pinInput.length >= 4
                    AppLockManager.setLockEnabled(context, isLocked)
                    if (pinChanged) {
                        AppLockManager.setPin(context, pinInput)
                    }
                    AppLockManager.setBiometricEnabled(context, isBiometricEnabled)
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.AUTH_SECURITY,
                        action = "Security & App Lock Updated",
                        details = buildString {
                            append("App Lock: ${if (prevLocked) "ON" else "OFF"} -> ${if (isLocked) "ON" else "OFF"}")
                            append(" | Biometric: ${if (prevBio) "ON" else "OFF"} -> ${if (isBiometricEnabled) "ON" else "OFF"}")
                            if (pinChanged) append(" | Admin PIN updated & synced")
                        }
                    )
                    Toast.makeText(context, "Security settings saved!", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                }
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Dedicated Full-Screen PIN & Biometric Lock Screen matching custom design
 */
@Composable
fun AppUnlockScreen(
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val expectedPinLength = remember { AppLockManager.getPinLength(context) }
    val isBiometricEnabled = remember { AppLockManager.isBiometricEnabled(context) }
    val canUseBiometric = remember { AppLockManager.canAuthenticateBiometric(context) && isBiometricEnabled }
    val isDark = LocalIsDarkTheme.current

    var enteredPin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableStateOf(0) }
    var lockoutUntilMs by remember { mutableStateOf(0L) }
    var lockoutRemainingSec by remember { mutableStateOf(0) }

    LaunchedEffect(lockoutUntilMs) {
        while (true) {
            val remMs = PinSecurityHelper.getLockoutRemainingMs(lockoutUntilMs)
            if (remMs <= 0L) {
                lockoutRemainingSec = 0
                break
            }
            lockoutRemainingSec = ((remMs + 999L) / 1000L).toInt()
            delay(500L)
        }
    }

    fun launchBiometricPrompt() {
        val activity = context.findFragmentActivity() ?: return
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Non-Teaching Staff App")
                .setSubtitle("Authenticate using your Fingerprint or enter PIN")
                .setNegativeButtonText("Use PIN")
                .build()

            val biometricPrompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        AppHaptics.performHaptic(activity)
                        ActivityLogger.log(
                            context = activity,
                            category = LogCategory.AUTH_SECURITY,
                            action = "App Unlocked (Biometric)",
                            details = "Admin app lock passed via Fingerprint/Biometric",
                            actorRole = LogActorRole.ADMIN,
                            actorId = -1L,
                            actorName = "Admin"
                        )
                        onUnlocked()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        AppHaptics.performHaptic(activity, HapticIntensity.STRONG)
                    }
                }
            )
            biometricPrompt.authenticate(promptInfo)
        } catch (_: Exception) {}
    }

    // Automatically trigger BiometricPrompt once on launch if available
    LaunchedEffect(Unit) {
        if (canUseBiometric) {
            launchBiometricPrompt()
        }
    }

    fun handleDigit(d: String) {
        if (lockoutRemainingSec > 0) {
            AppHaptics.performHaptic(context, HapticIntensity.STRONG)
            Toast.makeText(context, "Locked out. Try again in ${lockoutRemainingSec}s", Toast.LENGTH_SHORT).show()
            return
        }
        AppHaptics.performHaptic(context, HapticIntensity.LIGHT)
        if (enteredPin.length < expectedPinLength) {
            val nextPin = enteredPin + d
            enteredPin = nextPin
            if (nextPin.length == expectedPinLength) {
                if (AppLockManager.verifyPin(context, nextPin)) {
                    failedAttempts = 0
                    lockoutUntilMs = 0L
                    AppHaptics.performHaptic(context, HapticIntensity.MEDIUM)
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.AUTH_SECURITY,
                        action = "App Unlocked (PIN)",
                        details = "Admin app lock passed via PIN",
                        actorRole = LogActorRole.ADMIN,
                        actorId = -1L,
                        actorName = "Admin"
                    )
                    onUnlocked()
                } else {
                    AppHaptics.performHaptic(context, HapticIntensity.STRONG)
                    showError = true
                    val nextFailed = failedAttempts + 1
                    failedAttempts = nextFailed
                    if (nextFailed >= PinSecurityHelper.MAX_FAILED_PIN_ATTEMPTS) {
                        lockoutUntilMs = System.currentTimeMillis() + PinSecurityHelper.PIN_LOCKOUT_DURATION_MS
                        failedAttempts = 0
                    }
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.AUTH_SECURITY,
                        action = "Failed App Lock PIN Attempt",
                        details = "Incorrect PIN entered on app lock screen (attempt $nextFailed)",
                        actorRole = LogActorRole.SYSTEM,
                        actorId = 0L,
                        actorName = "Security"
                    )
                    Toast.makeText(
                        context,
                        if (lockoutUntilMs > System.currentTimeMillis()) "Too many failed attempts. Wait 30s." else "Incorrect PIN",
                        Toast.LENGTH_SHORT
                    ).show()
                    coroutineScope.launch {
                        delay(400)
                        enteredPin = ""
                        showError = false
                    }
                }
            }
        }
    }

    fun handleBackspace() {
        AppHaptics.performHaptic(context, HapticIntensity.LIGHT)
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)
            showError = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (isDark) Color(0xFF0F172A) else Color(0xFFF3F7FD)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        if (isDark) listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                        else listOf(Color(0xFFF6F9FE), Color(0xFFE8F1FC))
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                // 1. Top Section: Crest / Emblem & App Title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(76.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.5.dp, Color(0xFFD4AF37)),
                        shadowElevation = 3.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "Institution Emblem",
                                tint = Color(0xFFB8860B),
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "NTSC",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E3A8A),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Non-Teaching Staff Attendance Portal",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // 2. Middle Section: Big Blue Lock, Subtitle & 4 PIN Dots
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock",
                        tint = Color(0xFF0288D1),
                        modifier = Modifier.size(54.dp)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "🔒",
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (lockoutRemainingSec > 0) "Too many failed attempts — wait ${lockoutRemainingSec}s" else "Enter PIN or Fingerprint",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (lockoutRemainingSec > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // PIN Dots Indicator (4 to 6 digits)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        for (i in 0 until expectedPinLength) {
                            val isFilled = i < enteredPin.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(
                                        color = when {
                                            showError -> Color(0xFFD32F2F)
                                            isFilled -> Color(0xFF0288D1)
                                            isDark -> Color(0xFF334155)
                                            else -> Color(0xFFCFE0F2)
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }

                // 3. Bottom Section: 3x4 Circular Numeric Keypad
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    // Row 1: 1, 2, 3
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        KeypadNumberButton("1") { handleDigit("1") }
                        KeypadNumberButton("2") { handleDigit("2") }
                        KeypadNumberButton("3") { handleDigit("3") }
                    }

                    // Row 2: 4, 5, 6
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        KeypadNumberButton("4") { handleDigit("4") }
                        KeypadNumberButton("5") { handleDigit("5") }
                        KeypadNumberButton("6") { handleDigit("6") }
                    }

                    // Row 3: 7, 8, 9
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        KeypadNumberButton("7") { handleDigit("7") }
                        KeypadNumberButton("8") { handleDigit("8") }
                        KeypadNumberButton("9") { handleDigit("9") }
                    }

                    // Row 4: Biometric, 0, Backspace
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        // Biometric Fingerprint Button
                        KeypadActionButton(
                            onClick = {
                                if (canUseBiometric) {
                                    AppHaptics.performHaptic(context, HapticIntensity.LIGHT)
                                    launchBiometricPrompt()
                                } else {
                                    Toast.makeText(context, "Biometric unlock not available", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Use Biometric",
                                tint = if (canUseBiometric) Color(0xFF0288D1) else Color.Gray,
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        // 0 Button
                        KeypadNumberButton("0") { handleDigit("0") }

                        // Backspace Button
                        KeypadActionButton(
                            onClick = { handleBackspace() }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Backspace,
                                contentDescription = "Backspace",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadNumberButton(
    digit: String,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = Modifier
            .size(72.dp)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (isDark) Color(0xFF1E293B) else Color.White,
        border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)),
        shadowElevation = 1.5.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun KeypadActionButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = Modifier
            .size(72.dp)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (isDark) Color(0xFF1E293B) else Color.White,
        border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)),
        shadowElevation = 1.5.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}
