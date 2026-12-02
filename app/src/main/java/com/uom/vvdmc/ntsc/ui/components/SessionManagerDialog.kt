package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

private enum class SessionQuickFilter {
    ALL,
    MISSING_ONLY,
    UNPAID,
    PAID
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionManagerDialog(
    sessions: List<AttendanceSession>,
    currentSessionId: Long,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>> = emptyMap(),
    onSelectSession: (AttendanceSession) -> Unit,
    onCreateNewSession: (AttendanceSession) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val currencyFmt = remember { NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")) }

    var showCustomCreateForm by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<AttendanceSession?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedYearFilter by remember { mutableStateOf<Int?>(null) }
    var quickFilter by remember { mutableStateOf(SessionQuickFilter.ALL) }

    val timelineItems = remember(sessions) {
        IndianTimeHelper.buildSessionTimelineWithGaps(sessions)
    }

    val missingGapsCount = remember(timelineItems) {
        timelineItems.count { it is IndianTimeHelper.SessionTimelineItem.MissingGap }
    }
    val unpaidCount = remember(sessions) {
        sessions.count { !it.isPaid }
    }
    val availableYears = remember(timelineItems) {
        timelineItems.map { item ->
            when (item) {
                is IndianTimeHelper.SessionTimelineItem.Existing -> item.year
                is IndianTimeHelper.SessionTimelineItem.MissingGap -> item.year
            }
        }.distinct().sortedDescending()
    }

    val filteredTimeline = remember(timelineItems, searchQuery, selectedYearFilter, quickFilter) {
        val q = searchQuery.trim().lowercase(Locale.ENGLISH)
        timelineItems.filter { item ->
            val yearMatches = selectedYearFilter == null || when (item) {
                is IndianTimeHelper.SessionTimelineItem.Existing -> item.year == selectedYearFilter
                is IndianTimeHelper.SessionTimelineItem.MissingGap -> item.year == selectedYearFilter
            }
            if (!yearMatches) return@filter false

            val filterMatches = when (quickFilter) {
                SessionQuickFilter.ALL -> true
                SessionQuickFilter.MISSING_ONLY -> item is IndianTimeHelper.SessionTimelineItem.MissingGap
                SessionQuickFilter.UNPAID -> item is IndianTimeHelper.SessionTimelineItem.Existing && !item.session.isPaid
                SessionQuickFilter.PAID -> item is IndianTimeHelper.SessionTimelineItem.Existing && item.session.isPaid
            }
            if (!filterMatches) return@filter false

            if (q.isEmpty()) return@filter true

            when (item) {
                is IndianTimeHelper.SessionTimelineItem.Existing -> {
                    val range = IndianTimeHelper.formatSessionWeekRange(item.session).lowercase(Locale.ENGLISH)
                    val monthYr = item.session.monthYear.lowercase(Locale.ENGLISH)
                    val datesJoined = item.session.dateColumns.joinToString(" ").lowercase(Locale.ENGLISH)
                    val paidLabel = if (item.session.isPaid) "paid" else "unpaid"
                    range.contains(q) || monthYr.contains(q) || datesJoined.contains(q) || paidLabel.contains(q)
                }
                is IndianTimeHelper.SessionTimelineItem.MissingGap -> {
                    val range = item.weekInfo.weekRangeLabel.lowercase(Locale.ENGLISH)
                    val monthYr = item.weekInfo.monthYear.lowercase(Locale.ENGLISH)
                    range.contains(q) || monthYr.contains(q) || "missing".contains(q)
                }
            }
        }
    }

    // Next, Previous & Current IST week presets
    val nextWeekInfo = remember(sessions) { IndianTimeHelper.getNextUniqueWeekInfo(sessions) }
    val prevWeekInfo = remember(sessions) { IndianTimeHelper.getPreviousUniqueWeekInfo(sessions) }
    val currentWeekInfo = remember { IndianTimeHelper.getCurrentWeekInfo() }

    // Custom / Missing week creation state
    val now = remember { Calendar.getInstance(IndianTimeHelper.IST) }
    var selectedMonthIndex by remember { mutableIntStateOf(now.get(Calendar.MONTH)) }
    var selectedYear by remember { mutableIntStateOf(now.get(Calendar.YEAR)) }
    var monthMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }

    val weeksInMonth = remember(selectedMonthIndex, selectedYear) {
        IndianTimeHelper.getWeeksForMonthAndYear(selectedMonthIndex, selectedYear)
    }

    var selectedPresetWeekInfo by remember { mutableStateOf<IndianTimeHelper.AutoWeekInfo?>(null) }
    var customDatesStr by remember { mutableStateOf(weeksInMonth.firstOrNull()?.dateColumns?.joinToString(", ") ?: "02, 03, 04, 05, 06, 07, 08") }
    var customMonthYear by remember { mutableStateOf("${IndianTimeHelper.MONTHS[selectedMonthIndex]} $selectedYear") }
    var customTitle by remember { mutableStateOf("DAILY ATTENDANCE FOR THE MONTH OF ${IndianTimeHelper.MONTHS[selectedMonthIndex]} $selectedYear") }
    var customDailyRateStr by remember { mutableStateOf("") }
    var fillingGapLabel by remember { mutableStateOf<String?>(null) }

    fun applyMonthYearSelection(monthIdx: Int, yearVal: Int, preferredWeek: IndianTimeHelper.AutoWeekInfo? = null) {
        selectedMonthIndex = monthIdx
        selectedYear = yearVal
        val weeks = IndianTimeHelper.getWeeksForMonthAndYear(monthIdx, yearVal)
        val chosen = preferredWeek ?: weeks.firstOrNull()
        selectedPresetWeekInfo = chosen
        if (chosen != null) {
            customDatesStr = chosen.dateColumns.joinToString(", ")
            customMonthYear = chosen.monthYear
            customTitle = chosen.title
        } else {
            val my = "${IndianTimeHelper.MONTHS[monthIdx]} $yearVal"
            customMonthYear = my
            customTitle = "DAILY ATTENDANCE FOR THE MONTH OF $my"
        }
    }

    fun openCreateForMissingGap(gap: IndianTimeHelper.SessionTimelineItem.MissingGap) {
        val cal = Calendar.getInstance(IndianTimeHelper.IST)
        val baseFmt = java.text.SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IndianTimeHelper.IST }
        val parsed = try {
            baseFmt.parse(gap.weekInfo.monthYear)
        } catch (_: Exception) {
            null
        }
        if (parsed != null) {
            cal.time = parsed
        } else {
            cal.set(Calendar.YEAR, gap.year)
            cal.set(Calendar.MONTH, 0)
        }
        val mIdx = cal.get(Calendar.MONTH)
        val yVal = cal.get(Calendar.YEAR)
        fillingGapLabel = gap.weekInfo.weekRangeLabel
        customDailyRateStr = gap.suggestedDailyPayRate?.toInt()?.toString() ?: ""
        applyMonthYearSelection(mIdx, yVal, gap.weekInfo)
        showCustomCreateForm = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showCustomCreateForm) "Create Week Session" else "Weekly Sessions",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "${sessions.size} Saved",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            if (missingGapsCount > 0 && !showCustomCreateForm) {
                                Surface(
                                    color = if (isDark) Color(0xFF4A181B) else Color(0xFFFFEBEE),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, Color(0xFFE53935).copy(alpha = 0.55f)),
                                    modifier = Modifier.clickable {
                                        AppHaptics.performHaptic(context)
                                        quickFilter = if (quickFilter == SessionQuickFilter.MISSING_ONLY) {
                                            SessionQuickFilter.ALL
                                        } else {
                                            SessionQuickFilter.MISSING_ONLY
                                        }
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828),
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "$missingGapsCount Missing",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828)
                                        )
                                    }
                                }
                            }
                            if (unpaidCount > 0 && !showCustomCreateForm) {
                                Surface(
                                    color = if (isDark) Color(0xFF3E2723) else Color(0xFFFFF3E0),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "$unpaidCount Unpaid",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider()

                if (showCustomCreateForm) {
                    // Custom / Missing Week Entry Form
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!fillingGapLabel.isNullOrBlank()) {
                            Surface(
                                color = if (isDark) Color(0xFF4A181B) else Color(0xFFFFEBEE),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFE53935).copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Filling missing week: $fillingGapLabel",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                        color = if (isDark) Color(0xFFFFCDD2) else Color(0xFFB71C1C)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Select Month & Year (2014 – 2035)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1.35f)) {
                                OutlinedButton(
                                    onClick = { monthMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = IndianTimeHelper.MONTHS[selectedMonthIndex],
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(
                                    expanded = monthMenuExpanded,
                                    onDismissRequest = { monthMenuExpanded = false }
                                ) {
                                    IndianTimeHelper.MONTHS.forEachIndexed { idx, m ->
                                        DropdownMenuItem(
                                            text = { Text(m, fontSize = 12.5.sp) },
                                            onClick = {
                                                monthMenuExpanded = false
                                                fillingGapLabel = null
                                                applyMonthYearSelection(idx, selectedYear)
                                            }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { yearMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = selectedYear.toString(),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(
                                    expanded = yearMenuExpanded,
                                    onDismissRequest = { yearMenuExpanded = false }
                                ) {
                                    IndianTimeHelper.YEARS.forEach { yStr ->
                                        DropdownMenuItem(
                                            text = { Text(yStr, fontSize = 12.5.sp) },
                                            onClick = {
                                                yearMenuExpanded = false
                                                fillingGapLabel = null
                                                applyMonthYearSelection(selectedMonthIndex, yStr.toInt())
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (weeksInMonth.isNotEmpty()) {
                            Text(
                                text = "Weeks in ${IndianTimeHelper.MONTHS[selectedMonthIndex]} $selectedYear:",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                weeksInMonth.forEach { wInfo ->
                                    val isMatch = customDatesStr == wInfo.dateColumns.joinToString(", ")
                                    val alreadySaved = sessions.any {
                                        it.dateColumns == wInfo.dateColumns && it.monthYear.equals(wInfo.monthYear, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = isMatch,
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            selectedPresetWeekInfo = wInfo
                                            customDatesStr = wInfo.dateColumns.joinToString(", ")
                                            customMonthYear = wInfo.monthYear
                                            customTitle = wInfo.title
                                        },
                                        label = {
                                            Text(
                                                text = if (alreadySaved) "✓ ${wInfo.weekRangeLabel}" else wInfo.weekRangeLabel,
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customDatesStr,
                            onValueChange = {
                                customDatesStr = it
                                selectedPresetWeekInfo = null
                            },
                            label = { Text("7 Dates (Mon – Sun)") },
                            placeholder = { Text("02, 03, 04, 05, 06, 07, 08") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = customTitle,
                            onValueChange = { customTitle = it },
                            label = { Text("Form Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Daily Pay Rate for This Week (Optional)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = customDailyRateStr.isBlank(),
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    customDailyRateStr = ""
                                },
                                label = { Text("Default (₹600)", fontSize = 11.sp) }
                            )
                            listOf(400, 500, 600, 700).forEach { preset ->
                                FilterChip(
                                    selected = customDailyRateStr == preset.toString(),
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        customDailyRateStr = preset.toString()
                                    },
                                    label = { Text("₹$preset", fontSize = 11.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customDailyRateStr,
                            onValueChange = { input ->
                                customDailyRateStr = input.filter { it.isDigit() || it == '.' }
                            },
                            label = { Text("Custom Daily Rate (₹)") },
                            placeholder = { Text("Leave blank for staff default (₹600)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                fillingGapLabel = null
                                showCustomCreateForm = false
                            }
                        ) {
                            Text("Back")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                val dates = customDatesStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                val preset = selectedPresetWeekInfo
                                val usePreset = preset != null && preset.dateColumns == dates
                                val finalMonthYear = (if (usePreset) preset.monthYear else customMonthYear.trim().uppercase())
                                val dayNames = if (usePreset) {
                                    preset.dayNames
                                } else {
                                    IndianTimeHelper.deriveDayNames(dates, finalMonthYear)
                                }
                                val sunday = if (usePreset) {
                                    preset.sundayDate
                                } else {
                                    val sunIdx = dayNames.indexOfFirst { it.equals("SUN", ignoreCase = true) }
                                    if (sunIdx in dates.indices) dates[sunIdx] else (dates.lastOrNull() ?: "")
                                }
                                val parsedRate = customDailyRateStr.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                                val newSess = AttendanceSession(
                                    title = customTitle.trim(),
                                    monthYear = finalMonthYear,
                                    dateColumns = dates,
                                    dayNames = dayNames,
                                    sundayDate = sunday,
                                    createdAt = System.currentTimeMillis(),
                                    dailyPayRate = parsedRate
                                )
                                onCreateNewSession(newSess)
                                onDismiss()
                            }
                        ) {
                            Text("Create & Switch")
                        }
                    }
                } else {
                    // Main Weekly Sessions Timeline Hub
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Quick Actions: Next Week + Current / Prev / Custom
                        Button(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                val newSess = AttendanceSession(
                                    title = nextWeekInfo.title,
                                    monthYear = nextWeekInfo.monthYear,
                                    dateColumns = nextWeekInfo.dateColumns,
                                    dayNames = nextWeekInfo.dayNames,
                                    sundayDate = nextWeekInfo.sundayDate,
                                    createdAt = System.currentTimeMillis()
                                )
                                onCreateNewSession(newSess)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Next Week (${nextWeekInfo.weekRangeLabel})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    val existing = sessions.firstOrNull {
                                        it.dateColumns == currentWeekInfo.dateColumns && it.monthYear == currentWeekInfo.monthYear
                                    }
                                    if (existing != null) {
                                        onSelectSession(existing)
                                    } else {
                                        val newSess = AttendanceSession(
                                            title = currentWeekInfo.title,
                                            monthYear = currentWeekInfo.monthYear,
                                            dateColumns = currentWeekInfo.dateColumns,
                                            dayNames = currentWeekInfo.dayNames,
                                            sundayDate = currentWeekInfo.sundayDate,
                                            createdAt = System.currentTimeMillis()
                                        )
                                        onCreateNewSession(newSess)
                                    }
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("This Week", fontSize = 11.sp, maxLines = 1)
                            }

                            FilledTonalButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    val newSess = AttendanceSession(
                                        title = prevWeekInfo.title,
                                        monthYear = prevWeekInfo.monthYear,
                                        dateColumns = prevWeekInfo.dateColumns,
                                        dayNames = prevWeekInfo.dayNames,
                                        sundayDate = prevWeekInfo.sundayDate,
                                        createdAt = System.currentTimeMillis()
                                    )
                                    onCreateNewSession(newSess)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("- Prev Week", fontSize = 11.sp, maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    fillingGapLabel = null
                                    customDailyRateStr = ""
                                    applyMonthYearSelection(now.get(Calendar.MONTH), now.get(Calendar.YEAR))
                                    showCustomCreateForm = true
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Custom/Old", fontSize = 11.sp, maxLines = 1)
                            }
                        }

                        // Search & Filters
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search month, year, or dates",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedYearFilter == null && quickFilter == SessionQuickFilter.ALL,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedYearFilter = null
                                    quickFilter = SessionQuickFilter.ALL
                                },
                                label = { Text("All", fontSize = 11.sp) }
                            )
                            if (missingGapsCount > 0) {
                                FilterChip(
                                    selected = quickFilter == SessionQuickFilter.MISSING_ONLY,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        quickFilter = if (quickFilter == SessionQuickFilter.MISSING_ONLY) {
                                            SessionQuickFilter.ALL
                                        } else {
                                            SessionQuickFilter.MISSING_ONLY
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = if (isDark) Color(0xFF5D1F22) else Color(0xFFFFCDD2),
                                        selectedLabelColor = if (isDark) Color(0xFFFF8A80) else Color(0xFFB71C1C)
                                    ),
                                    label = { Text("Missing ($missingGapsCount)", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                )
                            }
                            if (unpaidCount > 0) {
                                FilterChip(
                                    selected = quickFilter == SessionQuickFilter.UNPAID,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        quickFilter = if (quickFilter == SessionQuickFilter.UNPAID) {
                                            SessionQuickFilter.ALL
                                        } else {
                                            SessionQuickFilter.UNPAID
                                        }
                                    },
                                    label = { Text("Unpaid ($unpaidCount)", fontSize = 11.sp) }
                                )
                            }
                            FilterChip(
                                selected = quickFilter == SessionQuickFilter.PAID,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    quickFilter = if (quickFilter == SessionQuickFilter.PAID) {
                                        SessionQuickFilter.ALL
                                    } else {
                                        SessionQuickFilter.PAID
                                    }
                                },
                                label = { Text("Paid", fontSize = 11.sp) }
                            )
                            availableYears.forEach { yr ->
                                FilterChip(
                                    selected = selectedYearFilter == yr,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedYearFilter = if (selectedYearFilter == yr) null else yr
                                    },
                                    label = { Text(yr.toString(), fontSize = 11.sp) }
                                )
                            }
                        }

                        // Chronological Sessions & Missing Gaps Timeline
                        if (filteredTimeline.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No matching weeks found.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                items(
                                    items = filteredTimeline,
                                    key = { item ->
                                        when (item) {
                                            is IndianTimeHelper.SessionTimelineItem.Existing -> "sess_${item.session.id}"
                                            is IndianTimeHelper.SessionTimelineItem.MissingGap -> "gap_${item.mondayKey}"
                                        }
                                    }
                                ) { item ->
                                    when (item) {
                                        is IndianTimeHelper.SessionTimelineItem.Existing -> {
                                            val sess = item.session
                                            val isSelected = sess.id == currentSessionId
                                            val sessEntries = allSessionEntries[sess.id]
                                            val staffCount = sessEntries?.size
                                            val totalDays = sessEntries?.sumOf { it.daysAttended }
                                            val totalAmt = sessEntries?.sumOf {
                                                (it.daysAttended * sess.effectiveRateFor(it.employee)).toLong()
                                            }
                                            val effectiveRate = sess.dailyPayRate?.toInt()
                                                ?: sessEntries?.firstOrNull()?.employee?.perDayRate?.toInt()
                                                ?: 600
                                            val isCustomRate = sess.dailyPayRate != null

                                            val cardBg = when {
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                isDark -> Color(0xFF1E293B)
                                                else -> MaterialTheme.colorScheme.surface
                                            }
                                            val borderStroke = when {
                                                isSelected -> BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary)
                                                isDark -> BorderStroke(1.dp, Color(0xFF334155))
                                                else -> BorderStroke(1.dp, Color(0xFFCBD5E1))
                                            }

                                            Card(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        AppHaptics.performHaptic(context)
                                                        onSelectSession(sess)
                                                        onDismiss()
                                                    },
                                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                                border = borderStroke,
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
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
                                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(7.dp))
                                                            Text(
                                                                text = IndianTimeHelper.formatSessionWeekRange(sess),
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 13.5.sp,
                                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }

                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            if (isSelected) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(10.dp),
                                                                    color = MaterialTheme.colorScheme.primary
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    ) {
                                                                        Icon(
                                                                            Icons.Default.Check,
                                                                            contentDescription = "Active",
                                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                                            modifier = Modifier.size(11.dp)
                                                                        )
                                                                        Spacer(modifier = Modifier.width(3.dp))
                                                                        Text(
                                                                            text = "ACTIVE",
                                                                            fontSize = 9.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = MaterialTheme.colorScheme.onPrimary
                                                                        )
                                                                    }
                                                                }
                                                            } else if (sessions.size > 1) {
                                                                IconButton(
                                                                    onClick = {
                                                                        AppHaptics.performHaptic(context)
                                                                        sessionToDelete = sess
                                                                    },
                                                                    modifier = Modifier.size(26.dp)
                                                                ) {
                                                                    Icon(
                                                                        Icons.Default.Delete,
                                                                        contentDescription = "Delete",
                                                                        tint = MaterialTheme.colorScheme.error,
                                                                        modifier = Modifier.size(17.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }

                                                    // Badges row: PAID/UNPAID + LOCKED/OPEN + Daily Rate
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val paidBg = when {
                                                            sess.isPaid && isDark -> Color(0xFF143320)
                                                            sess.isPaid -> Color(0xFFE8F5E9)
                                                            isDark -> Color(0xFF3E2723)
                                                            else -> Color(0xFFFFF3E0)
                                                        }
                                                        val paidFg = when {
                                                            sess.isPaid && isDark -> Color(0xFF81C784)
                                                            sess.isPaid -> Color(0xFF2E7D32)
                                                            isDark -> Color(0xFFFFB74D)
                                                            else -> Color(0xFFE65100)
                                                        }
                                                        Surface(color = paidBg, shape = RoundedCornerShape(6.dp)) {
                                                            Text(
                                                                text = if (sess.isPaid) "PAID" else "UNPAID",
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = paidFg,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }

                                                        val isLocked = sess.isAttendanceLocked
                                                        val lockBg = when {
                                                            isLocked && isDark -> Color(0xFF1E264D)
                                                            isLocked -> Color(0xFFE8EAF6)
                                                            isDark -> Color(0xFF103532)
                                                            else -> Color(0xFFE0F2F1)
                                                        }
                                                        val lockFg = when {
                                                            isLocked && isDark -> Color(0xFF9FA8DA)
                                                            isLocked -> Color(0xFF283593)
                                                            isDark -> Color(0xFF80CBC4)
                                                            else -> Color(0xFF00695C)
                                                        }
                                                        Surface(color = lockBg, shape = RoundedCornerShape(6.dp)) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                                                    contentDescription = null,
                                                                    tint = lockFg,
                                                                    modifier = Modifier.size(10.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(3.dp))
                                                                Text(
                                                                    text = if (isLocked) "LOCKED" else "UNLOCKED",
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = lockFg
                                                                )
                                                            }
                                                        }

                                                        val rateBg = when {
                                                            isCustomRate && isDark -> Color(0xFF3E2A12)
                                                            isCustomRate -> Color(0xFFFFF8E1)
                                                            isDark -> Color(0xFF263244)
                                                            else -> Color(0xFFF1F5F9)
                                                        }
                                                        val rateFg = when {
                                                            isCustomRate && isDark -> Color(0xFFFFCA28)
                                                            isCustomRate -> Color(0xFFB45309)
                                                            isDark -> Color(0xFFCBD5E1)
                                                            else -> Color(0xFF334155)
                                                        }
                                                        Surface(color = rateBg, shape = RoundedCornerShape(6.dp)) {
                                                            Text(
                                                                text = "₹$effectiveRate/day",
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = rateFg,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }

                                                    // Data-relevant summary line
                                                    val summaryText = if (staffCount != null && totalDays != null && totalAmt != null) {
                                                        val holPart = if (sess.holidayDates.isNotEmpty()) " • ${sess.holidayDates.size} Hol" else ""
                                                        val paidDatePart = if (sess.isPaid && sess.paidDate.isNotBlank()) " • Settled ${sess.paidDate}" else ""
                                                        "$staffCount Staff • $totalDays Days • ₹${currencyFmt.format(totalAmt)}$holPart$paidDatePart"
                                                    } else {
                                                        "Dates: ${sess.dateColumns.firstOrNull() ?: ""}–${sess.dateColumns.lastOrNull() ?: ""} • ${sess.monthYear}"
                                                    }
                                                    Text(
                                                        text = summaryText,
                                                        fontSize = 11.5.sp,
                                                        color = if (isSelected) {
                                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        is IndianTimeHelper.SessionTimelineItem.MissingGap -> {
                                            val gapBg = if (isDark) Color(0xFF3A1619) else Color(0xFFFFEBEE)
                                            val gapBorder = if (isDark) Color(0xFFEF5350).copy(alpha = 0.65f) else Color(0xFFE53935).copy(alpha = 0.6f)
                                            val gapTitleFg = if (isDark) Color(0xFFFFCDD2) else Color(0xFFB71C1C)
                                            val gapSubFg = if (isDark) Color(0xFFEF9A9A) else Color(0xFFC62828)

                                            Card(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        AppHaptics.performHaptic(context)
                                                        openCreateForMissingGap(item)
                                                    },
                                                colors = CardDefaults.cardColors(containerColor = gapBg),
                                                border = BorderStroke(1.4.dp, gapBorder),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Warning,
                                                            contentDescription = "Missing Week",
                                                            tint = gapSubFg,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Column {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Surface(
                                                                    color = if (isDark) Color(0xFF7F1D1D) else Color(0xFFFFCDD2),
                                                                    shape = RoundedCornerShape(4.dp)
                                                                ) {
                                                                    Text(
                                                                        text = "MISSING WEEK",
                                                                        fontSize = 9.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = gapTitleFg,
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                    )
                                                                }
                                                                Text(
                                                                    text = item.weekInfo.weekRangeLabel,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 13.sp,
                                                                    color = gapTitleFg,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                            Text(
                                                                text = "In-between record missing • Tap + Add to fill",
                                                                fontSize = 11.sp,
                                                                color = gapSubFg,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.width(6.dp))

                                                    FilledTonalButton(
                                                        onClick = {
                                                            AppHaptics.performHaptic(context)
                                                            openCreateForMissingGap(item)
                                                        },
                                                        colors = ButtonDefaults.filledTonalButtonColors(
                                                            containerColor = if (isDark) Color(0xFF7F1D1D) else Color(0xFFD32F2F),
                                                            contentColor = Color.White
                                                        ),
                                                        shape = RoundedCornerShape(8.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                        modifier = Modifier.height(32.dp)
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text("Add", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    // Delete Session Confirmation Dialog
    sessionToDelete?.let { sess ->
        SensitiveActionAuthDialog(
            title = "Delete Week Session?",
            description = "Are you sure you want to delete the session for ${IndianTimeHelper.formatSessionWeekRange(sess)}? All attendance records for this week will be permanently removed.",
            confirmButtonText = "Delete Week",
            onAuthenticated = {
                onDeleteSession(sess.id)
                sessionToDelete = null
            },
            onDismiss = { sessionToDelete = null }
        )
    }
}
