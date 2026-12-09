package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.HelpdeskConfig
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.IndianNumberToWordsHelper
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDashboardScreen(
    employee: Employee,
    activeSession: AttendanceSession,
    allSessions: List<AttendanceSession>,
    attendanceEntries: List<StaffAttendanceEntry>,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>>,
    onUpdateDailyStatus: (date: String, newStatus: String) -> Unit,
    onFinalizeAllDrafts: ((Map<String, String>) -> Unit)? = null,
    onUpdateSessionDailyStatus: (sessionId: Long, employeeId: Long, key: String, value: String) -> Unit = { _, _, _, _ -> },
    onRefreshData: () -> Unit = {},
    onOpenHelpdesk: () -> Unit = {},
    totalUsersCount: Int = 7,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { 2 }

    // Current employee entry in active session
    val currentEntry = attendanceEntries.firstOrNull { it.employee.id == employee.id }
        ?: StaffAttendanceEntry(employee = employee)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            onOpenMenu()
                        }
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Open Drawer")
                    }
                },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Employee Portal",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = employee.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            onRefreshData()
                            Toast.makeText(context, "Data Refreshed!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Refresh Data"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sub-tabs (Swipable Left/Right)
            TabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Tab(
                    selected = pagerState.currentPage == 0,
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(0)
                        }
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark Duty", fontWeight = FontWeight.Bold)
                        }
                    }
                )
                Tab(
                    selected = pagerState.currentPage == 1,
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(1)
                        }
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salary Tracker", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page == 0) {
                    // --- TAB 0: MARK DUTY ATTENDANCE ---
                    EmployeeMarkAttendanceView(
                        employee = employee,
                        session = activeSession,
                        entry = currentEntry,
                        onUpdateDailyStatus = onUpdateDailyStatus,
                        onFinalizeAllDrafts = onFinalizeAllDrafts
                    )
                } else {
                    // --- TAB 1: SALARY EARNED TRACKER ---
                    EmployeeSalaryTrackerView(
                        employee = employee,
                        allSessions = allSessions,
                        allSessionEntries = allSessionEntries,
                        onUpdateSessionDailyStatus = onUpdateSessionDailyStatus,
                        onOpenHelpdesk = onOpenHelpdesk,
                        totalUsersCount = totalUsersCount
                    )
                }
            }
        }
    }
}

@Composable
fun EmployeeMarkAttendanceView(
    employee: Employee,
    session: AttendanceSession,
    entry: StaffAttendanceEntry,
    onUpdateDailyStatus: (date: String, newStatus: String) -> Unit,
    onFinalizeAllDrafts: ((Map<String, String>) -> Unit)? = null
) {
    val context = LocalContext.current
    var draftStatusMap by remember(session.id, employee.id) { mutableStateOf(entry.dailyStatus.toMutableMap()) }

    LaunchedEffect(entry.dailyStatus) {
        val merged = draftStatusMap.toMutableMap()
        // Keep unfinalized local drafts on other days while syncing finalized server values
        for ((k, v) in entry.dailyStatus) {
            if (v.contains(":F") || k !in merged || merged[k].isNullOrBlank()) {
                merged[k] = v
            }
        }
        val staleFinalizedKeys = merged.keys.filter { k ->
            k !in entry.dailyStatus && (merged[k]?.contains(":F") == true)
        }
        staleFinalizedKeys.forEach { k -> merged.remove(k) }
        draftStatusMap = merged
    }

    val unfinalizedDrafts = remember(draftStatusMap, entry.dailyStatus, session.dateColumns) {
        buildMap {
            for (d in session.dateColumns) {
                val draft = (draftStatusMap[d] ?: "").split(":").firstOrNull().orEmpty()
                val saved = entry.dailyStatus[d].orEmpty()
                if (draft.isNotBlank() && !saved.contains(":F")) {
                    put(d, "$draft:F")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            // Employee Profile Summary Header
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val bitmap = remember(employee.profilePhotoBase64) {
                                if (employee.profilePhotoBase64.isNotBlank())
                                    com.uom.vvdmc.ntsc.util.ImageCompressor.base64ToBitmap(employee.profilePhotoBase64)
                                else null
                            }
                            if (bitmap != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Profile Photo",
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = employee.name.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = employee.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${employee.designation} • Rate: ₹${session.effectiveRateFor(employee).toInt()}/day",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${entry.daysAttended} / ${session.dateColumns.size} Days",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Current Week Schedule: ${session.monthYear}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = when {
                    session.isPaid && session.isAttendanceLocked ->
                        "This week has been marked PAID & locked. Contact Admin if any correction is needed."
                    session.isAttendanceLocked ->
                        "Attendance editing is locked by Admin for this week. Contact Admin if any correction is needed."
                    else ->
                        "Tap a day to mark Present (P) / Absent (A), then tap 'OK' to finalize duty."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (session.isAttendanceLocked) {
                val isDarkPaidBanner = LocalIsDarkTheme.current
                val bannerBg = if (session.isPaid) {
                    if (isDarkPaidBanner) Color(0xFF143320) else Color(0xFFE8F5E9)
                } else {
                    if (isDarkPaidBanner) Color(0xFF1E264D) else Color(0xFFE8EAF6)
                }
                val bannerFg = if (session.isPaid) {
                    if (isDarkPaidBanner) Color(0xFF81C784) else Color(0xFF2E7D32)
                } else {
                    if (isDarkPaidBanner) Color(0xFF9FA8DA) else Color(0xFF283593)
                }
                Surface(
                    color = bannerBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = bannerFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (session.isPaid) {
                                "Paid Week (${session.paidDate.ifBlank { "Settled" }}) • Duty editing locked"
                            } else {
                                "Attendance Locked by Admin • Duty editing disabled"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = bannerFg
                        )
                    }
                }
            }
            val holidaysInWeek = session.dateColumns.filterIndexed { idx, date ->
                val dayName = session.dayNames.getOrElse(idx) { "" }
                val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true)
                !isSunday && session.holidayDates.contains(date)
            }
            if (holidaysInWeek.isNotEmpty()) {
                val isDarkHolBanner = LocalIsDarkTheme.current
                val workingDays = (session.dateColumns.size - 1 - holidaysInWeek.size).coerceAtLeast(0)
                Surface(
                    color = if (isDarkHolBanner) Color(0xFF3E1F1F) else Color(0xFFFFF0EA),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = if (isDarkHolBanner) Color(0xFFEF9A9A) else Color(0xFFC0392B),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${holidaysInWeek.size} Holiday${if (holidaysInWeek.size == 1) "" else "s"} marked (${holidaysInWeek.joinToString(", ")}) • Max working days: $workingDays",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkHolBanner) Color(0xFFEF9A9A) else Color(0xFFC0392B)
                        )
                    }
                }
            }
            if (unfinalizedDrafts.size >= 2 && !session.isAttendanceLocked && onFinalizeAllDrafts != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        onFinalizeAllDrafts(unfinalizedDrafts)
                        Toast.makeText(
                            context,
                            "Finalized ${unfinalizedDrafts.size} drafted days!",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Finalize All ${unfinalizedDrafts.size} Drafted Days",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Daily Duty Cards
        items(
            items = session.dateColumns.indices.toList(),
            key = { index -> "${session.id}_${session.dateColumns[index]}" },
            contentType = { _ -> "dutyCard" }
        ) { index ->
            val date = session.dateColumns[index]
            val dayName = session.dayNames.getOrElse(index) { "" }
            val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true)
            val isHoliday = !isSunday && session.holidayDates.contains(date)
            val isOffDay = isSunday || isHoliday
            val isFutureDate = remember(session.id, session.dateColumns, session.monthYear, date) {
                IndianTimeHelper.isSessionDateInFuture(session, date)
            }
            val fullStatus = entry.dailyStatus[date] ?: ""
            val isFinalized = fullStatus.contains(":F")
            val isWeekLocked = session.isAttendanceLocked
            val draftVal = (draftStatusMap[date] ?: "").split(":").firstOrNull() ?: ""

            val isDarkCard = LocalIsDarkTheme.current
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isFinalized && !isWeekLocked) {
                        AppHaptics.performHaptic(context)
                        if (isOffDay) {
                            Toast.makeText(
                                context,
                                if (isSunday) "Sunday attendance can only be marked by College Authority/Admin."
                                else "Holiday attendance can only be marked by College Authority/Admin.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else if (isFutureDate) {
                            Toast.makeText(
                                context,
                                "Cannot mark attendance for upcoming future dates.",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            val nextStatus = when (draftVal) {
                                "P" -> "A"
                                "A" -> ""
                                else -> "P"
                            }
                            val updatedMap = draftStatusMap.toMutableMap()
                            if (nextStatus.isEmpty()) updatedMap.remove(date) else updatedMap[date] = nextStatus
                            draftStatusMap = updatedMap
                        }
                    },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    width = if (draftVal.isNotBlank()) 1.5.dp else 1.dp,
                    color = when (draftVal) {
                        "P" -> if (isDarkCard) Color(0xFF4ADE80) else Color(0xFF2E7D32)
                        "A" -> if (isDarkCard) Color(0xFFF87171) else Color(0xFFC62828)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                colors = CardDefaults.cardColors(
                    containerColor = when (draftVal) {
                        "P" -> if (isDarkCard) Color(0xFF143320) else Color(0xFFE8F5E9)
                        "A" -> if (isDarkCard) Color(0xFF3B181C) else Color(0xFFFFEBEE)
                        else -> MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = if (isOffDay) Color(0xFFD32F2F) else MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = date,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (isOffDay) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "$dayName - Date: $date",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (isOffDay) Color(0xFFD32F2F) else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        isSunday -> "Sunday (Admin Only)"
                                        isHoliday -> "Holiday (Admin Only)"
                                        isFutureDate -> "Upcoming date (Not open yet)"
                                        isFinalized -> "Duty Finalized (Locked)"
                                        else -> "Tap card to cycle status"
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Attendance Status Chip
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = when {
                                draftVal == "P" -> Color(0xFF2E7D32)
                                draftVal == "A" -> Color(0xFFC62828)
                                isFutureDate -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = when {
                                    draftVal == "P" -> if (isFinalized) "PRESENT 🔒" else "PRESENT (P)"
                                    draftVal == "A" -> if (isFinalized) "ABSENT 🔒" else "ABSENT (A)"
                                    isFutureDate -> "UPCOMING"
                                    else -> "NOT MARKED"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (draftVal.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // OK / Finalize Button Row
                    if (draftVal.isNotBlank() && (!isWeekLocked || isFinalized)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFinalized) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDarkCard) Color(0xFF1B5E20).copy(alpha = 0.35f) else Color(0xFFE8F5E9)
                                ) {
                                    Text(
                                        text = "✓ Finalized in Main Database",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (isDarkCard) Color(0xFF81C784) else Color(0xFF2E7D32),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            } else {
                                androidx.compose.material3.Button(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        onUpdateDailyStatus(date, "$draftVal:F")
                                        Toast.makeText(context, "Duty finalized for date $date!", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text("OK (Finalize Duty)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class SalaryFilterMode(val label: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeSalaryTrackerView(
    employee: Employee,
    allSessions: List<AttendanceSession>,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>>,
    onUpdateSessionDailyStatus: (sessionId: Long, employeeId: Long, key: String, value: String) -> Unit = { _, _, _, _ -> },
    onOpenHelpdesk: () -> Unit = {},
    totalUsersCount: Int = 7
) {
    val context = LocalContext.current
    var showAppealDialogForSession by remember { mutableStateOf<AttendanceSession?>(null) }
    var appealNoteInput by remember { mutableStateOf("") }

    var filterMode by remember { mutableStateOf(SalaryFilterMode.MONTHLY) }

    // Unique months list
    val allMonths = remember(allSessions) {
        allSessions.map { it.monthYear }.distinct()
    }
    var selectedMonth by remember(allMonths) { mutableStateOf(allMonths.firstOrNull() ?: "") }
    var monthDropdownExpanded by remember { mutableStateOf(false) }

    // Unique years list (newest first)
    val allYears = remember(allSessions) {
        IndianTimeHelper.getAvailableYears(allSessions)
    }
    var selectedYear by remember(allYears) { mutableStateOf(allYears.firstOrNull() ?: "") }
    var yearDropdownExpanded by remember { mutableStateOf(false) }

    val isYearly = filterMode == SalaryFilterMode.YEARLY
    val activePeriodLabel = if (isYearly) {
        selectedYear.ifBlank { "ALL" }
    } else {
        selectedMonth.ifBlank { "ALL" }
    }

    // Filter sessions by selected month or year
    val filteredSessions = remember(allSessions, filterMode, selectedMonth, selectedYear) {
        if (filterMode == SalaryFilterMode.YEARLY) {
            if (selectedYear.isBlank()) allSessions
            else allSessions.filter { IndianTimeHelper.getSessionYear(it).toString() == selectedYear }
        } else {
            if (selectedMonth.isBlank()) allSessions
            else allSessions.filter { it.monthYear == selectedMonth }
        }
    }

    var earnedTotal = 0.0
    var paidAmount = 0.0
    var unpaidAmount = 0.0
    var paidWeeks = 0
    var unpaidWeeks = 0

    val filteredDetails = filteredSessions.map { sess ->
        val entries = allSessionEntries[sess.id] ?: emptyList()
        val empEntry = entries.firstOrNull { it.employee.id == employee.id }
        val days = empEntry?.daysAttended ?: 0
        val earned = days * sess.effectiveRateFor(employee)

        earnedTotal += earned
        if (sess.isPaid) {
            paidAmount += earned
            paidWeeks++
        } else {
            unpaidAmount += earned
            unpaidWeeks++
        }

        Triple(sess, empEntry, earned)
    }

    // Month-by-month breakdown when in Yearly mode
    val monthlyBreakdownForYear = remember(isYearly, filteredDetails) {
        if (!isYearly) {
            emptyList()
        } else {
            filteredDetails
                .groupBy { (sess, _, _) -> sess.monthYear }
                .map { (monthYear, items) ->
                    val days = items.sumOf { (_, entry, _) -> entry?.daysAttended ?: 0 }
                    val amt = items.sumOf { (_, _, earned) -> earned }
                    Triple(monthYear, days, amt)
                }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SalaryFilterMode.entries.forEach { mode ->
                        androidx.compose.material3.FilterChip(
                            selected = filterMode == mode,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                filterMode = mode
                            },
                            label = {
                                Text(
                                    text = mode.label,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!isYearly && allMonths.isNotEmpty()) {
                    // Month Selector Dropdown
                    ExposedDropdownMenuBox(
                        expanded = monthDropdownExpanded,
                        onExpandedChange = { monthDropdownExpanded = !monthDropdownExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedMonth,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Month for Salary Report") },
                            leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )

                        ExposedDropdownMenu(
                            expanded = monthDropdownExpanded,
                            onDismissRequest = { monthDropdownExpanded = false }
                        ) {
                            allMonths.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedMonth = m
                                        monthDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else if (isYearly && allYears.isNotEmpty()) {
                    // Year Selector Dropdown
                    ExposedDropdownMenuBox(
                        expanded = yearDropdownExpanded,
                        onExpandedChange = { yearDropdownExpanded = !yearDropdownExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedYear,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Select Year for Salary Report") },
                            leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )

                        ExposedDropdownMenu(
                            expanded = yearDropdownExpanded,
                            onDismissRequest = { yearDropdownExpanded = false }
                        ) {
                            allYears.forEach { yr ->
                                DropdownMenuItem(
                                    text = { Text(yr, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedYear = yr
                                        yearDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            // Salary Overview Card (Monthly or Yearly)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isYearly) {
                                "YEARLY SALARY EARNED ($activePeriodLabel)"
                            } else {
                                "MONTHLY SALARY EARNED ($activePeriodLabel)"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Icon(
                            Icons.Default.PriceCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Text(
                        text = "₹${String.format(Locale.US, "%.2f", earnedTotal)}",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Text(
                        text = IndianNumberToWordsHelper.convertToWords(earnedTotal),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val isDarkSummary = LocalIsDarkTheme.current
                    val paidCardBg = if (isDarkSummary) Color(0xFF143320) else Color(0xFFE8F5E9)
                    val paidCardFg = if (isDarkSummary) Color(0xFF81C784) else Color(0xFF2E7D32)
                    val pendingCardBg = if (isDarkSummary) Color(0xFF3E2723) else Color(0xFFFFF3E0)
                    val pendingCardFg = if (isDarkSummary) Color(0xFFFFB74D) else Color(0xFFE65100)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = paidCardBg,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Received / Paid", fontSize = 11.sp, color = paidCardFg, fontWeight = FontWeight.Bold)
                                Text("₹${paidAmount.toInt()}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = paidCardFg)
                                Text("$paidWeeks Weeks", fontSize = 10.sp, color = paidCardFg)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = pendingCardBg,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Pending / Unpaid", fontSize = 11.sp, color = pendingCardFg, fontWeight = FontWeight.Bold)
                                Text("₹${unpaidAmount.toInt()}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pendingCardFg)
                                Text("$unpaidWeeks Weeks", fontSize = 10.sp, color = pendingCardFg)
                            }
                        }
                    }
                }
            }
        }

        if (isYearly && monthlyBreakdownForYear.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Month-by-Month Summary ($selectedYear)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        monthlyBreakdownForYear.forEach { (monthLabel, days, amt) ->
                            Surface(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedMonth = monthLabel
                                    filterMode = SalaryFilterMode.MONTHLY
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = monthLabel,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "$days duty days • Tap to view month",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "₹${amt.toInt()}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (isYearly) {
                    "Weekly Breakdown for ${selectedYear.ifBlank { "All Years" }} (${filteredDetails.size} weeks)"
                } else {
                    "Weekly Breakdown for ${selectedMonth.ifBlank { "All Months" }}"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        items(
            items = filteredDetails,
            key = { (sess, _, _) -> sess.id },
            contentType = { _ -> "weeklyBreakdownCard" }
        ) { (sess, empEntry, earned) ->
            val appealNote = empEntry?.dailyStatus?.get(StaffAttendanceEntry.APPEAL_NOTE_KEY)
                ?: empEntry?.dailyStatus?.get("__APPEAL_NOTE__")
            val isAppealResolved = empEntry?.dailyStatus?.get(StaffAttendanceEntry.APPEAL_RESOLVED_KEY) == "true"
            val isAppealed = !appealNote.isNullOrEmpty()

            val isDarkSalary = LocalIsDarkTheme.current
            val paidBg = if (isDarkSalary) Color(0xFF143320) else Color(0xFFE8F5E9)
            val paidFg = if (isDarkSalary) Color(0xFF81C784) else Color(0xFF2E7D32)
            val pendingBg = if (isDarkSalary) Color(0xFF3E2723) else Color(0xFFFFF3E0)
            val pendingFg = if (isDarkSalary) Color(0xFFFFB74D) else Color(0xFFE65100)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDarkSalary) 0.dp else 1.dp),
                border = BorderStroke(1.dp, if (isAppealed) pendingFg else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = sess.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = IndianTimeHelper.formatSessionWeekRange(sess),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Paid / Unpaid Status Badge + Upper-Right Appeal Icon Button
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (sess.isPaid) paidBg else pendingBg
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (sess.isPaid) Icons.Default.CheckCircle else Icons.Default.Pending,
                                            contentDescription = null,
                                            tint = if (sess.isPaid) paidFg else pendingFg,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (sess.isPaid) "PAID" else "UNPAID",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (sess.isPaid) paidFg else pendingFg
                                        )
                                    }
                                }
                                if (sess.isPaid) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Paid on: ${sess.paidDate.ifBlank { "Recently" }}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = paidFg
                                    )
                                    if (isAppealResolved) {
                                        Text(
                                            text = "✓ Appeal Solved",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = paidFg
                                        )
                                    }
                                }
                            }

                            if (sess.isPaid && !isAppealResolved) {
                                val appealIconFg = if (isDarkSalary) Color(0xFFFFAB91) else Color(0xFFD84315)
                                Surface(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        appealNoteInput = appealNote ?: ""
                                        showAppealDialogForSession = sess
                                    },
                                    shape = CircleShape,
                                    color = if (isAppealed) pendingFg.copy(alpha = 0.16f) else appealIconFg.copy(alpha = 0.12f),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isAppealed) pendingFg else appealIconFg.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ReportProblem,
                                            contentDescription = if (isAppealed) "Update Payment Appeal" else "Payment Not Received? Appeal to Admin",
                                            tint = if (isAppealed) pendingFg else appealIconFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Days Attended: ${empEntry?.daysAttended ?: 0} days",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "₹${earned.toInt()}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!appealNote.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = pendingBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ReportProblem,
                                    contentDescription = null,
                                    tint = pendingFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Appeal Sent to Admin: $appealNote",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = pendingFg
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showAppealDialogForSession?.let { sess ->
        val empEntry = (allSessionEntries[sess.id] ?: emptyList()).firstOrNull { it.employee.id == employee.id }
        val earned = (empEntry?.daysAttended ?: 0) * sess.effectiveRateFor(employee)

        Dialog(onDismissRequest = { showAppealDialogForSession = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReportProblem,
                        contentDescription = null,
                        tint = Color(0xFFD84315),
                        modifier = Modifier.size(32.dp)
                    )

                    Text(
                        text = "Payment Not Received Appeal",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "If admin marked this week as Paid but you haven't received your salary due to bank delays, submit an appeal below.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Week: ${sess.title}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                "Earned Salary: ₹${earned.toInt()}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Bank Acc: ${employee.bankAccountNo.ifBlank { "N/A" }} | IFSC: ${employee.ifscCode.ifBlank { "N/A" }}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = appealNoteInput,
                        onValueChange = { appealNoteInput = it },
                        label = { Text("Remark / Bank Issue (Optional)") },
                        placeholder = { Text("e.g. Salary not credited to HDFC account yet") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        singleLine = false
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            val note = appealNoteInput.ifBlank { "Payment not credited to bank account yet." }
                            onUpdateSessionDailyStatus(sess.id, employee.id, StaffAttendanceEntry.APPEAL_NOTE_KEY, note)
                            val dateRange = IndianTimeHelper.formatSessionWeekRange(sess)
                            val helpdeskMsg = "Payment Appeal (${sess.title} • $dateRange • ₹${earned.toInt()}): $note"
                            FirebaseSyncManager.sendHelpdeskMessage(
                                threadId = HelpdeskConfig.adminThreadId(employee.id),
                                threadType = HelpdeskConfig.TYPE_ADMIN_STAFF,
                                participantIds = listOf(HelpdeskConfig.ADMIN_USER_ID, employee.id),
                                participantNames = mapOf(
                                    HelpdeskConfig.ADMIN_USER_ID.toString() to "Admin",
                                    employee.id.toString() to employee.name
                                ),
                                participantDesignations = mapOf(
                                    HelpdeskConfig.ADMIN_USER_ID.toString() to "Administrator",
                                    employee.id.toString() to employee.designation
                                ),
                                senderRole = HelpdeskConfig.ROLE_EMPLOYEE,
                                senderId = employee.id,
                                senderName = employee.name,
                                rawText = helpdeskMsg,
                                topic = "Salary / Payment",
                                totalUsersCount = totalUsersCount
                            )
                            Toast.makeText(context, "Appeal submitted & sent to Helpdesk!", Toast.LENGTH_LONG).show()
                            showAppealDialogForSession = null
                            onOpenHelpdesk()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Submit & Message in Helpdesk", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            val note = appealNoteInput.ifBlank { "Payment not credited to bank account yet." }
                            onUpdateSessionDailyStatus(sess.id, employee.id, StaffAttendanceEntry.APPEAL_NOTE_KEY, note)
                            Toast.makeText(context, "Payment appeal submitted to Admin!", Toast.LENGTH_LONG).show()
                            showAppealDialogForSession = null
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Text("Submit Appeal Only", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }

                    TextButton(
                        onClick = { showAppealDialogForSession = null },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
