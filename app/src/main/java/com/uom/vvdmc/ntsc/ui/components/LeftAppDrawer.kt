package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.R
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.AppUpdateManager
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.UserRoleType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeftAppDrawer(
    drawerState: DrawerState,
    userRole: UserRoleType,
    currentEmployee: Employee?,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenSessionSettings: () -> Unit,
    onOpenCollegeProfile: () -> Unit,
    onPrintAndShare: () -> Unit,
    onExportAttendanceCsv: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onRestoreFromBackupFile: (File) -> Unit = {},
    onOpenLockMechanism: () -> Unit,
    onOpenHapticSettings: () -> Unit,
    onManualCloudSync: () -> Unit,
    onOpenColleagueDirectory: () -> Unit = {},
    onOpenProfileAndSettings: () -> Unit = {},
    onOpenAppealsCenter: () -> Unit = {},
    pendingAppealsCount: Int = 0,
    onOpenHelpdesk: () -> Unit = {},
    unreadHelpdeskCount: Int = 0,
    onOpenMonthlySummary: () -> Unit = {},
    onOpenLogs: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenPushAppUpdate: () -> Unit = {},
    onOpenExtrasForGeeks: () -> Unit = {},
    onLogout: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val drawerVerName = remember { AppUpdateManager.getCurrentVersionName(context) }
    val drawerVerCode = remember { AppUpdateManager.getCurrentVersionCode(context) }
    var showBackupRestoreOptions by remember { mutableStateOf(false) }
    var showLocalBackupPicker by remember { mutableStateOf(false) }
    var localBackupFiles by remember { mutableStateOf<List<CsvAndBackupHelper.BackupFileInfo>>(emptyList()) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    var adminToolsExpanded by remember { mutableStateOf(true) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var appSettingsExpanded by remember { mutableStateOf(true) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier
                    .width(320.dp)
                    .fillMaxHeight(),
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp)
                ) {
                    // Drawer Header
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Image(
                                            painter = painterResource(R.drawable.non_teaching_staff_logo),
                                            contentDescription = "App Logo",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "NTSC",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Attendance & Payment Portal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Profile & Settings Header Card (Clickable)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppHaptics.performHaptic(context)
                                        onOpenProfileAndSettings()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (userRole == UserRoleType.ADMIN) Icons.Default.AdminPanelSettings else Icons.Default.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = if (userRole == UserRoleType.ADMIN) "Admin Account" else (currentEmployee?.name ?: "Employee"),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (userRole == UserRoleType.ADMIN) "Profile & Settings" else (currentEmployee?.designation ?: "Staff Member"),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            onOpenProfileAndSettings()
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = "Profile & Settings",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (userRole == UserRoleType.ADMIN) {
                        val adminAttentionCount = pendingAppealsCount + unreadHelpdeskCount
                        DrawerDropdownCategory(
                            title = "ADMINISTRATIVE TOOLS",
                            expanded = adminToolsExpanded,
                            onToggle = { adminToolsExpanded = !adminToolsExpanded }
                        ) {
                            DrawerActionItem(
                                icon = Icons.Default.Share,
                                label = "Print & Export All Docs (PDF)",
                                onClick = onPrintAndShare
                            )
                            DrawerActionItem(
                                icon = Icons.Default.Payments,
                                label = "Monthly Consolidated Report",
                                onClick = onOpenMonthlySummary
                            )
                            DrawerActionItem(
                                icon = Icons.Default.TableChart,
                                label = "Export Attendance CSV",
                                onClick = onExportAttendanceCsv
                            )
                            DrawerActionItem(
                                icon = Icons.Default.DateRange,
                                label = "Session & Duty Calendar",
                                onClick = onOpenSessionSettings
                            )
                            DrawerActionItem(
                                icon = Icons.Default.AccountBalance,
                                label = "Institution Profile",
                                onClick = onOpenCollegeProfile
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp, horizontal = 16.dp))

                        DrawerDropdownCategory(
                            title = "ADVANCED ACTIONS/TOOLS",
                            badgeText = if (!advancedExpanded && adminAttentionCount > 0) adminAttentionCount.toString() else null,
                            expanded = advancedExpanded,
                            onToggle = { advancedExpanded = !advancedExpanded }
                        ) {
                            DrawerActionItem(
                                icon = Icons.Default.ReportProblem,
                                label = if (pendingAppealsCount > 0) "Payment Appeals ($pendingAppealsCount)" else "Payment Appeals",
                                onClick = onOpenAppealsCenter,
                                tint = if (pendingAppealsCount > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurface
                            )
                            DrawerActionItem(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                label = if (unreadHelpdeskCount > 0) "Staff Helpdesk ($unreadHelpdeskCount unread)" else "Staff Helpdesk",
                                onClick = onOpenHelpdesk,
                                tint = if (unreadHelpdeskCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            DrawerActionItem(
                                icon = Icons.Default.Lock,
                                label = "Security PIN & App Lock",
                                onClick = onOpenLockMechanism
                            )
                            DrawerActionItem(
                                icon = Icons.Default.Backup,
                                label = "Backup & Restore",
                                onClick = { showBackupRestoreOptions = true }
                            )
                            DrawerActionItem(
                                icon = Icons.Default.History,
                                label = "Logs",
                                onClick = onOpenLogs
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp, horizontal = 16.dp))
                    }

                    DrawerDropdownCategory(
                        title = "APP SETTINGS & ACTIONS",
                        expanded = appSettingsExpanded,
                        onToggle = { appSettingsExpanded = !appSettingsExpanded }
                    ) {
                        if (userRole == UserRoleType.EMPLOYEE) {
                            DrawerActionItem(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                label = if (unreadHelpdeskCount > 0) "Helpdesk Chat ($unreadHelpdeskCount new)" else "Helpdesk Chat (Admin)",
                                onClick = onOpenHelpdesk,
                                tint = if (unreadHelpdeskCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        DrawerActionItem(
                            icon = Icons.Default.CloudSync,
                            label = "Sync with Cloud (${FirebaseSyncManager.syncStatus.label})",
                            onClick = onManualCloudSync
                        )

                        if (userRole == UserRoleType.EMPLOYEE) {
                            DrawerActionItem(
                                icon = Icons.Default.People,
                                label = "Colleagues Directory",
                                onClick = onOpenColleagueDirectory
                            )
                        }

                        DrawerActionItem(
                            icon = Icons.Default.Vibration,
                            label = "Haptic Feedback",
                            onClick = onOpenHapticSettings
                        )

                        DrawerActionItem(
                            icon = Icons.Default.CleaningServices,
                            label = "Cache Cleaner",
                            onClick = onClearCache
                        )

                        if (userRole == UserRoleType.EMPLOYEE) {
                            val pendingUpdate = FirebaseSyncManager.latestAppUpdate
                                ?.takeIf { it.isNewerThan(drawerVerCode) }
                            DrawerActionItem(
                                icon = Icons.Default.SystemUpdate,
                                label = if (pendingUpdate != null) {
                                    val verTag = pendingUpdate.versionName.ifBlank { pendingUpdate.versionCode.toString() }
                                    "Check for Updates (v$verTag ready)"
                                } else {
                                    "Check for Updates"
                                },
                                onClick = onCheckForUpdates,
                                tint = if (pendingUpdate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (userRole == UserRoleType.ADMIN) {
                            DrawerActionItem(
                                icon = Icons.Default.SystemUpdate,
                                label = "Push App Update",
                                onClick = onOpenPushAppUpdate
                            )
                            DrawerActionItem(
                                icon = Icons.Default.Terminal,
                                label = "Extras for Geeks",
                                onClick = onOpenExtrasForGeeks
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp, horizontal = 16.dp))

                    DrawerActionItem(
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        label = "Sign Out / Switch Account",
                        onClick = { showLogoutConfirm = true },
                        tint = MaterialTheme.colorScheme.error
                    )

                    Text(
                        text = "App Version v$drawerVerName (Build $drawerVerCode)",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 14.dp, bottom = 4.dp)
                    )
                }
            }
        },
        content = content
    )

    if (showBackupRestoreOptions) {
        AlertDialog(
            onDismissRequest = { showBackupRestoreOptions = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Backup & Restore", fontWeight = FontWeight.Bold)
                    Text(
                        "Choose an action for your staff records",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BackupRestoreActionCard(
                        icon = Icons.Default.Backup,
                        title = "Create database backup",
                        description = "Save staff, sessions, and attendance to a file",
                        onClick = {
                            showBackupRestoreOptions = false
                            onExportBackup()
                        }
                    )
                    BackupRestoreActionCard(
                        icon = Icons.Default.Restore,
                        title = "Restore from backup",
                        description = "Pick a local auto-backup or browse another JSON file",
                        onClick = {
                            showBackupRestoreOptions = false
                            localBackupFiles = CsvAndBackupHelper.listLocalBackups(context)
                            if (localBackupFiles.isNotEmpty()) {
                                showLocalBackupPicker = true
                            } else {
                                onRestoreBackup()
                            }
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBackupRestoreOptions = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showLocalBackupPicker) {
        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
        AlertDialog(
            onDismissRequest = { showLocalBackupPicker = false },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Select Backup to Restore", fontWeight = FontWeight.Bold)
                    Text(
                        "Recent backups in Backup/VVDC NTSC (${localBackupFiles.size})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    localBackupFiles.take(8).forEach { info ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    AppHaptics.performHaptic(context)
                                    showLocalBackupPicker = false
                                    onRestoreFromBackupFile(info.file)
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = info.fileName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${dateFmt.format(Date(info.lastModified))} • ${FirebaseSyncManager.formatByteSize(info.sizeBytes)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showLocalBackupPicker = false
                        onRestoreBackup()
                    }
                ) {
                    Text("Browse Other File…")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocalBackupPicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Do you want to sign out and return to the login screen?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showLogoutConfirm = false
                        onLogout()
                    }
                ) {
                    Text("Sign Out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DrawerDropdownCategory(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    badgeText: String? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "drawer_category_arrow"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    AppHaptics.performHaptic(context)
                    onToggle()
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.error
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(arrowRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun BackupRestoreActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                AppHaptics.performHaptic(context)
                onClick()
            },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.18f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(description, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
            }
        }
    }
}

@Composable
fun DrawerActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                AppHaptics.performHaptic(context)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = tint)
    }
}
