package com.uom.vvdmc.ntsc.ui.components

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.util.AppHaptics
import java.util.Locale

@Composable
fun AttendanceTableView(
    session: AttendanceSession,
    entries: List<StaffAttendanceEntry>,
    onDaysChanged: (staffIndex: Int, newDays: Int) -> Unit,
    onDailyStatusChanged: ((staffIndex: Int, date: String, newStatus: String) -> Unit)? = null,
    onEditEmployee: ((StaffAttendanceEntry) -> Unit)? = null,
    onToggleHolidayDate: ((date: String) -> Unit)? = null,
    isEditLocked: Boolean = false,
    onLockedAttempt: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    var editingStaffDaysIndex by remember { mutableStateOf<Int?>(null) }
    var directDaysInput by remember { mutableStateOf("") }

    val colSrWidth = 46.dp
    val colNameWidth = 178.dp
    val colSubWidth = 65.dp
    val colDateWidth = 52.dp
    val colDaysWidth = 90.dp

    val dateCols = if (session.dateColumns.isNotEmpty()) session.dateColumns else listOf("26", "27", "28", "29", "30", "31", "01")
    val totalTableWidth = colSrWidth + colNameWidth + colSubWidth + (colDateWidth * dateCols.size) + colDaysWidth

    val subLabels = listOf("TIME IN", "SIGN", "TIME OUT", "SIGN")
    val subRowHeight = 22.dp
    val blockHeight = subRowHeight * 4 // 88.dp
    val totalRowsHeight = blockHeight * entries.size

    val borderColor = Color.Black
    val borderWidth = 1.dp
    val thickBorderWidth = 1.5.dp

    Surface(
        modifier = modifier.fillMaxSize(),
        color = Color.White,
        shape = RoundedCornerShape(4.dp),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScrollState)
                .horizontalScroll(horizontalScrollState)
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.width(totalTableWidth)
            ) {
                // Document Title Header Box matching p3.pdf
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(thickBorderWidth, borderColor)
                        .background(Color(0xFFF9F9F9))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = session.title.ifEmpty { "DAILY ATTENDANCE FOR THE MONTH OF ${session.monthYear.uppercase()}" },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.Black,
                        textAlign = TextAlign.Center
                    )
                }

                // Table Header Row with Dates and Days below Dates
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .border(thickBorderWidth, borderColor)
                        .background(Color(0xFFEEEEEE)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sr. No
                    Box(
                        modifier = Modifier
                            .width(colSrWidth)
                            .fillMaxHeight()
                            .border(borderWidth, borderColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Sr. No", fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.Black)
                    }

                    // Name
                    Box(
                        modifier = Modifier
                            .width(colNameWidth)
                            .fillMaxHeight()
                            .border(borderWidth, borderColor)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Name", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                    }

                    // Sub headers column
                    Box(
                        modifier = Modifier
                            .width(colSubWidth)
                            .fillMaxHeight()
                            .border(borderWidth, borderColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("", fontSize = 10.sp)
                    }

                    // Date columns with Day below Date
                    for (i in dateCols.indices) {
                        val date = dateCols[i]
                        val dayName = if (i < session.dayNames.size) session.dayNames[i] else ""
                        val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true) || date.equals("SUNDAY", ignoreCase = true)
                        val isHoliday = !isSunday && session.holidayDates.contains(date)
                        val isOffDay = isSunday || isHoliday

                        Box(
                            modifier = Modifier
                                .width(colDateWidth)
                                .fillMaxHeight()
                                .border(borderWidth, borderColor)
                                .background(if (isOffDay) Color(0xFFFFF0EA) else Color.Transparent)
                                .clickable {
                                    AppHaptics.performHaptic(context)
                                    if (isSunday) {
                                        Toast.makeText(
                                            context,
                                            "Sunday is already marked as weekly off",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        onToggleHolidayDate?.invoke(date)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = date,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.Black
                                )
                                if (dayName.isNotEmpty()) {
                                    Text(
                                        text = dayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        color = if (isOffDay) Color(0xFFC0392B) else Color.DarkGray
                                    )
                                }
                            }
                        }
                    }

                    // No. of Days Present
                    Box(
                        modifier = Modifier
                            .width(colDaysWidth)
                            .fillMaxHeight()
                            .border(borderWidth, borderColor)
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No. of Days\nPresent",
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                            lineHeight = 11.sp
                        )
                    }
                }

                // Employee Rows
                if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .border(borderWidth, borderColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No staff added. Add employees to populate the attendance form.", color = Color.Gray, fontSize = 12.sp)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(totalRowsHeight)
                    ) {
                        // 1. Sr. No Column
                        Column(modifier = Modifier.width(colSrWidth)) {
                            entries.forEachIndexed { index, _ ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(blockHeight)
                                        .border(borderWidth, borderColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = (index + 1).toString(),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                        }

                        // 2. Name & Designation Column
                        Column(modifier = Modifier.width(colNameWidth)) {
                            entries.forEachIndexed { _, entry ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(blockHeight)
                                        .border(borderWidth, borderColor)
                                        .clickable {
                                            AppHaptics.performHaptic(context)
                                            if (isEditLocked) {
                                                onLockedAttempt()
                                            } else {
                                                onEditEmployee?.invoke(entry)
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        EmployeeAvatar(
                                            employee = entry.employee,
                                            size = 28.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column(
                                            horizontalAlignment = Alignment.Start,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = entry.employee.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp,
                                                color = Color.Black,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = entry.employee.designation,
                                                fontSize = 9.sp,
                                                color = Color.DarkGray,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Sub-labels Column (TIME IN, SIGN, TIME OUT, SIGN)
                        Column(modifier = Modifier.width(colSubWidth)) {
                            entries.forEachIndexed { _, _ ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(blockHeight)
                                ) {
                                    for (label in subLabels) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(subRowHeight)
                                                .border(borderWidth, borderColor)
                                                .padding(start = 4.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = label,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 8.sp,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Date Columns with SINGLE UNBROKEN Sunday / Holiday Column
                        for (i in dateCols.indices) {
                            val date = dateCols[i]
                            val dayName = if (i < session.dayNames.size) session.dayNames[i] else ""
                            val isSunday = date == session.sundayDate || dayName.equals("SUN", ignoreCase = true) || date.equals("SUNDAY", ignoreCase = true)
                            val isHoliday = !isSunday && session.holidayDates.contains(date)
                            val anySundayMarked = entries.any { (it.dailyStatus[date] ?: "").isNotEmpty() }

                            if (isHoliday || (isSunday && !anySundayMarked)) {
                                val labelText = if (isHoliday) "HOLIDAY" else "SUNDAY"
                                // Single continuous off-day column spanning all rows (matching Sunday format)
                                Box(
                                    modifier = Modifier
                                        .width(colDateWidth)
                                        .fillMaxHeight()
                                        .background(Color(0xFFFFF7F0))
                                        .border(borderWidth, borderColor)
                                        .then(
                                            if (isHoliday && onToggleHolidayDate != null) {
                                                Modifier.clickable {
                                                    AppHaptics.performHaptic(context)
                                                    onToggleHolidayDate.invoke(date)
                                                }
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val paint = android.graphics.Paint().apply {
                                            color = android.graphics.Color.parseColor("#C0392B")
                                            textSize = if (entries.size <= 2) 28f else 38f
                                            isFakeBoldText = true
                                            isAntiAlias = true
                                            letterSpacing = 0.12f
                                            textAlign = android.graphics.Paint.Align.CENTER
                                        }
                                        val fontMetrics = paint.fontMetrics
                                        val vOffset = (fontMetrics.descent + fontMetrics.ascent) / 2f

                                        drawContext.canvas.nativeCanvas.save()
                                        drawContext.canvas.nativeCanvas.rotate(-90f, size.width / 2f, size.height / 2f)
                                        drawContext.canvas.nativeCanvas.drawText(labelText, size.width / 2f, size.height / 2f - vOffset, paint)
                                        drawContext.canvas.nativeCanvas.restore()
                                    }
                                }
                            } else {
                                // Date Column: full employee block for that date (P/A occupies the full cell)
                                Column(modifier = Modifier.width(colDateWidth)) {
                                    entries.forEachIndexed { staffIndex, entry ->
                                        val fullStatus = entry.dailyStatus[date] ?: ""
                                        val cleanStatus = fullStatus.split(":").firstOrNull() ?: fullStatus
                                        val cellBg = when (cleanStatus) {
                                            "P" -> Color(0xFFE8F5E9)
                                            "A" -> Color(0xFFFFEBEE)
                                            else -> if (isSunday) Color(0xFFFFF7F0) else Color.Transparent
                                        }
                                        val statusColor = when (cleanStatus) {
                                            "P" -> Color(0xFF2E7D32)
                                            "A" -> Color(0xFFC62828)
                                            else -> Color.Transparent
                                        }

                                        if (cleanStatus.isNotEmpty()) {
                                            // Full letter visible in full column / block for that employee!
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(blockHeight)
                                                    .background(cellBg)
                                                    .border(borderWidth, borderColor)
                                                    .clickable {
                                                        AppHaptics.performHaptic(context)
                                                        val next = when (cleanStatus) {
                                                            "P" -> "A"
                                                            "A" -> ""
                                                            else -> "P"
                                                        }
                                                        val finalNext = if (next.isNotBlank()) "$next:F" else ""
                                                        onDailyStatusChanged?.invoke(staffIndex, date, finalNext)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = cleanStatus,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 20.sp,
                                                    color = statusColor
                                                )
                                            }
                                        } else {
                                            // Empty status: show clean 4 sub-rows matching sub-labels (TIME IN, SIGN, TIME OUT, SIGN)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(blockHeight)
                                                    .background(cellBg)
                                                    .clickable {
                                                        AppHaptics.performHaptic(context)
                                                        onDailyStatusChanged?.invoke(staffIndex, date, "P:F")
                                                    }
                                            ) {
                                                repeat(4) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(subRowHeight)
                                                            .border(borderWidth, borderColor)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Days Present Column (clean display without +/- buttons)
                        Column(modifier = Modifier.width(colDaysWidth)) {
                            entries.forEachIndexed { index, entry ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(blockHeight)
                                        .background(Color(0xFFF9F9F9))
                                        .border(borderWidth, borderColor)
                                        .clickable {
                                            AppHaptics.performHaptic(context)
                                            if (isEditLocked) {
                                                onLockedAttempt()
                                            } else {
                                                editingStaffDaysIndex = index
                                                directDaysInput = entry.daysAttended.toString()
                                            }
                                        }
                                        .padding(horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%02d", entry.daysAttended),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Direct Attended Days Edit Dialog
    editingStaffDaysIndex?.let { idx ->
        if (idx in entries.indices) {
            val staff = entries[idx]
            AlertDialog(
                onDismissRequest = { editingStaffDaysIndex = null },
                title = { Text("Attended Days") },
                text = {
                    Column {
                        Text(
                            text = "${staff.employee.name} (${staff.employee.designation})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        OutlinedTextField(
                            value = directDaysInput,
                            onValueChange = { directDaysInput = it },
                            label = { Text("Days (0 to 7)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            val parsed = directDaysInput.toIntOrNull()
                            if (parsed != null) {
                                onDaysChanged(idx, parsed.coerceIn(0, 7))
                            }
                            editingStaffDaysIndex = null
                        }
                    ) {
                        Text("Save")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            editingStaffDaysIndex = null
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}
