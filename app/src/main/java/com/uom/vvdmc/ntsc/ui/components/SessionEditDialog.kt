package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.IndianTimeHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEditDialog(
    session: AttendanceSession,
    onDismiss: () -> Unit,
    onSave: (AttendanceSession) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(session.title) }
    var monthYear by remember { mutableStateOf(session.monthYear) }
    var dateColumnsStr by remember { mutableStateOf(session.dateColumns.joinToString(", ")) }
    var sundayDate by remember { mutableStateOf(session.sundayDate) }
    var holidayDates by remember { mutableStateOf(session.holidayDates) }

    fun applyAutoIST() {
        val autoInfo = IndianTimeHelper.getCurrentWeekInfo()
        title = autoInfo.title
        monthYear = autoInfo.monthYear
        dateColumnsStr = autoInfo.dateColumns.joinToString(", ")
        sundayDate = autoInfo.sundayDate
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    text = "Attendance Session Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // One-tap Auto Fetch Button
                FilledTonalButton(
                    onClick = { applyAutoIST() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text("Auto-Fetch Current Dates & Month", fontWeight = FontWeight.SemiBold)
                }

                Text(
                    text = "Automatically sets current dates and month as per Indian Time Zone (Asia/Kolkata, GMT+5:30) with day names.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedTextField(
                    value = monthYear,
                    onValueChange = {
                        monthYear = it
                        if (title.contains("MONTH OF")) {
                            title = "DAILY ATTENDANCE FOR THE MONTH OF ${it.uppercase()}"
                        }
                    },
                    label = { Text("Month & Year") },
                    placeholder = { Text("e.g. NOVEMBER 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Header Title") },
                    placeholder = { Text("DAILY ATTENDANCE FOR THE MONTH OF ...") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dateColumnsStr,
                    onValueChange = { dateColumnsStr = it },
                    label = { Text("Date Columns (comma separated)") },
                    placeholder = { Text("09, 10, 11, 12, 13, 14, 15") },
                    supportingText = { Text("Days (MON, TUE...) will be auto-calculated below each date") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = sundayDate,
                    onValueChange = { sundayDate = it },
                    label = { Text("Sunday Date") },
                    placeholder = { Text("e.g. 15") },
                    supportingText = { Text("Will show 'SUNDAY' on this column") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Holiday Dates Selection Chips
                val previewDates = dateColumnsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (previewDates.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Holidays (tap to toggle non-Sunday holidays):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            previewDates.filter { it != sundayDate.trim() }.forEach { d ->
                                val isSelected = d in holidayDates
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        holidayDates = if (isSelected) {
                                            holidayDates - d
                                        } else {
                                            holidayDates + d
                                        }
                                    },
                                    label = { Text(if (isSelected) "$d (HOL)" else d, fontSize = 11.5.sp) }
                                )
                            }
                        }
                    }
                }

                // Quick presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            dateColumnsStr = "26, 27, 28, 29, 30, 31, 01"
                            sundayDate = "01"
                            monthYear = "OCTOBER 2026"
                            title = "DAILY ATTENDANCE FOR THE MONTH OF OCTOBER 2026"
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("PDF Sample (26-01)", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = { applyAutoIST() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Current Week", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedDates = dateColumnsStr
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    val finalDates = if (parsedDates.isNotEmpty()) parsedDates else listOf("09", "10", "11", "12", "13", "14", "15")
                    val derivedDays = IndianTimeHelper.deriveDayNames(finalDates, monthYear)
                    val cleanSunday = sundayDate.trim()
                    val cleanHolidays = holidayDates.filter { it in finalDates && it != cleanSunday }.distinct()

                    val updated = session.copy(
                        title = title.trim(),
                        monthYear = monthYear.trim(),
                        dateColumns = finalDates,
                        dayNames = derivedDays,
                        sundayDate = cleanSunday,
                        holidayDates = cleanHolidays
                    )
                    onSave(updated)
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
