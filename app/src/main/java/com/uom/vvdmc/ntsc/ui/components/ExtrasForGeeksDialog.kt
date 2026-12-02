package com.uom.vvdmc.ntsc.ui.components

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtrasForGeeksDialog(
    db: StaffDatabase,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    var storageBreakdown by remember { mutableStateOf<FirebaseSyncManager.FirebaseStorageBreakdown?>(null) }
    var isCalculatingStorage by remember { mutableStateOf(true) }
    var showResetConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTrigger) {
        isCalculatingStorage = true
        FirebaseSyncManager.initQuotaTracker(context)
        FirebaseSyncManager.refreshHelpdeskDateIfNeeded()
        val computed = withContext(Dispatchers.IO) {
            FirebaseSyncManager.calculateEstimatedStorageBreakdown(context, db)
        }
        storageBreakdown = computed
        isCalculatingStorage = false
    }

    val versionLabel = remember {
        try {
            @Suppress("DEPRECATION")
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            "${pkgInfo.versionName ?: "1.3.2"} (build $code)"
        } catch (_: Exception) {
            "1.3.2"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Extras for Geeks",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = "Firebase Quota, Storage & Diagnostics",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            AppHaptics.performHaptic(context)
                            refreshTrigger++
                        }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Recalculate Storage & Quota"
                            )
                        }
                        IconButton(onClick = {
                            AppHaptics.performHaptic(context)
                            onDismiss()
                        }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Explanatory Note Banner
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Firebase does not expose account-wide billing quotas to mobile apps directly. Reads, Writes & Deletes below track server calls from THIS device (resetting at Midnight Pacific Time / ~12:30–1:30 PM IST). Storage estimates cover total project records synced to this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }

                // 1. Daily Spark Free Tier Quota (This Device)
                item {
                    GeeksSectionCard(
                        icon = Icons.Default.CloudQueue,
                        title = "Spark Free Tier — Daily Ops (This Device)",
                        subtitle = "PT Billing Day: ${FirebaseSyncManager.quotaPtDateKey}",
                        isDark = isDark
                    ) {
                        QuotaUsageBar(
                            label = "Document Reads",
                            used = FirebaseSyncManager.todayEstimatedReads,
                            limit = FirebaseSyncManager.SPARK_DAILY_READS_LIMIT,
                            numberFmt = numberFmt,
                            isDark = isDark
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        QuotaUsageBar(
                            label = "Document Writes",
                            used = FirebaseSyncManager.todayEstimatedWrites,
                            limit = FirebaseSyncManager.SPARK_DAILY_WRITES_LIMIT,
                            numberFmt = numberFmt,
                            isDark = isDark
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        QuotaUsageBar(
                            label = "Document Deletes",
                            used = FirebaseSyncManager.todayEstimatedDeletes,
                            limit = FirebaseSyncManager.SPARK_DAILY_DELETES_LIMIT,
                            numberFmt = numberFmt,
                            isDark = isDark
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                        val poolUsed = FirebaseSyncManager.getTotalUsedMessagesToday()
                        val poolLimit = FirebaseSyncManager.helpdeskDailyOrgPool.coerceAtLeast(1)
                        QuotaUsageBar(
                            label = "Org Helpdesk Chat Pool (IST ${FirebaseSyncManager.helpdeskTodayDateKey})",
                            used = poolUsed,
                            limit = poolLimit,
                            unitSuffix = "msgs",
                            numberFmt = numberFmt,
                            isDark = isDark
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    showResetConfirm = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reset Device Counter")
                            }
                        }
                    }
                }

                // 2. Estimated Cloud & Local Storage Breakdown
                item {
                    GeeksSectionCard(
                        icon = Icons.Default.Storage,
                        title = "Estimated Storage Footprint",
                        subtitle = "Compared against 1 GiB Spark Firestore limit",
                        isDark = isDark
                    ) {
                        val breakdown = storageBreakdown
                        if (isCalculatingStorage || breakdown == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Calculating database & payload footprint...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            val totalCloud = breakdown.totalEstimatedCloudBytes
                            val cloudPct = (totalCloud.toDouble() / FirebaseSyncManager.SPARK_STORAGE_LIMIT_BYTES.toDouble()) * 100.0
                            val cloudRatio = (totalCloud.toFloat() / FirebaseSyncManager.SPARK_STORAGE_LIMIT_BYTES.toFloat()).coerceIn(0f, 1f)
                            val storageColor = quotaProgressColor(cloudRatio, isDark)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Estimated Cloud Data",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = "${FirebaseSyncManager.formatByteSize(totalCloud)} / 1.00 GB (${String.format(Locale.US, "%.3f", cloudPct)}%)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = storageColor
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { cloudRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = storageColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            val textOnlyStaffBytes = (breakdown.employeesBytes - breakdown.photosBytes).coerceAtLeast(0L)
                            DiagnosticKeyValueRow(
                                label = "Staff Directory (${breakdown.employeeCount} staff, text)",
                                value = FirebaseSyncManager.formatByteSize(textOnlyStaffBytes)
                            )
                            DiagnosticKeyValueRow(
                                label = "Profile Photos (Base64 in Firestore)",
                                value = FirebaseSyncManager.formatByteSize(breakdown.photosBytes)
                            )
                            DiagnosticKeyValueRow(
                                label = "Sessions & Attendance (${breakdown.sessionCount} weeks)",
                                value = FirebaseSyncManager.formatByteSize(breakdown.sessionsBytes)
                            )
                            DiagnosticKeyValueRow(
                                label = "Audit Logs (${breakdown.auditLogCount} entries)",
                                value = FirebaseSyncManager.formatByteSize(breakdown.auditLogsBytes)
                            )
                            DiagnosticKeyValueRow(
                                label = "Helpdesk Thread Headers (${breakdown.helpdeskThreadCount})",
                                value = FirebaseSyncManager.formatByteSize(breakdown.helpdeskBytes)
                            )
                            DiagnosticKeyValueRow(
                                label = "Profile, Letterhead & Security Config",
                                value = FirebaseSyncManager.formatByteSize(breakdown.configBytes)
                            )

                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                            DiagnosticKeyValueRow(
                                label = "Local SQLite File (${StaffDatabase.DATABASE_NAME})",
                                value = FirebaseSyncManager.formatByteSize(breakdown.localSqliteBytes),
                                boldValue = true
                            )
                            Text(
                                text = "Note: Individual Helpdesk message subcollection bodies are fetched on demand and are not included in the thread header estimate.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // 3. Project & Runtime Diagnostics
                item {
                    GeeksSectionCard(
                        icon = Icons.Default.Memory,
                        title = "Project & Runtime Diagnostics",
                        subtitle = "Live sync health and build info",
                        isDark = isDark
                    ) {
                        DiagnosticKeyValueRow(
                            label = "Firebase Project ID",
                            value = FirebaseSyncManager.FIREBASE_PROJECT_ID,
                            monospace = true
                        )
                        DiagnosticKeyValueRow(
                            label = "Cloud Sync Status",
                            value = FirebaseSyncManager.syncStatus.label,
                            valueColor = when (FirebaseSyncManager.syncStatus) {
                                SyncStatus.SYNCED -> if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
                                SyncStatus.SYNCING -> MaterialTheme.colorScheme.primary
                                SyncStatus.OFFLINE -> if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                                SyncStatus.ERROR -> MaterialTheme.colorScheme.error
                            },
                            boldValue = true
                        )
                        DiagnosticKeyValueRow(
                            label = "Last Sync Event",
                            value = FirebaseSyncManager.lastSyncText
                        )
                        DiagnosticKeyValueRow(
                            label = "App Package",
                            value = context.packageName,
                            monospace = true
                        )
                        DiagnosticKeyValueRow(
                            label = "App Version",
                            value = versionLabel
                        )
                        DiagnosticKeyValueRow(
                            label = "Android OS",
                            value = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                        )
                    }
                }

                // 4. Official Firebase Console Button
                item {
                    Button(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            val url = "https://console.firebase.google.com/project/${FirebaseSyncManager.FIREBASE_PROJECT_ID}/firestore/usage"
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, url.toUri())
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "No web browser found to open Firebase Console.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Official Firebase Usage Console",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Local Quota Counter?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This clears today's Read, Write, and Delete counters tracked on this device. It does not affect your actual Firebase server billing quota.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        FirebaseSyncManager.resetLocalQuotaCounters(context)
                        showResetConfirm = false
                        Toast.makeText(context, "Local device counters reset", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun GeeksSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDark: Boolean,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun QuotaUsageBar(
    label: String,
    used: Int,
    limit: Int,
    unitSuffix: String = "",
    numberFmt: NumberFormat,
    isDark: Boolean
) {
    val safeLimit = limit.coerceAtLeast(1)
    val safeUsed = used.coerceAtLeast(0)
    val ratio = (safeUsed.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
    val remaining = (safeLimit - safeUsed).coerceAtLeast(0)
    val pct = (safeUsed.toDouble() / safeLimit.toDouble()) * 100.0
    val barColor = quotaProgressColor(ratio, isDark)
    val suffixPart = if (unitSuffix.isNotBlank()) " $unitSuffix" else ""

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${numberFmt.format(safeUsed)} / ${numberFmt.format(safeLimit)}$suffixPart",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${numberFmt.format(remaining)}$suffixPart remaining",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = String.format(Locale.US, "%.1f%% used", pct),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DiagnosticKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    boldValue: Boolean = false,
    monospace: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium
            ),
            color = valueColor
        )
    }
}

@Composable
private fun quotaProgressColor(ratio: Float, isDark: Boolean): Color {
    return when {
        ratio >= 0.90f -> MaterialTheme.colorScheme.error
        ratio >= 0.70f -> if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
        else -> if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
    }
}
