package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.CollegeProfile
import com.uom.vvdmc.ntsc.util.CollegeProfileManager

@Composable
fun CollegeProfileDialog(
    onDismiss: () -> Unit,
    onSaved: (CollegeProfile) -> Unit
) {
    val context = LocalContext.current
    val currentProfile = remember { CollegeProfileManager.getProfile(context) }

    var collegeName by remember { mutableStateOf(currentProfile.collegeName) }
    var collegeCode by remember { mutableStateOf(currentProfile.collegeCode) }
    var department by remember { mutableStateOf(currentProfile.department) }
    var preparedBy by remember { mutableStateOf(currentProfile.preparedByTitle) }
    var verifiedBy by remember { mutableStateOf(currentProfile.verifiedByTitle) }
    var approvedBy by remember { mutableStateOf(currentProfile.approvedByTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("College & Institute Profile", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Appears on printed bills, PDF vouchers & signatures",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = collegeName,
                    onValueChange = { collegeName = it },
                    label = { Text("College / Institute Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = collegeCode,
                    onValueChange = { collegeCode = it },
                    label = { Text("College / Centre Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("Department / Section") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = preparedBy,
                    onValueChange = { preparedBy = it },
                    label = { Text("Prepared By (Designation)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = verifiedBy,
                    onValueChange = { verifiedBy = it },
                    label = { Text("Verified By (e.g. Superintendent)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = approvedBy,
                    onValueChange = { approvedBy = it },
                    label = { Text("Approved By (e.g. Principal)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = CollegeProfile(
                        collegeName = collegeName.trim().ifEmpty { "Vijayalakshmi Vishwanath Dalvie College" },
                        collegeCode = collegeCode.trim().ifEmpty { "CENTRE CODE: 0123" },
                        department = department.trim().ifEmpty { "NON-TEACHING SECTION" },
                        preparedByTitle = preparedBy.trim().ifEmpty { "Jr. Ty. Clerk" },
                        verifiedByTitle = verifiedBy.trim().ifEmpty { "Superintendent" },
                        approvedByTitle = approvedBy.trim().ifEmpty { "Principal" }
                    )
                    CollegeProfileManager.saveProfile(context, updated)
                    onSaved(updated)
                }
            ) {
                Text("Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
