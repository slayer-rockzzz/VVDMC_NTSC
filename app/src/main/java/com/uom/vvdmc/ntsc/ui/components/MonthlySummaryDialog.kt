package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.IndianNumberToWordsHelper
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class SummaryFilterMode(val label: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

private data class MonthlyEmployeeSummary(
    val employee: Employee,
    val totalDays: Int,
    val paidAmount: Double,
    val pendingAmount: Double,
    val totalAmount: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlySummaryDialog(
    allSessions: List<AttendanceSession>,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>>,
    employees: List<Employee>,
    initialMonthYear: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current

    var filterMode by remember { mutableStateOf(SummaryFilterMode.MONTHLY) }

    val availableMonths = remember(allSessions) {
        allSessions.map { it.monthYear }.distinct().ifEmpty { listOf(initialMonthYear) }
    }
    var selectedMonth by remember(availableMonths) {
        mutableStateOf(
            if (initialMonthYear in availableMonths) initialMonthYear else availableMonths.first()
        )
    }
    var monthDropdownExpanded by remember { mutableStateOf(false) }

    val availableYears = remember(allSessions, initialMonthYear) {
        IndianTimeHelper.getAvailableYears(allSessions).ifEmpty {
            listOf((IndianTimeHelper.extractYearFromMonthYear(initialMonthYear) ?: 2026).toString())
        }
    }
    var selectedYear by remember(availableYears) {
        val initYr = IndianTimeHelper.extractYearFromMonthYear(initialMonthYear)?.toString()
        mutableStateOf(
            if (initYr != null && initYr in availableYears) initYr else availableYears.first()
        )
    }
    var yearDropdownExpanded by remember { mutableStateOf(false) }

    val isYearly = filterMode == SummaryFilterMode.YEARLY
    val activePeriodLabel = if (isYearly) selectedYear else selectedMonth

    val periodSessions = remember(allSessions, filterMode, selectedMonth, selectedYear) {
        if (filterMode == SummaryFilterMode.YEARLY) {
            allSessions.filter { IndianTimeHelper.getSessionYear(it).toString() == selectedYear }
        } else {
            allSessions.filter { it.monthYear == selectedMonth }
        }
    }

    val relevantEmployees = remember(periodSessions, allSessionEntries, employees) {
        if (periodSessions.isEmpty()) {
            employees.filter { it.isActive }
        } else {
            employees.filter { emp ->
                periodSessions.any { sess ->
                    (allSessionEntries[sess.id] ?: emptyList()).any { it.employee.id == emp.id }
                }
            }
        }
    }

    val summaries = remember(periodSessions, allSessionEntries, relevantEmployees) {
        relevantEmployees.map { emp ->
            var totalDays = 0
            var paidAmt = 0.0
            var pendingAmt = 0.0
            for (sess in periodSessions) {
                val entry = (allSessionEntries[sess.id] ?: emptyList()).firstOrNull { it.employee.id == emp.id }
                val d = entry?.daysAttended ?: 0
                totalDays += d
                val amt = d * sess.effectiveRateFor(emp)
                if (sess.isPaid) paidAmt += amt else pendingAmt += amt
            }
            MonthlyEmployeeSummary(
                employee = emp,
                totalDays = totalDays,
                paidAmount = paidAmt,
                pendingAmount = pendingAmt,
                totalAmount = paidAmt + pendingAmt
            )
        }
    }

    val totalWeeks = periodSessions.size
    val paidWeeks = periodSessions.count { it.isPaid }
    val unpaidWeeks = totalWeeks - paidWeeks
    val grandTotalDays = summaries.sumOf { it.totalDays }
    val grandTotalPaid = summaries.sumOf { it.paidAmount }
    val grandTotalPending = summaries.sumOf { it.pendingAmount }
    val grandTotalAmount = summaries.sumOf { it.totalAmount }

    val paidBg = if (isDark) Color(0xFF143320) else Color(0xFFE8F5E9)
    val paidFg = if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
    val pendingBg = if (isDark) Color(0xFF3E2723) else Color(0xFFFFF3E0)
    val pendingFg = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = if (isYearly) "Yearly Consolidated Report" else "Monthly Consolidated Report",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.5.sp
                                )
                                Text(
                                    text = "$activePeriodLabel • $totalWeeks Week${if (totalWeeks == 1) "" else "s"}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Monthly / Yearly Filter Toggle + Selector
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SummaryFilterMode.entries.forEach { mode ->
                                    FilterChip(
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

                            if (!isYearly) {
                                ExposedDropdownMenuBox(
                                    expanded = monthDropdownExpanded,
                                    onExpandedChange = { monthDropdownExpanded = !monthDropdownExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = selectedMonth,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Select Month") },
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
                                        availableMonths.forEach { m ->
                                            DropdownMenuItem(
                                                text = { Text(m, fontWeight = FontWeight.SemiBold) },
                                                onClick = {
                                                    AppHaptics.performHaptic(context)
                                                    selectedMonth = m
                                                    monthDropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                ExposedDropdownMenuBox(
                                    expanded = yearDropdownExpanded,
                                    onExpandedChange = { yearDropdownExpanded = !yearDropdownExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = selectedYear,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Select Year") },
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
                                        availableYears.forEach { yr ->
                                            DropdownMenuItem(
                                                text = { Text(yr, fontWeight = FontWeight.SemiBold) },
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

                    // Overview Card
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = if (isYearly) "YEARLY TOTAL PAYABLE ($selectedYear)" else "MONTHLY TOTAL PAYABLE",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                        Text(
                                            text = String.format(Locale.US, "₹ %,.0f", grandTotalAmount),
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "$grandTotalDays Duty Days",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = IndianNumberToWordsHelper.convertToWords(grandTotalAmount),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                )

                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = paidBg,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("Paid ($paidWeeks wk)", fontSize = 11.sp, color = paidFg, fontWeight = FontWeight.Bold)
                                            Text(
                                                String.format(Locale.US, "₹ %,.0f", grandTotalPaid),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = paidFg
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = pendingBg,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text("Pending ($unpaidWeeks wk)", fontSize = 11.sp, color = pendingFg, fontWeight = FontWeight.Bold)
                                            Text(
                                                String.format(Locale.US, "₹ %,.0f", grandTotalPending),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = pendingFg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Export Actions Row
                    item {
                        val scopeName = if (isYearly) "Yearly" else "Monthly"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    coroutineScope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            PdfGenerator.generateMonthlySummaryPdf(
                                                context, activePeriodLabel, periodSessions, allSessionEntries, employees, isYearly = isYearly
                                            )
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SETTINGS_EXPORT,
                                            action = "$scopeName Report PDF Previewed",
                                            details = "$activePeriodLabel ($totalWeeks weeks, $grandTotalDays days, ₹${grandTotalAmount.toInt()})"
                                        )
                                        PdfGenerator.openPdfInExternalViewer(context, file)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.RemoveRedEye, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    coroutineScope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            PdfGenerator.generateMonthlySummaryPdf(
                                                context, activePeriodLabel, periodSessions, allSessionEntries, employees, isYearly = isYearly
                                            )
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SETTINGS_EXPORT,
                                            action = "$scopeName Report PDF Shared",
                                            details = "$activePeriodLabel ($totalWeeks weeks, $grandTotalDays days, ₹${grandTotalAmount.toInt()})"
                                        )
                                        PdfGenerator.sharePdf(context, file)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    coroutineScope.launch {
                                        val csv = withContext(Dispatchers.IO) {
                                            CsvAndBackupHelper.exportMonthlySummaryCsv(
                                                context, activePeriodLabel, periodSessions, allSessionEntries, employees, isYearly = isYearly
                                            )
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SETTINGS_EXPORT,
                                            action = "$scopeName Report CSV Exported",
                                            details = "$activePeriodLabel ($totalWeeks weeks, ${relevantEmployees.size} staff)"
                                        )
                                        PdfGenerator.sharePdf(context, csv)
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Per-Employee Breakdown
                    itemsIndexed(
                        items = summaries,
                        key = { _, item -> item.employee.id }
                    ) { index, item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${item.employee.name}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (item.employee.isActive) item.employee.designation else "${item.employee.designation} • Former",
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = String.format(Locale.US, "₹ %,.0f", item.totalAmount),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Days: ${item.totalDays}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Paid: ₹${item.paidAmount.toInt()}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = paidFg
                                    )
                                    Text(
                                        text = "Pending: ₹${item.pendingAmount.toInt()}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pendingFg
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
