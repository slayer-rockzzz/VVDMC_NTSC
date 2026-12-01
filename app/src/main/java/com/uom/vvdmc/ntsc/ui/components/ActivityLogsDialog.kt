package com.uom.vvdmc.ntsc.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.data.model.ActivityLog
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LogScopeTab(val label: String) {
    ALL("All"),
    ADMIN("Admin"),
    EMPLOYEES("Staff"),
    SYSTEM("System")
}

private enum class EmployeeLogDirection(val label: String) {
    ALL_RELATED("All Related"),
    BY_EMPLOYEE("By Staff"),
    BY_ADMIN_ON_EMP("By Admin on Staff")
}

private enum class LogTimeRange(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityLogsDialog(
    db: StaffDatabase,
    employees: List<Employee>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    val revision = ActivityLogger.logsRevision

    var allLogs by remember { mutableStateOf<List<ActivityLog>>(emptyList()) }
    var totalLogsCount by remember { mutableIntStateOf(0) }
    var displayLimit by remember { mutableIntStateOf(1000) }
    var selectedScope by remember { mutableStateOf(LogScopeTab.ALL) }
    var selectedTimeRange by remember { mutableStateOf(LogTimeRange.ALL) }
    var selectedCategory by remember { mutableStateOf<LogCategory?>(null) }
    var selectedEmployeeId by remember { mutableStateOf<Long?>(null) }
    var employeeDirection by remember { mutableStateOf(EmployeeLogDirection.ALL_RELATED) }
    var searchQuery by remember { mutableStateOf("") }
    var showExportMenu by remember { mutableStateOf(false) }
    var showCloudPruneDialog by remember { mutableStateOf(false) }
    var isPruningCloud by remember { mutableStateOf(false) }
    var expandedLogUid by remember { mutableStateOf<String?>(null) }
    var localRefreshCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(revision, localRefreshCount, displayLimit) {
        val (loaded, count) = withContext(Dispatchers.IO) {
            db.getAllLogs(limit = displayLimit) to db.getLogsCount()
        }
        allLogs = loaded
        totalLogsCount = count
    }

    val todayIstDate = remember(revision) {
        ActivityLogger.formatIstDateOnly(System.currentTimeMillis())
    }
    val todayCount = remember(allLogs, todayIstDate) {
        allLogs.count { ActivityLogger.formatIstDateOnly(it.timestamp) == todayIstDate }
    }

    val filteredLogs = remember(
        allLogs,
        selectedScope,
        selectedTimeRange,
        selectedCategory,
        selectedEmployeeId,
        employeeDirection,
        searchQuery,
        todayIstDate
    ) {
        val nowMs = System.currentTimeMillis()
        allLogs.filter { log ->
            val matchesScope = when (selectedScope) {
                LogScopeTab.ALL -> true
                LogScopeTab.ADMIN -> log.actorRole == LogActorRole.ADMIN
                LogScopeTab.EMPLOYEES -> {
                    val empId = selectedEmployeeId
                    if (empId == null) {
                        log.actorRole == LogActorRole.EMPLOYEE || (log.targetEmployeeId != null && log.targetEmployeeId > 0L)
                    } else {
                        when (employeeDirection) {
                            EmployeeLogDirection.ALL_RELATED -> log.relatesToEmployee(empId)
                            EmployeeLogDirection.BY_EMPLOYEE -> log.actorId == empId
                            EmployeeLogDirection.BY_ADMIN_ON_EMP ->
                                log.actorRole == LogActorRole.ADMIN && log.targetEmployeeId == empId
                        }
                    }
                }
                LogScopeTab.SYSTEM -> log.actorRole == LogActorRole.SYSTEM
            }

            val matchesTime = when (selectedTimeRange) {
                LogTimeRange.ALL -> true
                LogTimeRange.TODAY -> ActivityLogger.formatIstDateOnly(log.timestamp) == todayIstDate
                LogTimeRange.LAST_7_DAYS -> log.timestamp >= nowMs - (7L * 24L * 60L * 60L * 1000L)
                LogTimeRange.LAST_30_DAYS -> log.timestamp >= nowMs - (30L * 24L * 60L * 60L * 1000L)
            }

            val matchesCategory = selectedCategory == null || log.category == selectedCategory

            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                log.action.contains(q, ignoreCase = true) ||
                log.details.contains(q, ignoreCase = true) ||
                log.actorName.contains(q, ignoreCase = true) ||
                log.targetEmployeeName.contains(q, ignoreCase = true) ||
                log.sessionLabel.contains(q, ignoreCase = true) ||
                log.category.label.contains(q, ignoreCase = true) ||
                ActivityLogger.formatIstTimestamp(log.timestamp).contains(q, ignoreCase = true)

            matchesScope && matchesTime && matchesCategory && matchesQuery
        }
    }

    val filterSummaryLabel = remember(selectedScope, selectedTimeRange, selectedCategory, selectedEmployeeId, employees) {
        buildString {
            append(selectedScope.label)
            if (selectedTimeRange != LogTimeRange.ALL) {
                append("_${selectedTimeRange.label}")
            }
            if (selectedScope == LogScopeTab.EMPLOYEES && selectedEmployeeId != null) {
                val empName = employees.firstOrNull { it.id == selectedEmployeeId }?.name ?: "Staff_$selectedEmployeeId"
                append("_$empName")
            }
            if (selectedCategory != null) {
                append("_${selectedCategory!!.label}")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    onDismiss()
                                }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Logs")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = "Activity Logs & Audit",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.5.sp
                                )
                                Text(
                                    text = "${filteredLogs.size} of $totalLogsCount events • Today: $todayCount",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    ActivityLogger.syncAllLocalLogsToBackupFiles(context, db)
                                    localRefreshCount++
                                    Toast.makeText(
                                        context,
                                        "Separated log backups saved to Backup/VVDC NTSC/Logs/",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = "Sync Local Log Backup")
                            }

                            Box {
                                IconButton(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        showExportMenu = true
                                    }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Export & Manage Logs")
                                }
                                DropdownMenu(
                                    expanded = showExportMenu,
                                    onDismissRequest = { showExportMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Export Filtered as CSV") },
                                        onClick = {
                                            showExportMenu = false
                                            if (filteredLogs.isEmpty()) {
                                                Toast.makeText(context, "No logs to export", Toast.LENGTH_SHORT).show()
                                            } else {
                                                coroutineScope.launch {
                                                    val file = withContext(Dispatchers.IO) {
                                                        CsvAndBackupHelper.exportLogsToCsv(context, filteredLogs, filterSummaryLabel)
                                                    }
                                                    PdfGenerator.sharePdf(context, file)
                                                }
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export Filtered as JSON") },
                                        onClick = {
                                            showExportMenu = false
                                            if (filteredLogs.isEmpty()) {
                                                Toast.makeText(context, "No logs to export", Toast.LENGTH_SHORT).show()
                                            } else {
                                                coroutineScope.launch {
                                                    val file = withContext(Dispatchers.IO) {
                                                        CsvAndBackupHelper.exportLogsToJsonBackup(context, filteredLogs, filterSummaryLabel)
                                                    }
                                                    PdfGenerator.sharePdf(context, file)
                                                }
                                            }
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Prune Cloud Logs (>60 Days)") },
                                        onClick = {
                                            showExportMenu = false
                                            showCloudPruneDialog = true
                                        }
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    // Scope Tabs: All / Admin / Staff / System
                    PrimaryTabRow(
                        selectedTabIndex = selectedScope.ordinal,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        LogScopeTab.entries.forEach { tab ->
                            Tab(
                                selected = selectedScope == tab,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedScope = tab
                                },
                                text = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selectedScope == tab) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }

                    // Individual Employee Selector when Staff tab is active
                    if (selectedScope == LogScopeTab.EMPLOYEES) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedEmployeeId == null,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedEmployeeId = null
                                },
                                label = { Text("All Staff", fontSize = 11.5.sp) }
                            )
                            employees.forEach { emp ->
                                FilterChip(
                                    selected = selectedEmployeeId == emp.id,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedEmployeeId = emp.id
                                    },
                                    label = {
                                        Text(
                                            text = emp.cleanName.split(" ").firstOrNull() ?: emp.name,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                )
                            }
                        }

                        if (selectedEmployeeId != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp)
                                    .padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EmployeeLogDirection.entries.forEach { dir ->
                                    FilterChip(
                                        selected = employeeDirection == dir,
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            employeeDirection = dir
                                        },
                                        label = { Text(dir.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0xFF1E293B) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .height(38.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        "Search staff, action, date, week, or details...",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.5.sp
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Clear,
                                        contentDescription = "Clear search",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Time Range Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LogTimeRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedTimeRange == range,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedTimeRange = range
                                },
                                label = { Text(range.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    // Category Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedCategory = null
                            },
                            label = { Text("All Categories", fontSize = 11.5.sp) }
                        )
                        LogCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedCategory = if (selectedCategory == cat) null else cat
                                },
                                label = { Text(cat.label, fontSize = 11.5.sp) }
                            )
                        }
                    }

                    // Local Backup Status Banner
                    Surface(
                        color = if (isDark) Color(0xFF143320) else Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Backup,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Auto-saved locally & separated in Backup/VVDC NTSC/Logs/",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (filteredLogs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No matching logs found",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Actions across attendance, staff, sessions, security, and exports appear here automatically.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = filteredLogs,
                                key = { it.uid }
                            ) { log ->
                                ActivityLogCard(
                                    log = log,
                                    isDark = isDark,
                                    isExpanded = expandedLogUid == log.uid,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        expandedLogUid = if (expandedLogUid == log.uid) null else log.uid
                                    }
                                )
                            }
                            if (allLogs.size < totalLogsCount) {
                                item(key = "load_older_logs") {
                                    OutlinedButton(
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            displayLimit = if (displayLimit + 2000 >= totalLogsCount) 0 else displayLimit + 2000
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "Load Older Logs (Showing ${allLogs.size} of $totalLogsCount)",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCloudPruneDialog) {
        AlertDialog(
            onDismissRequest = { if (!isPruningCloud) showCloudPruneDialog = false },
            title = {
                Text("Prune Old Cloud Logs?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Deletes cloud audit logs older than 60 days from Firebase Firestore to save cloud storage & reads. Your local database and Backup/VVDC NTSC/Logs/ files remain untouched."
                )
            },
            confirmButton = {
                Button(
                    enabled = !isPruningCloud,
                    onClick = {
                        AppHaptics.performHaptic(context)
                        isPruningCloud = true
                        FirebaseSyncManager.pruneOldCloudAuditLogs(daysToKeep = 60) { deleted, success ->
                            isPruningCloud = false
                            showCloudPruneDialog = false
                            if (success) {
                                ActivityLogger.log(
                                    context = context,
                                    category = LogCategory.SETTINGS_EXPORT,
                                    action = "Cloud Audit Logs Pruned",
                                    details = "Removed $deleted cloud log(s) older than 60 days; local backups preserved"
                                )
                                Toast.makeText(
                                    context,
                                    if (deleted > 0) "Cleaned $deleted old cloud log(s)" else "No cloud logs older than 60 days",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(context, "Cloud cleanup failed (check connection)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text(if (isPruningCloud) "Cleaning..." else "Prune Cloud (>60d)")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isPruningCloud,
                    onClick = { showCloudPruneDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ActivityLogCard(
    log: ActivityLog,
    isDark: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    val (catBg, catFg) = when (log.category) {
        LogCategory.ATTENDANCE -> if (isDark) Color(0xFF143320) to Color(0xFF81C784) else Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        LogCategory.STAFF -> if (isDark) Color(0xFF172554) to Color(0xFF93C5FD) else Color(0xFFEFF6FF) to Color(0xFF1D4ED8)
        LogCategory.SESSION -> if (isDark) Color(0xFF311B92).copy(alpha = 0.4f) to Color(0xFFD1C4E9) else Color(0xFFF3E5F5) to Color(0xFF6A1B9A)
        LogCategory.APPEAL_HELPDESK -> if (isDark) Color(0xFF3E2723) to Color(0xFFFFB74D) else Color(0xFFFFF3E0) to Color(0xFFE65100)
        LogCategory.AUTH_SECURITY -> if (isDark) Color(0xFF3B181C) to Color(0xFFFCA5A5) else Color(0xFFFFEBEE) to Color(0xFFC62828)
        LogCategory.SETTINGS_EXPORT -> if (isDark) Color(0xFF1E293B) to Color(0xFFCBD5E1) else Color(0xFFF1F5F9) to Color(0xFF334155)
    }

    val actorIcon = when (log.actorRole) {
        LogActorRole.ADMIN -> Icons.Default.AdminPanelSettings
        LogActorRole.EMPLOYEE -> Icons.Default.Person
        else -> Icons.Default.Settings
    }

    val actorTint = when (log.actorRole) {
        LogActorRole.ADMIN -> MaterialTheme.colorScheme.primary
        LogActorRole.EMPLOYEE -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Category pill + IST Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = catBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = log.category.label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = catFg,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = actorIcon,
                                contentDescription = null,
                                tint = actorTint,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = log.actorRole,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = actorTint
                            )
                        }
                    }
                }

                Text(
                    text = ActivityLogger.formatIstTimestamp(log.timestamp),
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Action Title
            Text(
                text = log.action,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Actor & Target Staff metadata
            val actorLine = buildString {
                append("By: ${log.actorName.ifBlank { log.actorRole }}")
                if (log.targetEmployeeName.isNotBlank() && log.targetEmployeeName != log.actorName) {
                    append(" • Staff: ${log.targetEmployeeName}")
                }
            }
            Text(
                text = actorLine,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            if (log.details.isNotBlank()) {
                Text(
                    text = log.details,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }

            if (log.sessionLabel.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "Week: ${log.sessionLabel}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            if (isExpanded && log.deviceInfo.isNotBlank()) {
                Text(
                    text = "Device: ${log.deviceInfo} • ID: ${log.uid.take(8)}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
    }
}
