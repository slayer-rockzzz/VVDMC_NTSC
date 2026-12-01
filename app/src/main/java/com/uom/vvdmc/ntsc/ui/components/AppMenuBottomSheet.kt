package com.uom.vvdmc.ntsc.ui.components

import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.SyncStatus
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppMenuBottomSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onOpenSessionSettings: () -> Unit,
    onOpenCollegeProfile: () -> Unit,
    onPrintAndShare: () -> Unit,
    onDataFetch: () -> Unit,
    onExportAttendanceCsv: () -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenLockMechanism: () -> Unit,
    onOpenHapticSettings: () -> Unit,
    onManualCloudSync: () -> Unit = {}
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Application Menu",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Session Configuration
            MenuItemCard(
                icon = Icons.Default.DateRange,
                title = "Session & Calendar Configuration",
                subtitle = "Configure month, year, dates and duty schedule",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onOpenSessionSettings()
                }
            )

            // College / Institute Profile
            MenuItemCard(
                icon = Icons.Default.AccountBalance,
                title = "Institution Profile",
                subtitle = "College name, code, department and authorized signatories",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onOpenCollegeProfile()
                }
            )

            // Print and Export Documents
            MenuItemCard(
                icon = Icons.Default.Share,
                title = "Print & Export Documents",
                subtitle = "Generate, share or print official Landscape PDF records",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onPrintAndShare()
                }
            )

            // Export Attendance CSV
            MenuItemCard(
                icon = Icons.Default.TableChart,
                title = "Export Attendance Sheet (CSV)",
                subtitle = "Export current attendance records to spreadsheet format",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onExportAttendanceCsv()
                }
            )

            // Full Database Backup
            MenuItemCard(
                icon = Icons.Default.Backup,
                title = "Database Backup",
                subtitle = "Export entire staff list, all sessions and attendance records",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onExportBackup()
                }
            )

            // Restore Database
            MenuItemCard(
                icon = Icons.Default.Restore,
                title = "Database Restore",
                subtitle = "Restore staff and session records from a backup file",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onRestoreBackup()
                }
            )

            // Synchronize System Records
            MenuItemCard(
                icon = Icons.Default.Sync,
                title = "Synchronize System Records",
                subtitle = "Auto-sync with current calendar dates and refresh records",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onDataFetch()
                }
            )

            // Firebase Cloud Synchronization
            val syncStatus = FirebaseSyncManager.syncStatus
            val syncColor = when (syncStatus) {
                SyncStatus.SYNCED -> Color(0xFF2E7D32)
                SyncStatus.SYNCING -> Color(0xFF1565C0)
                SyncStatus.OFFLINE -> Color(0xFFEF6C00)
                SyncStatus.ERROR -> MaterialTheme.colorScheme.error
            }
            MenuItemCard(
                icon = Icons.Default.CloudSync,
                title = "Firebase Cloud Sync (${syncStatus.label})",
                subtitle = "${FirebaseSyncManager.lastSyncText} • Tap to push/pull latest updates across phones",
                tint = syncColor,
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onManualCloudSync()
                }
            )

            // Security Lock
            MenuItemCard(
                icon = Icons.Default.Lock,
                title = "Security & App Lock",
                subtitle = "Biometric and PIN security protection",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onOpenLockMechanism()
                }
            )

            // Haptic Feedback & Vibrations
            val currentHaptic = AppHaptics.getIntensity(context)
            MenuItemCard(
                icon = Icons.Default.Vibration,
                title = "Haptics & Vibration Feedback",
                subtitle = "Current: ${currentHaptic.label} (Tap to configure vibration)",
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                    onOpenHapticSettings()
                }
            )

            // Cache Cleaner
            MenuItemCard(
                icon = Icons.Default.CleaningServices,
                title = "Clear Application Cache",
                subtitle = "Purge generated temporary PDF files and optimize storage",
                onClick = {
                    AppHaptics.performHaptic(context)
                    val freed = clearPdfCache(context)
                    Toast.makeText(context, "Cache Cleared! $freed freed.", Toast.LENGTH_SHORT).show()
                }
            )

            // Exit
            MenuItemCard(
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                title = "Exit Application",
                subtitle = "Safely close and exit application",
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    AppHaptics.performHaptic(context)
                    (context as? Activity)?.finishAffinity()
                }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuItemCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = tint.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun clearPdfCache(context: Context): String {
    val dir = File(context.cacheDir, "generated_pdfs")
    var totalBytes = 0L
    if (dir.exists()) {
        dir.listFiles()?.forEach { file ->
            totalBytes += file.length()
            file.delete()
        }
    }
    return if (totalBytes > 1024 * 1024) {
        String.format(java.util.Locale.US, "%.1f MB", totalBytes / (1024f * 1024f))
    } else {
        "${totalBytes / 1024} KB"
    }
}
