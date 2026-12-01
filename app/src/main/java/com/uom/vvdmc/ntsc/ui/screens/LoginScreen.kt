package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import com.uom.vvdmc.ntsc.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.ui.components.AppLockManager
import com.uom.vvdmc.ntsc.ui.components.findFragmentActivity
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.AppUpdateManager
import com.uom.vvdmc.ntsc.util.PinSecurityHelper
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    employees: List<Employee>,
    onAdminLoginSuccess: () -> Unit,
    onEmployeeLoginSuccess: (Employee) -> Unit
) {
    val context = LocalContext.current
    var isAdminUnlocked by remember { mutableStateOf(false) }
    var selectedLoginType by remember { mutableIntStateOf(1) } // Default 1 = Employee

    // Admin State
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var showAdminPin by remember { mutableStateOf(false) }
    var adminFailedAttempts by remember { mutableIntStateOf(0) }
    var adminLockoutUntilMs by remember { mutableStateOf(0L) }
    var adminLockoutRemainingSec by remember { mutableIntStateOf(0) }

    // Employee State
    var selectedEmployee by remember { mutableStateOf(employees.firstOrNull()) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var empPasswordInput by remember { mutableStateOf("") }
    var empPasswordError by remember { mutableStateOf(false) }
    var showEmpPin by remember { mutableStateOf(false) }
    var empFailedAttempts by remember { mutableIntStateOf(0) }
    var empLockoutUntilMs by remember { mutableStateOf(0L) }
    var empLockoutRemainingSec by remember { mutableIntStateOf(0) }
    var loginTriggered by remember { mutableStateOf(false) }

    fun submitAdminLogin() {
        if (loginTriggered) return
        AppHaptics.performHaptic(context)
        if (adminLockoutRemainingSec > 0) {
            Toast.makeText(context, "Please wait ${adminLockoutRemainingSec}s before trying again", Toast.LENGTH_SHORT).show()
            return
        }
        if (AppLockManager.verifyPin(context, pinInput)) {
            loginTriggered = true
            adminFailedAttempts = 0
            adminLockoutUntilMs = 0L
            onAdminLoginSuccess()
        } else {
            pinError = true
            val nextFailed = adminFailedAttempts + 1
            adminFailedAttempts = nextFailed
            if (nextFailed >= PinSecurityHelper.MAX_FAILED_PIN_ATTEMPTS) {
                adminLockoutUntilMs = System.currentTimeMillis() + PinSecurityHelper.PIN_LOCKOUT_DURATION_MS
                adminFailedAttempts = 0
            }
            ActivityLogger.log(
                context = context,
                category = LogCategory.AUTH_SECURITY,
                action = "Failed Admin Login Attempt",
                details = "Incorrect Admin PIN entered at login screen (attempt $nextFailed)",
                actorRole = LogActorRole.ADMIN,
                actorId = -1L,
                actorName = "Admin (Unauthenticated)"
            )
        }
    }

    fun submitEmployeeLogin() {
        if (loginTriggered) return
        if (empLockoutRemainingSec > 0) {
            Toast.makeText(context, "Please wait ${empLockoutRemainingSec}s before trying again", Toast.LENGTH_SHORT).show()
            return
        }
        selectedEmployee?.let { emp ->
            AppHaptics.performHaptic(context)
            if (PinSecurityHelper.verifyPin(empPasswordInput, emp.password)) {
                loginTriggered = true
                empFailedAttempts = 0
                empLockoutUntilMs = 0L
                onEmployeeLoginSuccess(emp)
            } else {
                empPasswordError = true
                val nextFailed = empFailedAttempts + 1
                empFailedAttempts = nextFailed
                if (nextFailed >= PinSecurityHelper.MAX_FAILED_PIN_ATTEMPTS) {
                    empLockoutUntilMs = System.currentTimeMillis() + PinSecurityHelper.PIN_LOCKOUT_DURATION_MS
                    empFailedAttempts = 0
                }
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.AUTH_SECURITY,
                    action = "Failed Employee Login Attempt",
                    details = "Incorrect PIN entered for ${emp.name} (attempt $nextFailed)",
                    actorRole = LogActorRole.EMPLOYEE,
                    actorId = emp.id,
                    actorName = emp.name,
                    targetEmployee = emp
                )
            }
        } ?: run {
            Toast.makeText(context, "Please select an employee", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(adminLockoutUntilMs) {
        while (true) {
            val remMs = PinSecurityHelper.getLockoutRemainingMs(adminLockoutUntilMs)
            if (remMs <= 0L) {
                adminLockoutRemainingSec = 0
                break
            }
            adminLockoutRemainingSec = ((remMs + 999L) / 1000L).toInt()
            kotlinx.coroutines.delay(500L)
        }
    }

    LaunchedEffect(empLockoutUntilMs) {
        while (true) {
            val remMs = PinSecurityHelper.getLockoutRemainingMs(empLockoutUntilMs)
            if (remMs <= 0L) {
                empLockoutRemainingSec = 0
                break
            }
            empLockoutRemainingSec = ((remMs + 999L) / 1000L).toInt()
            kotlinx.coroutines.delay(500L)
        }
    }

    LaunchedEffect(employees) {
        val current = selectedEmployee
        selectedEmployee = if (current != null) {
            employees.firstOrNull { it.id == current.id } ?: employees.firstOrNull()
        } else {
            employees.firstOrNull()
        }
    }



    val versionName = remember { AppUpdateManager.getCurrentVersionName(context) }
    val versionCode = remember { AppUpdateManager.getCurrentVersionCode(context) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.weight(1f))

                Column(
                    modifier = Modifier.fillMaxWidth(0.95f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                // Header Logo & Title (Long press for 5s to unlock Admin Login)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(90.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = {
                                    AppHaptics.performHaptic(context)
                                    isAdminUnlocked = !isAdminUnlocked
                                    if (isAdminUnlocked) {
                                        selectedLoginType = 0
                                        Toast.makeText(context, "Admin Login Mode Unlocked!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        selectedLoginType = 1
                                        Toast.makeText(context, "Admin Mode Hidden", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        },
                    shadowElevation = 8.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(R.drawable.non_teaching_staff_logo),
                            contentDescription = "App Logo",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "VVDMC NTSC Portal",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Non-Teaching Staff Attendance & Payment System",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
                )

                // Login Card Container
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        if (isAdminUnlocked) {
                            // Tabs for Admin vs Employee Login (Only visible when unlocked)
                            TabRow(
                                selectedTabIndex = selectedLoginType,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                indicator = {}
                            ) {
                                Tab(
                                    selected = selectedLoginType == 0,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedLoginType = 0
                                    },
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.AdminPanelSettings,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Admin Login", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                )
                                Tab(
                                    selected = selectedLoginType == 1,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedLoginType = 1
                                    },
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Employee", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(24.dp))
                        }

                        if (selectedLoginType == 0) {
                            // --- ADMIN LOGIN FORM ---
                            Text(
                                text = "Admin Authorization Required",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enter Admin PIN",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            if (remember { AppLockManager.isDefaultPin(context) }) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp)
                                ) {
                                    Text(
                                        text = "Default Admin PIN (1234) is active. Please change it in Menu → Security & App Lock.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { input ->
                                    val filtered = input.filter { it.isDigit() }.take(6)
                                    pinInput = filtered
                                    pinError = false
                                    if (!loginTriggered &&
                                        adminLockoutRemainingSec == 0 &&
                                        filtered.length >= 4 &&
                                        AppLockManager.verifyPin(context, filtered)
                                    ) {
                                        loginTriggered = true
                                        AppHaptics.performHaptic(context)
                                        adminFailedAttempts = 0
                                        adminLockoutUntilMs = 0L
                                        onAdminLoginSuccess()
                                    }
                                },
                                label = { Text("Admin Security PIN") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showAdminPin = !showAdminPin }) {
                                        Icon(
                                            imageVector = if (showAdminPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showAdminPin) "Hide PIN" else "Show PIN"
                                        )
                                    }
                                },
                                visualTransformation = if (showAdminPin) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitAdminLogin() }
                                ),
                                isError = pinError,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            if (adminLockoutRemainingSec > 0) {
                                Text(
                                    text = "Too many failed PIN attempts. Try again in ${adminLockoutRemainingSec}s.",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                )
                            } else if (pinError) {
                                Text(
                                    text = "Invalid Admin PIN. Please try again.",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            Button(
                                onClick = { submitAdminLogin() },
                                enabled = adminLockoutRemainingSec == 0,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    if (adminLockoutRemainingSec > 0) "Locked (${adminLockoutRemainingSec}s)" else "Sign In as Admin",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        } else {
                            // --- EMPLOYEE LOGIN FORM ---
                            Text(
                                text = "Employee Portal Access",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Select your employee profile to access duty attendance & salary dashboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            ExposedDropdownMenuBox(
                                expanded = dropdownExpanded,
                                onExpandedChange = { dropdownExpanded = !dropdownExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = selectedEmployee?.name ?: "Select Staff Member",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Select Employee") },
                                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary
                                    )
                                )

                                ExposedDropdownMenu(
                                    expanded = dropdownExpanded,
                                    onDismissRequest = { dropdownExpanded = false }
                                ) {
                                    employees.forEach { emp ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(emp.name, fontWeight = FontWeight.SemiBold)
                                                    Text(
                                                        "${emp.designation} • Rate: ₹${emp.perDayRate.toInt()}/day",
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            onClick = {
                                                AppHaptics.performHaptic(context)
                                                if (selectedEmployee?.id != emp.id) {
                                                    empPasswordInput = ""
                                                    empPasswordError = false
                                                }
                                                selectedEmployee = emp
                                                dropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            selectedEmployee?.let { emp ->
                                OutlinedTextField(
                                    value = empPasswordInput,
                                    onValueChange = { input ->
                                        val filtered = input.filter { it.isDigit() }.take(4)
                                        empPasswordInput = filtered
                                        empPasswordError = false
                                        if (!loginTriggered &&
                                            empLockoutRemainingSec == 0 &&
                                            filtered.isNotEmpty() &&
                                            PinSecurityHelper.verifyPin(filtered, emp.password)
                                        ) {
                                            loginTriggered = true
                                            AppHaptics.performHaptic(context)
                                            empFailedAttempts = 0
                                            empLockoutUntilMs = 0L
                                            onEmployeeLoginSuccess(emp)
                                        }
                                    },
                                    label = { Text("4-Digit Employee PIN") },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showEmpPin = !showEmpPin }) {
                                            Icon(
                                                imageVector = if (showEmpPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (showEmpPin) "Hide PIN" else "Show PIN"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showEmpPin) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.NumberPassword,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { submitEmployeeLogin() }
                                    ),
                                    isError = empPasswordError,
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary
                                    )
                                )

                                if (empLockoutRemainingSec > 0) {
                                    Text(
                                        text = "Too many failed PIN attempts. Try again in ${empLockoutRemainingSec}s.",
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                } else if (empPasswordError) {
                                    Text(
                                        text = "Incorrect PIN. Please try again.",
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                }

                                Text(
                                    text = "Forgot your PIN? Ask Admin to view or reset it in Staff Details.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 16.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "Selected Profile:",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = emp.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${emp.designation} | Bank Acc: ${emp.bankAccountNo.ifBlank { "N/A" }}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { submitEmployeeLogin() },
                                enabled = selectedEmployee != null && empLockoutRemainingSec == 0,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text(
                                    if (empLockoutRemainingSec > 0) "Locked (${empLockoutRemainingSec}s)" else "Continue as Employee",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = "App Version v$versionName (Build $versionCode)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                )
            }
        }
    }
}
