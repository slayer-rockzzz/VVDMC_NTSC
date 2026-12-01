package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.PinSecurityHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDialog(
    employee: Employee? = null,
    onDismiss: () -> Unit,
    onSave: (Employee) -> Unit
) {
    val context = LocalContext.current
    val isEdit = employee != null
    val hasExistingHashedPin = remember(employee) {
        PinSecurityHelper.isHashed(employee?.password.orEmpty())
    }
    var name by remember { mutableStateOf(employee?.name ?: "") }
    var marathiName by remember { mutableStateOf(employee?.customMarathiName?.ifBlank { employee.marathiName } ?: "") }
    var designation by remember { mutableStateOf(employee?.designation ?: "") }
    var gender by remember { mutableStateOf(employee?.gender ?: "") }
    var bankAccountNo by remember { mutableStateOf(employee?.bankAccountNo ?: "") }
    var ifscCode by remember { mutableStateOf(employee?.ifscCode ?: "") }
    var perDayRateStr by remember { mutableStateOf(employee?.perDayRate?.toInt()?.toString() ?: "600") }
    var isActive by remember { mutableStateOf(employee?.isActive ?: true) }
    var password by remember {
        mutableStateOf(
            if (hasExistingHashedPin) ""
            else employee?.password.orEmpty().ifBlank { if (isEdit) "" else "1234" }
        )
    }

    var nameError by remember { mutableStateOf(false) }

    val commonDesignations = listOf(
        "Jr. Ty. Clerk",
        "IT - Lab Assistant",
        "IT Lab - Assistant",
        "Shipai-Cum-Hamal",
        "Librarian",
        "Lab Attendant",
        "Peon"
    )

    val bankAccWarning = PinSecurityHelper.getBankAccountWarning(bankAccountNo)
    val ifscWarning = PinSecurityHelper.getIfscWarning(ifscCode)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Employee Details" else "Add New Employee",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        val prevName = name
                        name = it
                        nameError = it.isBlank()
                        if (marathiName.isBlank() || marathiName == Employee.defaultMarathiNameFor(prevName)) {
                            val suggested = Employee.defaultMarathiNameFor(it)
                            if (suggested != it) {
                                marathiName = suggested
                            }
                        }
                    },
                    label = { Text("Employee Name (English) *") },
                    placeholder = { Text("e.g. Mr. Prasad R. Dhure") },
                    isError = nameError,
                    supportingText = if (nameError) { { Text("Name is required") } } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = marathiName,
                    onValueChange = { marathiName = it },
                    label = { Text("Marathi Name (कर्मचाऱ्यांचे नाव - मराठी)") },
                    placeholder = { Text("उदा. श्री.प्रसाद रमेश धुरे") },
                    supportingText = { Text("Used for Letter Head section & correspondence") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Designation") },
                    placeholder = { Text("e.g. Jr. Ty. Clerk") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Designation Chips (Horizontally Scrollable so IT - Lab Assistant is completely visible)
                Column {
                    Text(
                        text = "Quick suggestions (scroll & tap to select):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        commonDesignations.forEach { desig ->
                            FilterChip(
                                selected = designation == desig,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    designation = desig
                                },
                                label = { Text(desig, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                }

                // Gender Selection (Male / Female / Auto)
                Column {
                    Text(
                        text = "Gender:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("" to "Auto", "Male" to "Male", "Female" to "Female").forEach { (valKey, label) ->
                            FilterChip(
                                selected = gender == valKey,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    gender = valKey
                                },
                                label = { Text(label, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = bankAccountNo,
                    onValueChange = { bankAccountNo = it.filter { c -> c.isDigit() } },
                    label = { Text("Bank Account Number") },
                    placeholder = { Text("e.g. 10234567890") },
                    isError = bankAccWarning != null,
                    supportingText = bankAccWarning?.let { w -> { Text(w) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = ifscCode,
                    onValueChange = { ifscCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(11) },
                    label = { Text("IFSC Code") },
                    placeholder = { Text("e.g. SBIN0000300") },
                    isError = ifscWarning != null,
                    supportingText = ifscWarning?.let { w -> { Text(w) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = perDayRateStr,
                    onValueChange = { perDayRateStr = it },
                    label = { Text("Per Day Rate (₹)") },
                    placeholder = { Text("Default 600") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    supportingText = { Text("Standard rate is ₹600. You can also override daily rate per week in Staff Bill.") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Employment Status (Active Staff vs Former / Left Staff for historical records)
                Column {
                    Text(
                        text = "Employment Status:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = isActive,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                isActive = true
                            },
                            label = { Text("Active Staff", style = MaterialTheme.typography.bodySmall) }
                        )
                        FilterChip(
                            selected = !isActive,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                isActive = false
                            },
                            label = { Text("Former / Left Staff", style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                    if (!isActive) {
                        Text(
                            text = "Former staff remain in old weeks & historical bills for validation, stay hidden from login, and won't be added to new weeks.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { input ->
                        password = input.filter { it.isDigit() }.take(4)
                    },
                    label = { Text(if (hasExistingHashedPin) "Reset 4-Digit PIN (Optional)" else "Employee 4-Digit Login PIN") },
                    placeholder = {
                        Text(if (hasExistingHashedPin) "PIN set — enter 4 digits to change" else "Default 1234")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    supportingText = {
                        Text(
                            if (hasExistingHashedPin) "Leave blank to keep existing PIN, or enter 4 digits to reset"
                            else "4-digit numerical PIN used for employee login"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (employee != null) {
                    OutlinedButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            if (name.isBlank()) {
                                nameError = true
                                return@OutlinedButton
                            }
                            if (password.isNotEmpty() && password.length < 4) {
                                Toast.makeText(context, "Employee PIN must be 4 digits", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            if (password.length == 4) {
                                val rate = perDayRateStr.toDoubleOrNull() ?: 600.0
                                val updated = Employee(
                                    id = employee.id,
                                    name = name.trim(),
                                    designation = designation.trim().ifEmpty { "Staff" },
                                    gender = gender,
                                    bankAccountNo = bankAccountNo.trim(),
                                    ifscCode = ifscCode.trim().uppercase(),
                                    perDayRate = rate,
                                    displayOrder = employee.displayOrder,
                                    customMarathiName = marathiName.trim(),
                                    password = PinSecurityHelper.sha256Pin(password),
                                    profilePhotoBase64 = employee.profilePhotoBase64,
                                    isActive = isActive
                                )
                                FirebaseSyncManager.revokeEmployeeSessions(employee.id)
                                ActivityLogger.log(
                                    context = context,
                                    category = LogCategory.AUTH_SECURITY,
                                    action = "Staff Signed Out on All Devices",
                                    details = "Admin updated PIN and logged out ${employee.name} from all devices",
                                    targetEmployee = updated
                                )
                                Toast.makeText(
                                    context,
                                    "PIN updated & ${employee.cleanName} signed out on all devices!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onSave(updated)
                            } else {
                                FirebaseSyncManager.revokeEmployeeSessions(employee.id)
                                ActivityLogger.log(
                                    context = context,
                                    category = LogCategory.AUTH_SECURITY,
                                    action = "Staff Signed Out on All Devices",
                                    details = "Admin signed out ${employee.name} from all devices",
                                    targetEmployee = employee
                                )
                                Toast.makeText(
                                    context,
                                    "${employee.cleanName} signed out on all devices!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (password.length == 4) "Save PIN & Log Out Staff All Devices" else "Log Out Staff from All Devices",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    AppHaptics.performHaptic(context)
                    if (name.isBlank()) {
                        nameError = true
                        return@Button
                    }
                    if (password.isNotEmpty() && password.length < 4) {
                        Toast.makeText(context, "Employee PIN must be 4 digits", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val rate = perDayRateStr.toDoubleOrNull() ?: 600.0
                    val resolvedPassword = when {
                        password.length == 4 -> PinSecurityHelper.sha256Pin(password)
                        hasExistingHashedPin -> employee?.password.orEmpty()
                        !employee?.password.isNullOrBlank() -> PinSecurityHelper.ensureHashedOrEmpty(employee.password)
                        else -> PinSecurityHelper.sha256Pin("1234")
                    }
                    val updated = Employee(
                        id = employee?.id ?: 0,
                        name = name.trim(),
                        designation = designation.trim().ifEmpty { "Staff" },
                        gender = gender,
                        bankAccountNo = bankAccountNo.trim(),
                        ifscCode = ifscCode.trim().uppercase(),
                        perDayRate = rate,
                        displayOrder = employee?.displayOrder ?: 0,
                        customMarathiName = marathiName.trim(),
                        password = resolvedPassword,
                        profilePhotoBase64 = employee?.profilePhotoBase64 ?: "",
                        isActive = isActive
                    )
                    onSave(updated)
                }
            ) {
                Text(if (isEdit) "Update" else "Add Employee")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    AppHaptics.performHaptic(context)
                    onDismiss()
                }
            ) {
                Text("Cancel")
            }
        }
    )
}
