package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import java.util.Calendar

@Composable
fun SessionManagerDialog(
    sessions: List<AttendanceSession>,
    currentSessionId: Long,
    onSelectSession: (AttendanceSession) -> Unit,
    onCreateNewSession: (AttendanceSession) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current

    var showCustomCreateForm by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<AttendanceSession?>(null) }

    // Next unique week that does not exist in the database yet
    val nextWeekInfo = remember(sessions) {
        IndianTimeHelper.getNextUniqueWeekInfo(sessions)
    }

    // Previous unique week that does not exist in the database yet
    val prevWeekInfo = remember(sessions) {
        IndianTimeHelper.getPreviousUniqueWeekInfo(sessions)
    }

    // Current Indian Time week
    val currentWeekInfo = remember {
        IndianTimeHelper.getCurrentWeekInfo()
    }

    // Dropdown state for Custom Dates (start year 2014)
    val now = remember { Calendar.getInstance(IndianTimeHelper.IST) }
    var selectedMonthIndex by remember { mutableIntStateOf(now.get(Calendar.MONTH)) }
    var selectedYear by remember { mutableIntStateOf(now.get(Calendar.YEAR)) }

    var monthMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }

    val weeksInMonth = remember(selectedMonthIndex, selectedYear) {
        IndianTimeHelper.getWeeksForMonthAndYear(selectedMonthIndex, selectedYear)
    }

    var customDatesStr by remember(weeksInMonth) {
        mutableStateOf(weeksInMonth.firstOrNull()?.dateColumns?.joinToString(", ") ?: "02, 03, 04, 05, 06, 07, 08")
    }
    var customMonthYear by remember(selectedMonthIndex, selectedYear) {
        mutableStateOf("${IndianTimeHelper.MONTHS[selectedMonthIndex]} $selectedYear")
    }
    var customTitle by remember(customMonthYear) {
        mutableStateOf("DAILY ATTENDANCE FOR THE MONTH OF $customMonthYear")
    }
    var customDailyRateStr by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Weekly Sessions",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${sessions.size} Saved",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "Staff changes & duty cycles are weekly (Mon - Sun)",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showCustomCreateForm) {
                    // Custom Week Entry Form with Month and Year Dropdowns (from 2014)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Custom Week Setup",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Month and Year Dropdowns Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Month Dropdown
                            Box(modifier = Modifier.weight(1.3f)) {
                                OutlinedButton(
                                    onClick = { monthMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = IndianTimeHelper.MONTHS[selectedMonthIndex],
                                        fontSize = 12.sp,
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
                                            text = { Text(m, fontSize = 12.sp) },
                                            onClick = {
                                                selectedMonthIndex = idx
                                                monthMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Year Dropdown (starts from 2014)
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { yearMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = selectedYear.toString(),
                                        fontSize = 12.sp,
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
                                            text = { Text(yStr, fontSize = 12.sp) },
                                            onClick = {
                                                selectedYear = yStr.toInt()
                                                yearMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Quick-Select Week Chips in selected Month & Year
                        if (weeksInMonth.isNotEmpty()) {
                            Text(
                                text = "Available weeks in ${IndianTimeHelper.MONTHS[selectedMonthIndex]} $selectedYear:",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                weeksInMonth.forEachIndexed { wIdx, wInfo ->
                                    val isMatch = customDatesStr == wInfo.dateColumns.joinToString(", ")
                                    FilterChip(
                                        selected = isMatch,
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            customDatesStr = wInfo.dateColumns.joinToString(", ")
                                            customMonthYear = wInfo.monthYear
                                            customTitle = wInfo.title
                                        },
                                        label = {
                                            Text(
                                                text = "W${wIdx + 1}: ${wInfo.dateColumns.first()}-${wInfo.dateColumns.last()}",
                                                fontSize = 11.sp
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customDatesStr,
                            onValueChange = { customDatesStr = it },
                            label = { Text("7 Dates (comma separated)") },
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
                        OutlinedTextField(
                            value = customDailyRateStr,
                            onValueChange = { input ->
                                customDailyRateStr = input.filter { it.isDigit() || it == '.' }
                            },
                            label = { Text("Daily Pay Rate for This Week (₹, optional)") },
                            placeholder = { Text("Default ₹600 (e.g. 400 for 2025)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showCustomCreateForm = false }) {
                                Text("Back")
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    val dates = customDatesStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                    val dayNames = IndianTimeHelper.deriveDayNames(dates, customMonthYear)
                                    val sunday = dates.lastOrNull() ?: ""
                                    val parsedRate = customDailyRateStr.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                                    val newSess = AttendanceSession(
                                        title = customTitle.trim(),
                                        monthYear = customMonthYear.trim().uppercase(),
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
                    }
                } else {
                    // Quick Action Buttons for Weekly Cycles
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1-Tap "+ Next Week" button (always unique forward)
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
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "+ Next Week (${nextWeekInfo.weekRangeLabel})",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        // Secondary row: "+ Current Week" and "- Prev Week" (always unique backward)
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
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Current Week", fontSize = 11.5.sp)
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
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("- Prev Week", fontSize = 11.5.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Saved Weeks (tap any week to switch):",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Sessions List
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = sessions,
                            key = { sess -> sess.id },
                            contentType = { _ -> "sessionCard" }
                        ) { sess ->
                            val isSelected = sess.id == currentSessionId
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        AppHaptics.performHaptic(context)
                                        onSelectSession(sess)
                                        onDismiss()
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else if (isDark) {
                                        Color(0xFF1E293B)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = if (isSelected) {
                                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                } else if (isDark) {
                                    BorderStroke(1.dp, Color(0xFF334155))
                                } else {
                                    BorderStroke(1.dp, Color(0xFFCBD5E1))
                                },
                                shape = RoundedCornerShape(10.dp)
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
                                            imageVector = Icons.Default.DateRange,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = IndianTimeHelper.formatSessionWeekRange(sess),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Dates: ${sess.dateColumns.joinToString(", ")} (Sun: ${sess.sundayDate})",
                                                fontSize = 11.sp,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isSelected) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = "Active",
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(12.dp)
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
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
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
        },
        confirmButton = {
            if (!showCustomCreateForm) {
                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showCustomCreateForm = true
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Custom Dates")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )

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
