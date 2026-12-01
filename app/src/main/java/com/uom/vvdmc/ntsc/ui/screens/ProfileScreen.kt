package com.uom.vvdmc.ntsc.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.uom.vvdmc.ntsc.util.PinSecurityHelper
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.AppSettingsManager
import com.uom.vvdmc.ntsc.util.AppThemeMode
import com.uom.vvdmc.ntsc.util.UserRoleType
import java.util.Locale

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.filled.CameraAlt
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.ImageCompressor
import androidx.compose.foundation.BorderStroke

import com.uom.vvdmc.ntsc.ui.components.EmployeeAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userRole: UserRoleType,
    employee: Employee?,
    onOpenMenu: () -> Unit,
    onOpenHapticSettings: () -> Unit,
    onOpenLockSettings: () -> Unit,
    onUpdateEmployeePassword: ((String) -> Unit)? = null,
    onLogoutAllDevices: (() -> Unit)? = null,
    onUpdateEmployee: ((Employee) -> Unit)? = null,
    onLaunchPhotoPicker: (((android.net.Uri) -> Unit) -> Unit)? = null,
    onLaunchCamera: (((android.graphics.Bitmap) -> Unit) -> Unit)? = null,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    showCloseButton: Boolean = false
) {
    val context = LocalContext.current
    val isDarkMode = LocalIsDarkTheme.current
    var reminderEnabled by remember { mutableStateOf(AppSettingsManager.isReminderEnabled) }
    var reminderHour by remember { mutableStateOf(AppSettingsManager.reminderHour) }
    var reminderMin by remember { mutableStateOf(AppSettingsManager.reminderMinute) }

    var showPasswordDialog by remember { mutableStateOf(false) }
    var showPhotoOptionsDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var newPasswordInput by remember { mutableStateOf("") }

    fun openTimePicker() {
        val timePicker = TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                reminderHour = hourOfDay
                reminderMin = minute
                reminderEnabled = true
                AppSettingsManager.setReminderSettings(context, true, hourOfDay, minute)
                Toast.makeText(
                    context,
                    String.format(Locale.ENGLISH, "Attendance reminder set for %02d:%02d", hourOfDay, minute),
                    Toast.LENGTH_SHORT
                ).show()
            },
            reminderHour,
            reminderMin,
            false
        )
        timePicker.show()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            openTimePicker()
        } else {
            reminderEnabled = false
            Toast.makeText(
                context,
                "Notification permission is required for daily reminders. Please allow notifications in App Settings.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun requestReminderWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openTimePicker()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            onOpenMenu()
                        }
                    ) {
                        Icon(
                            imageVector = if (showCloseButton) Icons.Default.Close else Icons.Default.Menu,
                            contentDescription = if (showCloseButton) "Close profile and settings" else "Open Drawer"
                        )
                    }
                },
                title = {
                    Text(
                        text = "User Profile & Preferences",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Logged-in User Profile Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        if (employee != null) {
                            EmployeeAvatar(
                                employee = employee,
                                size = 72.dp,
                                modifier = Modifier.clickable {
                                    if (userRole == UserRoleType.EMPLOYEE) {
                                        AppHaptics.performHaptic(context)
                                        showPhotoOptionsDialog = true
                                    }
                                }
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }

                        if (userRole == UserRoleType.EMPLOYEE) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable {
                                        AppHaptics.performHaptic(context)
                                        showPhotoOptionsDialog = true
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Change Photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (userRole == UserRoleType.ADMIN) "System Administrator" else (employee?.name ?: "Employee"),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = if (userRole == UserRoleType.ADMIN) "Full Administrative Access" else (employee?.designation ?: "Staff Member"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (userRole == UserRoleType.EMPLOYEE && employee != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Bank: ${employee.bankAccountNo.ifBlank { "N/A" }} • IFSC: ${employee.ifscCode.ifBlank { "N/A" }}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Per Day Duty Rate: ₹${employee.perDayRate.toInt()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // APP SETTINGS SECTION
            Text(
                text = "Application Preferences & Settings",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Dark Mode Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Dark Mode Theme", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Toggle between light and dark UI themes", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = { checked ->
                                AppHaptics.performHaptic(context)
                                AppSettingsManager.setThemeMode(
                                    context,
                                    if (checked) AppThemeMode.DARK else AppThemeMode.LIGHT
                                )
                            }
                        )
                    }

                    // Attendance Reminder Time Setting
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                AppHaptics.performHaptic(context)
                                requestReminderWithPermission()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Daily Attendance Alert", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = if (reminderEnabled)
                                        String.format(Locale.ENGLISH, "Reminder active daily at %02d:%02d", reminderHour, reminderMin)
                                    else "Set daily alert time to mark duty",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { checked ->
                                AppHaptics.performHaptic(context)
                                if (checked) {
                                    requestReminderWithPermission()
                                } else {
                                    reminderEnabled = false
                                    AppSettingsManager.setReminderSettings(context, false, reminderHour, reminderMin)
                                    Toast.makeText(context, "Attendance alert disabled", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    // Haptic Feedback Setting
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                AppHaptics.performHaptic(context)
                                onOpenHapticSettings()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Haptic Feedback Intensity", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Adjust vibration tactile response", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (userRole == UserRoleType.EMPLOYEE) {
                        val isDefaultPin = PinSecurityHelper.verifyPin("1234", employee?.password.orEmpty())
                        // Employee Change Password Option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AppHaptics.performHaptic(context)
                                    showPasswordDialog = true
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Manage Account PIN", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        text = if (isDefaultPin)
                                            "Default PIN (1234) active — tap to set a personal 4-digit PIN"
                                        else
                                            "Update your 4-digit login PIN",
                                        fontSize = 12.sp,
                                        color = if (isDefaultPin) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (userRole == UserRoleType.ADMIN) {
                        val adminUsingDefaultPin = com.uom.vvdmc.ntsc.ui.components.AppLockManager.isDefaultPin(context)
                        // Security & App Lock Setting
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AppHaptics.performHaptic(context)
                                    onOpenLockSettings()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Security PIN & App Lock", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text(
                                        text = if (adminUsingDefaultPin)
                                            "Default PIN (1234) active — tap to customize Admin PIN"
                                        else
                                            "Manage admin passcodes and biometric security",
                                        fontSize = 12.sp,
                                        color = if (adminUsingDefaultPin) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (onLogoutAllDevices != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AppHaptics.performHaptic(context)
                                    onLogoutAllDevices()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Log Out of All Devices",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = if (userRole == UserRoleType.ADMIN)
                                            "Sign out Admin account on all phones & tablets"
                                        else
                                            "Sign out your account on all phones & tablets",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // LOGOUT BUTTON
            Button(
                onClick = {
                    AppHaptics.performHaptic(context)
                    showLogoutConfirmDialog = true
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out / Switch Account", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }

    if (showLogoutConfirmDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold) },
            text = { Text("Do you want to sign out and return to the login screen?") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showLogoutConfirmDialog = false
                        AppSettingsManager.logout(context)
                        onLogout()
                    }
                ) {
                    Text("Sign Out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showLogoutConfirmDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPasswordDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = {
                Text("Update Employee Password", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter a new password for ${employee?.name ?: "your account"}:", fontSize = 13.sp)
                    androidx.compose.material3.OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = { input ->
                            newPasswordInput = input.filter { it.isDigit() }.take(4)
                        },
                        label = { Text("New 4-Digit PIN") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (onLogoutAllDevices != null) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                if (newPasswordInput.isNotEmpty() && newPasswordInput.length < 4) {
                                    Toast.makeText(context, "Please enter a 4-digit PIN or clear the field", Toast.LENGTH_SHORT).show()
                                    return@OutlinedButton
                                }
                                if (newPasswordInput.length == 4) {
                                    onUpdateEmployeePassword?.invoke(newPasswordInput)
                                }
                                showPasswordDialog = false
                                newPasswordInput = ""
                                onLogoutAllDevices()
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
                                text = if (newPasswordInput.length == 4)
                                    "Save PIN & Log Out of All Devices"
                                else
                                    "Log Out of All Devices",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(
                    onClick = {
                        if (newPasswordInput.length == 4) {
                            onUpdateEmployeePassword?.invoke(newPasswordInput)
                            Toast.makeText(context, "4-digit PIN updated successfully!", Toast.LENGTH_SHORT).show()
                            showPasswordDialog = false
                            newPasswordInput = ""
                        } else {
                            Toast.makeText(context, "Please enter a 4-digit PIN", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showPasswordDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPhotoOptionsDialog && employee != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showPhotoOptionsDialog = false },
            title = {
                Text("Profile Photo Options", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Option 1: Remove Profile Picture
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            showPhotoOptionsDialog = false
                            AppHaptics.performHaptic(context)
                            val updatedEmp = employee.copy(profilePhotoBase64 = "")
                            onUpdateEmployee?.invoke(updatedEmp)
                            Toast.makeText(context, "Profile picture removed", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Remove Profile Picture", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }

                    // Option 2: Camera Selfie
                    Button(
                        onClick = {
                            showPhotoOptionsDialog = false
                            AppHaptics.performHaptic(context)
                            onLaunchCamera?.invoke { bitmap ->
                                val compressedBase64 = ImageCompressor.compressBitmapToBase64(bitmap)
                                if (compressedBase64 != null) {
                                    val updatedEmp = employee.copy(profilePhotoBase64 = compressedBase64)
                                    onUpdateEmployee?.invoke(updatedEmp)
                                    Toast.makeText(context, "Profile photo updated from Camera!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Take Selfie / Camera", fontWeight = FontWeight.Bold)
                    }

                    // Option 3: Gallery Media Picker
                    Button(
                        onClick = {
                            showPhotoOptionsDialog = false
                            AppHaptics.performHaptic(context)
                            onLaunchPhotoPicker?.invoke { uri ->
                                val compressedBase64 = ImageCompressor.compressUriToBase64(context, uri)
                                if (compressedBase64 != null) {
                                    val updatedEmp = employee.copy(profilePhotoBase64 = compressedBase64)
                                    onUpdateEmployee?.invoke(updatedEmp)
                                    Toast.makeText(context, "Profile photo updated from Gallery!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose from Gallery", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showPhotoOptionsDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
