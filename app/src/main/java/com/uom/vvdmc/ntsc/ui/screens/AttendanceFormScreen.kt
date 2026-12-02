package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.components.AttendanceTableView
import com.uom.vvdmc.ntsc.ui.components.EmployeeAvatar
import com.uom.vvdmc.ntsc.ui.components.EmployeeDialog
import com.uom.vvdmc.ntsc.ui.components.SessionEditDialog
import com.uom.vvdmc.ntsc.ui.components.SessionManagerDialog
import com.uom.vvdmc.ntsc.ui.theme.LiquidGlassColors
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.ui.theme.NonTeachingStaffChangesTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AttendanceDisplayMode {
    CARD,
    TABLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceFormScreen(
    session: AttendanceSession,
    sessions: List<AttendanceSession> = emptyList(),
    entries: List<StaffAttendanceEntry>,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>> = emptyMap(),
    allEmployees: List<Employee> = emptyList(),
    onSelectSession: (AttendanceSession) -> Unit = {},
    onCreateNewSession: (AttendanceSession) -> Unit = {},
    onDeleteSession: (Long) -> Unit = {},
    onUpdateSession: (AttendanceSession) -> Unit,
    onUpdateSessionEmployees: (List<Employee>) -> Unit = {},
    onUpdateDays: (Int, Int) -> Unit,
    onUpdateDailyStatus: (staffIndex: Int, date: String, newStatus: String) -> Unit = { _, _, _ -> },
    onBatchUpdateEntries: (List<StaffAttendanceEntry>) -> Unit = {},
    onSaveEmployee: (Employee) -> Unit,
    onToggleSessionPaidStatus: ((Long, Boolean) -> Unit)? = null,
    pendingAppealsCount: Int = 0,
    onOpenAppealsCenter: () -> Unit = {},
    unreadHelpdeskCount: Int = 0,
    onOpenHelpdesk: () -> Unit = {},
    onOpenExtrasForGeeks: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showEditSessionDialog by remember { mutableStateOf(false) }
    var showSessionManagerDialog by remember { mutableStateOf(false) }
    var showWeekStaffDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var displayMode by remember { mutableStateOf(AttendanceDisplayMode.CARD) }
    var showLockedUnlockDialog by remember { mutableStateOf(false) }
    var showConfirmMarkUnpaidDialog by remember { mutableStateOf(false) }
    var showBatchMarkMenu by remember { mutableStateOf(false) }
    var showPendingTodayOnly by remember(session.id) { mutableStateOf(false) }
    var dismissQuotaWarning by remember { mutableStateOf(false) }

    var directEditIndex by remember { mutableStateOf<Int?>(null) }
    var directEditDays by remember { mutableStateOf("") }

    fun ensureEditable(action: () -> Unit) {
        if (session.isAttendanceLocked) {
            showLockedUnlockDialog = true
        } else {
            action()
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                CenterAlignedTopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                onOpenMenu()
                            }
                        ) {
                            BadgedBox(
                                badge = {
                                    if (pendingAppealsCount + unreadHelpdeskCount > 0) {
                                        Badge()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                            }
                        }
                    },
                    title = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                AppHaptics.performHaptic(context)
                                showSessionManagerDialog = true
                            }
                        ) {
                            Text(
                                text = "Daily Attendance Form",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "${IndianTimeHelper.formatSessionWeekRange(session)} ▾",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    },
                    actions = {},
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                val isDarkHeader = LocalIsDarkTheme.current
                val paidPillBg = when {
                    session.isPaid && isDarkHeader -> Color(0xFF143320)
                    session.isPaid -> Color(0xFFE8F5E9)
                    isDarkHeader -> Color(0xFF3E2723)
                    else -> Color(0xFFFFF3E0)
                }
                val paidPillFg = when {
                    session.isPaid && isDarkHeader -> Color(0xFF81C784)
                    session.isPaid -> Color(0xFF2E7D32)
                    isDarkHeader -> Color(0xFFFFB74D)
                    else -> Color(0xFFE65100)
                }
                val isAttendanceLocked = session.isAttendanceLocked
                val lockPillBg = when {
                    isAttendanceLocked && isDarkHeader -> Color(0xFF1E264D)
                    isAttendanceLocked -> Color(0xFFE8EAF6)
                    isDarkHeader -> Color(0xFF103532)
                    else -> Color(0xFFE0F2F1)
                }
                val lockPillFg = when {
                    isAttendanceLocked && isDarkHeader -> Color(0xFF9FA8DA)
                    isAttendanceLocked -> Color(0xFF283593)
                    isDarkHeader -> Color(0xFF80CBC4)
                    else -> Color(0xFF00695C)
                }
                val finalPillBg = if (isDarkHeader) Color(0xFF0D2B4E) else Color(0xFFE3F2FD)
                val finalPillFg = if (isDarkHeader) Color(0xFF64B5F6) else Color(0xFF1565C0)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = paidPillBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, paidPillFg.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    AppHaptics.performHaptic(context)
                                    if (session.isPaid) {
                                        showConfirmMarkUnpaidDialog = true
                                    } else {
                                        onToggleSessionPaidStatus?.invoke(session.id, true)
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (session.isPaid) Icons.Default.CheckCircle else Icons.Default.Pending,
                                        contentDescription = null,
                                        tint = paidPillFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (session.isPaid) "PAID WEEK" else "UNPAID WEEK",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = paidPillFg
                                    )
                                }
                            }

                            Surface(
                                color = lockPillBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, lockPillFg.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    AppHaptics.performHaptic(context)
                                    if (isAttendanceLocked) {
                                        if (session.isPaid) {
                                            showLockedUnlockDialog = true
                                        } else {
                                            onUpdateSession(session.copy(isLocked = false))
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.ATTENDANCE,
                                                action = "Attendance Unlocked",
                                                details = "Admin unlocked attendance edits for week",
                                                session = session
                                            )
                                            Toast.makeText(context, "Attendance unlocked", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        onUpdateSession(session.copy(isLocked = true))
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.ATTENDANCE,
                                            action = "Attendance Locked",
                                            details = "Admin locked attendance edits for week",
                                            session = session
                                        )
                                        Toast.makeText(context, "Attendance locked", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAttendanceLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = null,
                                        tint = lockPillFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isAttendanceLocked) "LOCKED" else "UNLOCKED",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = lockPillFg
                                    )
                                }
                            }

                            Surface(
                                color = finalPillBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, finalPillFg.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    AppHaptics.performHaptic(context)
                                    coroutineScope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            PdfGenerator.generateFinalizedBundlePdf(context, session, entries)
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SETTINGS_EXPORT,
                                            action = "Finalized Bundle PDF Generated",
                                            details = "Generated combined Cover Letter + Bill + Attendance PDF (${entries.size} staff)",
                                            session = session
                                        )
                                        PdfGenerator.openPdfInExternalViewer(context, file)
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Finalized",
                                        tint = finalPillFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "FINALIZED",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = finalPillFg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (pendingAppealsCount > 0) {
                val isDarkBanner = LocalIsDarkTheme.current
                val alertBg = if (isDarkBanner) Color(0xFFE65100).copy(alpha = 0.18f) else Color(0xFFFFF3E0)
                val alertTint = if (isDarkBanner) Color(0xFFFFB74D) else Color(0xFFE65100)
                Surface(
                    color = alertBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp)
                        .clickable {
                            AppHaptics.performHaptic(context)
                            onOpenAppealsCenter()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = alertTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$pendingAppealsCount Pending Payment Appeal${if (pendingAppealsCount == 1) "" else "s"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = alertTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Review ▸",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (unreadHelpdeskCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp)
                        .clickable {
                            AppHaptics.performHaptic(context)
                            onOpenHelpdesk()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$unreadHelpdeskCount Unread Helpdesk Message${if (unreadHelpdeskCount == 1) "" else "s"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Chat ▸",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            val quotaWarningMsg = FirebaseSyncManager.highQuotaWarningMessage
            if (quotaWarningMsg != null && !dismissQuotaWarning) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp)
                        .clickable {
                            AppHaptics.performHaptic(context)
                            onOpenExtrasForGeeks()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = quotaWarningMsg,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { dismissQuotaWarning = true },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Dismiss warning",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // View Mode Chips & Batch Attendance Actions Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = true,
                    onClick = {
                        AppHaptics.performHaptic(context)
                        displayMode = if (displayMode == AttendanceDisplayMode.CARD) {
                            AttendanceDisplayMode.TABLE
                        } else {
                            AttendanceDisplayMode.CARD
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (displayMode == AttendanceDisplayMode.CARD) {
                                Icons.Default.ViewAgenda
                            } else {
                                Icons.Default.TableChart
                            },
                            contentDescription = "Switch view mode",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (displayMode == AttendanceDisplayMode.CARD) "Card View ⇄" else "Table View ⇄",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                )

                Spacer(modifier = Modifier.width(2.dp))

                // Quick Batch Action: Mark Day All Present (with Undo)
                Box {
                    val todayDateNum = remember {
                        SimpleDateFormat("dd", Locale.ENGLISH).apply {
                            timeZone = IndianTimeHelper.IST
                        }.format(Date())
                    }
                    val markableDates = remember(session.dateColumns, session.dayNames, session.sundayDate, session.holidayDates) {
                        session.dateColumns.mapIndexedNotNull { idx, date ->
                            val dayName = session.dayNames.getOrElse(idx) { "" }
                            val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true)
                            val isHoliday = !isSunday && session.holidayDates.contains(date)
                            if (isSunday || isHoliday) null else Triple(date, dayName, date == todayDateNum)
                        }.sortedByDescending { it.third }
                    }
                    OutlinedButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            ensureEditable {
                                showBatchMarkMenu = true
                            }
                        },
                        enabled = markableDates.isNotEmpty() && entries.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mark All P", fontSize = 11.sp)
                    }
                    DropdownMenu(
                        expanded = showBatchMarkMenu,
                        onDismissRequest = { showBatchMarkMenu = false }
                    ) {
                        markableDates.forEach { (date, dayName, isToday) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isToday) "$date ($dayName) • Today" else "$date ($dayName)",
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    showBatchMarkMenu = false
                                    val updated = entries.map { entry ->
                                        val nextMap = entry.dailyStatus.toMutableMap()
                                        nextMap[date] = "P:F"
                                        val finalDays = StaffDatabase.calculateAttendedDays(
                                            dailyStatus = nextMap,
                                            dateColumns = session.dateColumns,
                                            holidayDates = session.holidayDates
                                        )
                                        entry.copy(daysAttended = finalDays, dailyStatus = nextMap)
                                    }
                                    onBatchUpdateEntries(updated)
                                }
                            )
                        }
                    }
                }

                // Week Staff Selector (add/remove active or former staff for this week)
                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        ensureEditable {
                            showWeekStaffDialog = true
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Staff (${entries.size})", fontSize = 11.sp)
                }

                // Preview Button (opens PDF directly in Drive / System PDF Viewer)
                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val pdf = withContext(Dispatchers.IO) {
                                PdfGenerator.generateAttendancePdf(context, session, entries)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Attendance PDF Previewed",
                                details = "Opened attendance sheet PDF (${entries.size} staff)",
                                session = session
                            )
                            PdfGenerator.openPdfInExternalViewer(context, pdf)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.RemoveRedEye, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", fontSize = 11.sp)
                }

                // Share Button (shares attendance PDF)
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val pdf = withContext(Dispatchers.IO) {
                                PdfGenerator.generateAttendancePdf(context, session, entries)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Attendance PDF Shared",
                                details = "Shared attendance sheet PDF (${entries.size} staff)",
                                session = session
                            )
                            PdfGenerator.sharePdf(context, pdf)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", fontSize = 11.sp)
                }
            }

            val holidaysInWeek = remember(session.dateColumns, session.dayNames, session.sundayDate, session.holidayDates) {
                session.dateColumns.filterIndexed { idx, date ->
                    val dayName = session.dayNames.getOrElse(idx) { "" }
                    val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true)
                    !isSunday && session.holidayDates.contains(date)
                }
            }
            if (holidaysInWeek.isNotEmpty()) {
                val isDarkHol = LocalIsDarkTheme.current
                val workingDaysCount = (session.dateColumns.size - 1 - holidaysInWeek.size).coerceAtLeast(0)
                Surface(
                    color = if (isDarkHol) Color(0xFF3E1F1F) else Color(0xFFFFF0EA),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = if (isDarkHol) Color(0xFFEF9A9A) else Color(0xFFC0392B),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${holidaysInWeek.size} Holiday${if (holidaysInWeek.size == 1) "" else "s"} marked (${holidaysInWeek.joinToString(", ")}) • Max working days: $workingDaysCount",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkHol) Color(0xFFEF9A9A) else Color(0xFFC0392B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            val todayDateStr = remember(session.id, session.dateColumns, session.monthYear) {
                IndianTimeHelper.getTodayDateStringInSession(session)
            }
            val todayIsMarkable = todayDateStr != null &&
                todayDateStr != session.sundayDate &&
                !session.holidayDates.contains(todayDateStr) &&
                !session.isAttendanceLocked

            val pendingTodayEntries = remember(entries, todayDateStr, todayIsMarkable) {
                if (!todayIsMarkable) emptyList()
                else entries.filter { entry ->
                    val status = entry.dailyStatus[todayDateStr]?.split(":")?.firstOrNull().orEmpty()
                    status.isBlank()
                }
            }
            val markedTodayCount = (entries.size - pendingTodayEntries.size).coerceAtLeast(0)

            if (todayIsMarkable && entries.isNotEmpty()) {
                val isDarkToday = LocalIsDarkTheme.current
                val allDone = pendingTodayEntries.isEmpty()
                val pillBg = when {
                    allDone -> if (isDarkToday) Color(0xFF143320) else Color(0xFFE8F5E9)
                    showPendingTodayOnly -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                }
                val pillFg = when {
                    allDone -> if (isDarkToday) Color(0xFF81C784) else Color(0xFF2E7D32)
                    showPendingTodayOnly -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = pillBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 6.dp)
                        .clickable(enabled = pendingTodayEntries.isNotEmpty() || showPendingTodayOnly) {
                            AppHaptics.performHaptic(context)
                            showPendingTodayOnly = !showPendingTodayOnly
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (allDone) {
                                "Today ($todayDateStr): All ${entries.size} staff marked"
                            } else {
                                "Today ($todayDateStr): $markedTodayCount/${entries.size} marked • ${pendingTodayEntries.size} pending"
                            },
                            fontSize = 11.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillFg,
                            modifier = Modifier.weight(1f)
                        )
                        if (pendingTodayEntries.isNotEmpty() || showPendingTodayOnly) {
                            Text(
                                text = if (showPendingTodayOnly) "Show All ▾" else "Filter Pending ▸",
                                fontSize = 11.8.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            val displayedEntries = if (showPendingTodayOnly && todayIsMarkable) {
                pendingTodayEntries
            } else {
                entries
            }

            // Content Area based on Display Mode
            when (displayMode) {
                AttendanceDisplayMode.CARD -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = displayedEntries,
                            key = { _, entry -> entry.employee.id },
                            contentType = { _, _ -> "attendanceCard" }
                        ) { _, entry ->
                            val origIndex = entries.indexOfFirst { it.employee.id == entry.employee.id }
                            if (origIndex != -1) {
                                EmployeeAttendanceCard(
                                    index = origIndex,
                                    entry = entry,
                                    session = session,
                                    onDailyStatusChanged = { date, nextStatus ->
                                        ensureEditable {
                                            onUpdateDailyStatus(origIndex, date, nextStatus)
                                        }
                                    },
                                    onNumberClick = {
                                        ensureEditable {
                                            directEditIndex = origIndex
                                            directEditDays = entry.daysAttended.toString()
                                        }
                                    },
                                    onEmployeeClick = {
                                        ensureEditable {
                                            editingEmployee = entry.employee
                                        }
                                    }
                                )
                            }
                        }
                    }
                }



                AttendanceDisplayMode.TABLE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        AttendanceTableView(
                            session = session,
                            entries = displayedEntries,
                            isEditLocked = session.isAttendanceLocked,
                            onLockedAttempt = { showLockedUnlockDialog = true },
                            onDaysChanged = { dispIdx, newDays ->
                                val targetEmpId = displayedEntries.getOrNull(dispIdx)?.employee?.id
                                val origIdx = entries.indexOfFirst { it.employee.id == targetEmpId }
                                if (origIdx != -1) {
                                    ensureEditable { onUpdateDays(origIdx, newDays) }
                                }
                            },
                            onDailyStatusChanged = { dispIdx, date, nextStatus ->
                                val targetEmpId = displayedEntries.getOrNull(dispIdx)?.employee?.id
                                val origIdx = entries.indexOfFirst { it.employee.id == targetEmpId }
                                if (origIdx != -1) {
                                    ensureEditable { onUpdateDailyStatus(origIdx, date, nextStatus) }
                                }
                            },
                            onEditEmployee = { editingEmployee = it.employee },
                            onToggleHolidayDate = { date ->
                                ensureEditable {
                                    val updatedHolidays = session.holidayDates.toMutableList()
                                    val markedHoliday = if (updatedHolidays.contains(date)) {
                                        updatedHolidays.remove(date)
                                        false
                                    } else {
                                        updatedHolidays.add(date)
                                        true
                                    }
                                    onUpdateSession(session.copy(holidayDates = updatedHolidays))
                                    Toast.makeText(
                                        context,
                                        if (markedHoliday) "Date $date marked as Holiday" else "Holiday removed for date $date",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (showConfirmMarkUnpaidDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmMarkUnpaidDialog = false },
            title = {
                Text("Mark Week as Unpaid?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Reverting this settled week back to UNPAID will unlock staff duty editing and clear any pending payment appeal notes for this session."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showConfirmMarkUnpaidDialog = false
                        onToggleSessionPaidStatus?.invoke(session.id, false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Mark Unpaid")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmMarkUnpaidDialog = false }) {
                    Text("Keep Paid")
                }
            }
        )
    }

    if (showLockedUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showLockedUnlockDialog = false },
            title = {
                Text(
                    text = if (session.isPaid) "Paid Week Locked" else "Attendance Locked",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (session.isPaid) {
                        "This week is already marked as PAID. Modifying attendance may change the finalized salary totals. Unlock editing for this session?"
                    } else {
                        "Attendance editing is currently locked for this week. Unlock editing to make changes?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showLockedUnlockDialog = false
                        onUpdateSession(session.copy(isLocked = false))
                        ActivityLogger.log(
                            context = context,
                            category = LogCategory.ATTENDANCE,
                            action = if (session.isPaid) "Paid Week Unlocked for Edits" else "Attendance Unlocked",
                            details = "Admin unlocked attendance editing for week (${session.paidDate.ifBlank { "Settled" }})",
                            session = session
                        )
                    }
                ) {
                    Text("Unlock Edits")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockedUnlockDialog = false }) {
                    Text("Keep Locked")
                }
            }
        )
    }

    if (showWeekStaffDialog) {
        val directoryStaff = remember(allEmployees, entries) {
            if (allEmployees.isNotEmpty()) allEmployees else entries.map { it.employee }
        }
        val entryDaysMap = remember(entries) {
            entries.associate { it.employee.id to it.daysAttended }
        }
        var selectedEmpIds by remember(showWeekStaffDialog, entries) {
            mutableStateOf(entries.map { it.employee.id }.toSet())
        }

        AlertDialog(
            onDismissRequest = { showWeekStaffDialog = false },
            title = {
                Column {
                    Text("Staff in This Week", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        text = "Include former/left staff for old records or exclude staff who weren't working during ${IndianTimeHelper.formatSessionWeekRange(session)}.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedEmpIds = directoryStaff.filter { it.isActive }.map { it.id }.toSet()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("Active Only", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedEmpIds = directoryStaff.map { it.id }.toSet()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text("Select All", fontSize = 11.5.sp)
                        }
                    }

                    HorizontalDivider()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = directoryStaff,
                            key = { _, emp -> emp.id }
                        ) { _, emp ->
                            val isChecked = emp.id in selectedEmpIds
                            val daysInWeek = entryDaysMap[emp.id] ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppHaptics.performHaptic(context)
                                        selectedEmpIds = if (isChecked) selectedEmpIds - emp.id else selectedEmpIds + emp.id
                                    }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        AppHaptics.performHaptic(context)
                                        selectedEmpIds = if (checked) selectedEmpIds + emp.id else selectedEmpIds - emp.id
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = emp.name,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (!emp.isActive) {
                                            Surface(
                                                color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "FORMER",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFB45309),
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(emp.designation)
                                            if (daysInWeek > 0) append(" • $daysInWeek days marked")
                                        },
                                        fontSize = 11.sp,
                                        color = if (!isChecked && daysInWeek > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedEmpIds.isNotEmpty(),
                    onClick = {
                        AppHaptics.performHaptic(context)
                        val selectedList = directoryStaff.filter { it.id in selectedEmpIds }
                        onUpdateSessionEmployees(selectedList)
                        showWeekStaffDialog = false
                    }
                ) {
                    Text("Save (${selectedEmpIds.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWeekStaffDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSessionManagerDialog) {
        SessionManagerDialog(
            sessions = sessions,
            currentSessionId = session.id,
            allSessionEntries = allSessionEntries,
            onSelectSession = onSelectSession,
            onCreateNewSession = onCreateNewSession,
            onDeleteSession = onDeleteSession,
            onDismiss = { showSessionManagerDialog = false }
        )
    }

    if (showEditSessionDialog) {
        SessionEditDialog(
            session = session,
            onDismiss = { showEditSessionDialog = false },
            onSave = { updated ->
                onUpdateSession(updated)
                showEditSessionDialog = false
            }
        )
    }

    // Direct Edit Attended Days Dialog (Max 7 Days)
    directEditIndex?.let { idx ->
        if (idx in entries.indices) {
            val staff = entries[idx]
            AlertDialog(
                onDismissRequest = { directEditIndex = null },
                title = { Text("Attended Days") },
                text = {
                    Column {
                        Text(
                            text = "${staff.employee.name} (${staff.employee.designation})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        OutlinedTextField(
                            value = directEditDays,
                            onValueChange = { directEditDays = it },
                            label = { Text("Days Present (Max 7)") },
                            placeholder = { Text("0 to 7") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            val days = directEditDays.toIntOrNull() ?: staff.daysAttended
                            onUpdateDays(idx, days.coerceIn(0, 7))
                            directEditIndex = null
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { directEditIndex = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    editingEmployee?.let { emp ->
        EmployeeDialog(
            employee = emp,
            onDismiss = { editingEmployee = null },
            onSave = { updated ->
                onSaveEmployee(updated)
                editingEmployee = null
            }
        )
    }
}

/**
 * 1-Column Liquid Glass Card View item for Attendance Form with interactive day strip
 */
@Composable
fun EmployeeAttendanceCard(
    index: Int,
    entry: StaffAttendanceEntry,
    session: AttendanceSession,
    onDailyStatusChanged: (String, String) -> Unit,
    onNumberClick: () -> Unit,
    onEmployeeClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1),
                RoundedCornerShape(14.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF1E293B).copy(alpha = 0.92f) else LiquidGlassColors.GlassCardBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Sr No, Avatar, Name & Designation
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "#${index + 1}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )

                    EmployeeAvatar(
                        employee = entry.employee,
                        size = 38.dp,
                        modifier = Modifier.clickable {
                            AppHaptics.performHaptic(context)
                            onEmployeeClick()
                        }
                    )
                    Spacer(modifier = Modifier.width(10.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable {
                                AppHaptics.performHaptic(context)
                                onEmployeeClick()
                            }
                    ) {
                        val nameFontSize = if (entry.employee.name.length > 25) 13.sp else 15.sp
                        Text(
                            text = entry.employee.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = nameFontSize,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false
                        )
                        Text(
                            text = entry.employee.designation,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false
                        )
                    }
                }

                // Right: Present Days badge only
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable {
                        AppHaptics.performHaptic(context)
                        onNumberClick()
                    }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d", entry.daysAttended),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Days",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Interactive Day-by-Day (P / A / H / L) attendance strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in session.dateColumns.indices) {
                    val date = session.dateColumns[i]
                    val dayName = if (i < session.dayNames.size) session.dayNames[i] else ""
                    val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true)
                    val isHoliday = !isSunday && session.holidayDates.contains(date)
                    val isOffDay = isSunday || isHoliday
                    val fullStatus = entry.dailyStatus[date] ?: ""
                    val cleanStatus = fullStatus.split(":").firstOrNull() ?: fullStatus

                    val (bgColor, textColor, label) = when {
                        isHoliday -> Triple(
                            if (isDark) Color(0xFF3E1F1F) else Color(0xFFFFEBEE),
                            if (isDark) Color(0xFFEF9A9A) else Color(0xFFC62828),
                            "$date HOL"
                        )
                        cleanStatus == "P" -> Triple(
                            if (isDark) Color(0xFF1B5E20).copy(alpha = 0.35f) else Color(0xFFE8F5E9),
                            if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32),
                            if (isSunday) "$date SUN: P" else "$date: P"
                        )
                        cleanStatus == "A" -> Triple(
                            if (isDark) Color(0xFFB71C1C).copy(alpha = 0.35f) else Color(0xFFFFEBEE),
                            if (isDark) Color(0xFFE57373) else Color(0xFFC62828),
                            if (isSunday) "$date SUN: A" else "$date: A"
                        )
                        isSunday -> Triple(
                            if (isDark) Color(0xFF3E1F1F) else Color(0xFFFFEBEE),
                            if (isDark) Color(0xFFEF9A9A) else Color(0xFFC62828),
                            "$date SUN"
                        )
                        else -> Triple(
                            if (isDark) Color(0xFF334155).copy(alpha = 0.45f) else Color(0xFFF1F5F9),
                            if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
                            "$date: -"
                        )
                    }
                    val borderColor = if (isOffDay && (isHoliday || cleanStatus.isEmpty())) Color(0xFFEF9A9A) else textColor.copy(alpha = 0.45f)

                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.clickable {
                            AppHaptics.performHaptic(context)
                            if (isHoliday) {
                                Toast.makeText(
                                    context,
                                    "Date $date is marked as Holiday (unmark in Table View to edit)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                val next = when (cleanStatus) {
                                    "P" -> "A"
                                    "A" -> ""
                                    else -> "P"
                                }
                                val finalNext = if (next.isNotBlank()) "$next:F" else ""
                                onDailyStatusChanged(date, finalNext)
                            }
                        }
                    ) {
                        Text(
                            text = label,
                            color = textColor,
                            fontSize = 10.5.sp,
                            fontWeight = if (isOffDay) FontWeight.Bold else FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val appealNote = entry.dailyStatus[StaffAttendanceEntry.APPEAL_NOTE_KEY]
                ?: entry.dailyStatus["__APPEAL_NOTE__"]
            if (!appealNote.isNullOrBlank()) {
                val appealBg = if (isDark) Color(0xFFE65100).copy(alpha = 0.18f) else Color(0xFFFFF3E0)
                val appealTint = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                val appealSubTint = if (isDark) Color(0xFFFFCC80) else Color(0xFFBF360C)
                Surface(
                    color = appealBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = appealTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Appeal: Payment Not Received",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = appealTint
                            )
                            if (appealNote.isNotBlank() && appealNote != "Payment not credited to bank account yet.") {
                                Text(
                                    text = appealNote,
                                    fontSize = 11.sp,
                                    color = appealSubTint,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


@Preview(showBackground = true)
@Composable
fun AttendanceFormScreenPreview() {
    NonTeachingStaffChangesTheme {
        val sampleSession = AttendanceSession(
            id = 1L,
            monthYear = "OCTOBER 2026",
            dateColumns = listOf("26", "27", "28", "29", "30", "31", "01"),
            dayNames = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
            sundayDate = "01"
        )
        val sampleEntries = listOf(
            StaffAttendanceEntry(
                employee = Employee(id = 1L, name = "John Doe", designation = "Clerk", bankAccountNo = "1234567890", ifscCode = "SBIN0001234"),
                daysAttended = 6,
                dailyStatus = mapOf("26" to "P", "27" to "P", "28" to "P", "29" to "P", "30" to "P", "31" to "P", "01" to "A")
            ),
            StaffAttendanceEntry(
                employee = Employee(id = 2L, name = "Jane Smith", designation = "Attendant", bankAccountNo = "0987654321", ifscCode = "SBIN0001234"),
                daysAttended = 5,
                dailyStatus = mapOf("26" to "P", "27" to "P", "28" to "P", "29" to "P", "30" to "A", "31" to "P", "01" to "")
            )
        )
        AttendanceFormScreen(
            session = sampleSession,
            sessions = listOf(sampleSession),
            entries = sampleEntries,
            onUpdateSession = {},
            onUpdateDays = { _, _ -> },
            onSaveEmployee = {}
        )
    }
}
