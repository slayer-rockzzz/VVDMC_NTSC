package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.components.EmployeeAvatar
import com.uom.vvdmc.ntsc.ui.components.EmployeeDialog
import com.uom.vvdmc.ntsc.ui.components.SensitiveActionAuthDialog
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeListScreen(
    employees: List<Employee>,
    allSessions: List<AttendanceSession> = emptyList(),
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>> = emptyMap(),
    onAddEmployee: (Employee) -> Unit,
    onAddMultipleEmployees: (List<Employee>) -> Unit = {},
    onUpdateEmployee: (Employee) -> Unit,
    onDeleteEmployee: (Long) -> Unit,
    onReorderEmployees: (List<Employee>) -> Unit = {},
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedDesignation by remember { mutableStateOf("All") }
    var statusFilter by remember { mutableStateOf("All") } // "All", "Active", "Former"
    var showAddDialog by remember { mutableStateOf(false) }
    var employeeToEdit by remember { mutableStateOf<Employee?>(null) }
    var employeeToDelete by remember { mutableStateOf<Employee?>(null) }
    var employeeForStats by remember { mutableStateOf<Employee?>(null) }
    var pendingCsvAnalysis by remember { mutableStateOf<CsvAndBackupHelper.CsvImportAnalysis?>(null) }

    // Launcher for importing CSV
    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val imported = CsvAndBackupHelper.parseStaffFromCsv(context, uri)
            if (imported.isNotEmpty()) {
                pendingCsvAnalysis = CsvAndBackupHelper.analyzeStaffCsvImport(imported, employees)
            } else {
                Toast.makeText(context, "No valid staff records found in CSV", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val uniqueDesignations = remember(employees) {
        val list = mutableListOf("All")
        list.addAll(employees.map { it.designation }.distinct().sorted())
        list
    }

    var currentList by remember(employees) { mutableStateOf(employees) }

    val filteredEmployees = currentList.filter { emp ->
        val matchesQuery = emp.name.contains(searchQuery, ignoreCase = true) ||
            emp.marathiName.contains(searchQuery, ignoreCase = true) ||
            emp.designation.contains(searchQuery, ignoreCase = true) ||
            emp.bankAccountNo.contains(searchQuery, ignoreCase = true) ||
            emp.ifscCode.contains(searchQuery, ignoreCase = true)

        val matchesDesig = selectedDesignation == "All" || emp.designation.equals(selectedDesignation, ignoreCase = true)
        val matchesStatus = when (statusFilter) {
            "Active" -> emp.isActive
            "Former" -> !emp.isActive
            else -> true
        }

        matchesQuery && matchesDesig && matchesStatus
    }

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
                        Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                    }
                },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Staff Management",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${employees.size} Staff Members",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                },
                actions = {
                    // Export CSV
                    IconButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            if (employees.isEmpty()) {
                                Toast.makeText(context, "No staff to export", Toast.LENGTH_SHORT).show()
                                return@IconButton
                            }
                            val file = CsvAndBackupHelper.exportStaffToCsv(context, employees)
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Staff Directory CSV Exported",
                                details = "Exported ${employees.size} staff records to CSV"
                            )
                            PdfGenerator.sharePdf(context, file)
                        }
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = "Export Staff CSV")
                    }

                    // Import CSV
                    IconButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            csvImportLauncher.launch("*/*")
                        }
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "Import Staff from CSV")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    AppHaptics.performHaptic(context)
                    showAddDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Employee")
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isDark = LocalIsDarkTheme.current
            // Sleek, compact 1-line Search Bar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isDark) Color(0xFF1E293B) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .height(40.dp)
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
                                "Search staff name, designation, A/C or IFSC...",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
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

            val formerCount = remember(employees) { employees.count { !it.isActive } }
            // Status + Designation Filter Chips
            if (uniqueDesignations.size > 2 || formerCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (formerCount > 0) {
                        listOf(
                            "All" to "All (${employees.size})",
                            "Active" to "Active (${employees.size - formerCount})",
                            "Former" to "Former ($formerCount)"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    statusFilter = key
                                },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    if (uniqueDesignations.size > 2) {
                        for (desig in uniqueDesignations) {
                            if (formerCount > 0 && desig == "All") continue
                            FilterChip(
                                selected = selectedDesignation == desig,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedDesignation = if (selectedDesignation == desig && formerCount > 0) "All" else desig
                                },
                                label = { Text(desig, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            val canReorder = searchQuery.isBlank() && selectedDesignation == "All" && statusFilter == "All"

            // Employee List
            if (filteredEmployees.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (searchQuery.isEmpty()) "No non-teaching staff added yet" else "No matching staff found",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap the + button below to add staff members or import from CSV",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = filteredEmployees,
                        key = { _, emp -> emp.id },
                        contentType = { _, _ -> "employeeCard" }
                    ) { index, emp ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clickable {
                                    AppHaptics.performHaptic(context)
                                    employeeForStats = emp
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) {
                                    Color(0xFF1E293B)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = if (isDark) {
                                BorderStroke(1.dp, Color(0xFF334155))
                            } else {
                                BorderStroke(1.dp, Color(0xFFCBD5E1))
                            },
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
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
                                        // Category Accent Strip
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(36.dp)
                                                .background(
                                                    color = when (index % 4) {
                                                        0 -> Color(0xFF0288D1)
                                                        1 -> Color(0xFFEF6C00)
                                                        2 -> Color(0xFF2E7D32)
                                                        else -> Color(0xFF7B1FA2)
                                                    },
                                                    shape = RoundedCornerShape(2.dp)
                                                )
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))

                                        EmployeeAvatar(employee = emp, size = 42.dp)
                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = emp.name,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (!emp.isActive) {
                                                    Surface(
                                                        color = Color(0xFFF59E0B).copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "FORMER",
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFFB45309),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (emp.marathiName.isNotBlank() && emp.marathiName != emp.name) {
                                                Text(
                                                    text = emp.marathiName,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = emp.designation,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Action buttons: Reorder (Up/Down) + Vertical Edit & Delete
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (canReorder) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        if (index > 0) {
                                                            AppHaptics.performHaptic(context)
                                                            val reordered = currentList.toMutableList()
                                                            Collections.swap(reordered, index, index - 1)
                                                            val normalized = reordered.mapIndexed { i, item ->
                                                                item.copy(displayOrder = i + 1)
                                                            }
                                                            currentList = normalized
                                                            onReorderEmployees(normalized)
                                                        }
                                                    },
                                                    enabled = index > 0,
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowUp,
                                                        contentDescription = "Move Up",
                                                        tint = if (index > 0) {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (index < currentList.lastIndex) {
                                                            AppHaptics.performHaptic(context)
                                                            val reordered = currentList.toMutableList()
                                                            Collections.swap(reordered, index, index + 1)
                                                            val normalized = reordered.mapIndexed { i, item ->
                                                                item.copy(displayOrder = i + 1)
                                                            }
                                                            currentList = normalized
                                                            onReorderEmployees(normalized)
                                                        }
                                                    },
                                                    enabled = index < currentList.lastIndex,
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Move Down",
                                                        tint = if (index < currentList.lastIndex) {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    AppHaptics.performHaptic(context)
                                                    employeeToEdit = emp
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    AppHaptics.performHaptic(context)
                                                    employeeToDelete = emp
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Bank details row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Bank A/C No.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = emp.bankAccountNo.ifEmpty { "N/A" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "IFSC Code",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = emp.ifscCode.ifEmpty { "N/A" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Per Day Rate",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "₹ ${emp.perDayRate.toInt()}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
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

    // Add Employee Dialog
    if (showAddDialog) {
        EmployeeDialog(
            onDismiss = { showAddDialog = false },
            onSave = { newEmp ->
                onAddEmployee(newEmp)
                showAddDialog = false
            }
        )
    }

    // Edit Employee Dialog
    employeeToEdit?.let { emp ->
        EmployeeDialog(
            employee = emp,
            onDismiss = { employeeToEdit = null },
            onSave = { updatedEmp ->
                onUpdateEmployee(updatedEmp)
                employeeToEdit = null
            }
        )
    }

    // Delete Confirmation Dialog
    employeeToDelete?.let { emp ->
        SensitiveActionAuthDialog(
            title = "Delete Staff Member?",
            description = "Are you sure you want to delete ${emp.name}? This will permanently remove them and all their attendance history from the system.",
            confirmButtonText = "Delete Staff Member",
            onAuthenticated = {
                onDeleteEmployee(emp.id)
                employeeToDelete = null
            },
            onDismiss = { employeeToDelete = null }
        )
    }

    // CSV Import Preview & Duplicate Check Dialog
    pendingCsvAnalysis?.let { analysis ->
        AlertDialog(
            onDismissRequest = { pendingCsvAnalysis = null },
            title = { Text("CSV Import Preview", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Found ${analysis.totalRows} rows in CSV:",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "• ${analysis.newEmployees.size} new staff member(s)\n• ${analysis.duplicates.size} matching existing staff (by name or bank A/C)",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (analysis.duplicates.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "Duplicates found: " + analysis.duplicates.take(4).joinToString(", ") { it.second.cleanName } +
                                if (analysis.duplicates.size > 4) " +${analysis.duplicates.size - 4} more" else "",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                    if (analysis.newEmployees.isNotEmpty()) {
                        Button(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                onAddMultipleEmployees(analysis.newEmployees)
                                Toast.makeText(
                                    context,
                                    "Added ${analysis.newEmployees.size} new staff (skipped ${analysis.duplicates.size} duplicates)",
                                    Toast.LENGTH_SHORT
                                ).show()
                                pendingCsvAnalysis = null
                            }
                        ) {
                            Text("Import New Only (${analysis.newEmployees.size})")
                        }
                    }
                    if (analysis.duplicates.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                analysis.duplicates.forEach { (incoming, existing) ->
                                    onUpdateEmployee(
                                        existing.copy(
                                            name = incoming.name,
                                            designation = incoming.designation.ifBlank { existing.designation },
                                            bankAccountNo = incoming.bankAccountNo.ifBlank { existing.bankAccountNo },
                                            ifscCode = incoming.ifscCode.ifBlank { existing.ifscCode },
                                            perDayRate = incoming.perDayRate,
                                            gender = incoming.gender.ifBlank { existing.gender },
                                            customMarathiName = incoming.customMarathiName.ifBlank { existing.customMarathiName }
                                        )
                                    )
                                }
                                if (analysis.newEmployees.isNotEmpty()) {
                                    onAddMultipleEmployees(analysis.newEmployees)
                                }
                                Toast.makeText(
                                    context,
                                    "Updated ${analysis.duplicates.size} & added ${analysis.newEmployees.size} staff",
                                    Toast.LENGTH_SHORT
                                ).show()
                                pendingCsvAnalysis = null
                            }
                        ) {
                            Text("Update Existing & Add New")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCsvAnalysis = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Staff Quick Stats Dialog
    employeeForStats?.let { emp ->
        val empMonths = remember(allSessions) { allSessions.map { it.monthYear }.distinct() }
        val empYears = remember(allSessions) { IndianTimeHelper.getAvailableYears(allSessions) }
        var statsFilterMode by remember(emp.id) { mutableStateOf("All") } // "All", "Yearly", "Monthly"
        var selectedStatsMonth by remember(emp.id, empMonths) { mutableStateOf(empMonths.firstOrNull() ?: "") }
        var selectedStatsYear by remember(emp.id, empYears) { mutableStateOf(empYears.firstOrNull() ?: "") }
        var statsMonthDropdownExpanded by remember(emp.id) { mutableStateOf(false) }
        var statsYearDropdownExpanded by remember(emp.id) { mutableStateOf(false) }

        val statsSessions = remember(allSessions, statsFilterMode, selectedStatsMonth, selectedStatsYear) {
            when (statsFilterMode) {
                "Yearly" -> if (selectedStatsYear.isBlank()) allSessions else allSessions.filter {
                    IndianTimeHelper.getSessionYear(it).toString() == selectedStatsYear
                }
                "Monthly" -> if (selectedStatsMonth.isBlank()) allSessions else allSessions.filter {
                    it.monthYear == selectedStatsMonth
                }
                else -> allSessions
            }
        }
        val statsScopeLabel = when (statsFilterMode) {
            "Yearly" -> "Year ${selectedStatsYear.ifBlank { "All" }}"
            "Monthly" -> selectedStatsMonth.ifBlank { "All Months" }
            else -> "All Recorded Weeks"
        }

        var totalDays = 0
        var totalEarned = 0L
        var paidEarned = 0L
        var pendingEarned = 0L
        var weeksParticipated = 0
        var appealsCount = 0

        for (sess in statsSessions) {
            val matchEntry = allSessionEntries[sess.id]?.firstOrNull { it.employee.id == emp.id }
            if (matchEntry != null) {
                weeksParticipated++
                totalDays += matchEntry.daysAttended
                val amt = (matchEntry.daysAttended * sess.effectiveRateFor(emp)).toLong()
                totalEarned += amt
                if (sess.isPaid) paidEarned += amt else pendingEarned += amt
                val note = matchEntry.dailyStatus[StaffAttendanceEntry.APPEAL_NOTE_KEY]
                    ?: matchEntry.dailyStatus["__APPEAL_NOTE__"]
                if (!note.isNullOrBlank()) appealsCount++
            }
        }

        AlertDialog(
            onDismissRequest = { employeeForStats = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EmployeeAvatar(employee = emp, size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(emp.name, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                        Text(emp.designation, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Yearly", "Monthly").forEach { mode ->
                            FilterChip(
                                selected = statsFilterMode == mode,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    statsFilterMode = mode
                                },
                                label = { Text(mode, fontSize = 11.5.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (statsFilterMode == "Yearly" && empYears.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = statsYearDropdownExpanded,
                            onExpandedChange = { statsYearDropdownExpanded = !statsYearDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedStatsYear,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Year") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statsYearDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = statsYearDropdownExpanded,
                                onDismissRequest = { statsYearDropdownExpanded = false }
                            ) {
                                empYears.forEach { yr ->
                                    DropdownMenuItem(
                                        text = { Text(yr, fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            selectedStatsYear = yr
                                            statsYearDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    } else if (statsFilterMode == "Monthly" && empMonths.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = statsMonthDropdownExpanded,
                            onExpandedChange = { statsMonthDropdownExpanded = !statsMonthDropdownExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedStatsMonth,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Month") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statsMonthDropdownExpanded) },
                                modifier = Modifier
                                    .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = statsMonthDropdownExpanded,
                                onDismissRequest = { statsMonthDropdownExpanded = false }
                            ) {
                                empMonths.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m, fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            AppHaptics.performHaptic(context)
                                            selectedStatsMonth = m
                                            statsMonthDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("$statsScopeLabel ($weeksParticipated weeks)", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text("Total Days Attended: $totalDays days", fontSize = 13.sp)
                            Text("Total Remuneration: ₹ $totalEarned", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Paid", fontSize = 11.sp, color = Color(0xFF047857), fontWeight = FontWeight.Bold)
                                Text("₹ $paidEarned", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("Pending", fontSize = 11.sp, color = Color(0xFFB45309), fontWeight = FontWeight.Bold)
                                Text("₹ $pendingEarned", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    Text(
                        text = "Open Payment Appeals: $appealsCount  •  PIN: ${if (emp.password.isBlank()) "Default (1234)" else "Custom Set"}",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                coroutineScope.launch {
                                    val pdf = withContext(Dispatchers.IO) {
                                        PdfGenerator.generateStaffStatementPdf(
                                            context = context,
                                            employee = emp,
                                            sessions = statsSessions,
                                            allSessionEntries = allSessionEntries,
                                            scopeLabel = statsScopeLabel
                                        )
                                    }
                                    ActivityLogger.log(
                                        context = context,
                                        category = LogCategory.SETTINGS_EXPORT,
                                        action = "Staff Statement PDF Viewed",
                                        details = "Opened $statsScopeLabel statement for ${emp.name}",
                                        targetEmployee = emp
                                    )
                                    PdfGenerator.openPdfInExternalViewer(context, pdf)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Statement PDF", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                coroutineScope.launch {
                                    val pdf = withContext(Dispatchers.IO) {
                                        PdfGenerator.generateStaffStatementPdf(
                                            context = context,
                                            employee = emp,
                                            sessions = statsSessions,
                                            allSessionEntries = allSessionEntries,
                                            scopeLabel = statsScopeLabel
                                        )
                                    }
                                    ActivityLogger.log(
                                        context = context,
                                        category = LogCategory.SETTINGS_EXPORT,
                                        action = "Staff Statement PDF Shared",
                                        details = "Shared $statsScopeLabel statement for ${emp.name}",
                                        targetEmployee = emp
                                    )
                                    PdfGenerator.sharePdf(context, pdf)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share PDF", fontSize = 11.5.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        employeeForStats = null
                        employeeToEdit = emp
                    }
                ) {
                    Text("Edit Staff")
                }
            },
            dismissButton = {
                TextButton(onClick = { employeeForStats = null }) {
                    Text("Close")
                }
            }
        )
    }
}
