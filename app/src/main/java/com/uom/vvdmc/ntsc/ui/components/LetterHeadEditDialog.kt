package com.uom.vvdmc.ntsc.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import com.uom.vvdmc.ntsc.data.model.LetterHeadConfig
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.LetterHeadPreferences

@Composable
fun LetterHeadEditDialog(
    currentConfig: LetterHeadConfig,
    onDismiss: () -> Unit,
    onSave: (LetterHeadConfig) -> Unit
) {
    val context = LocalContext.current

    var refNo by remember { mutableStateOf(currentConfig.referenceNo) }
    var outwardDate by remember { mutableStateOf(currentConfig.outwardDate) }
    var addressee by remember { mutableStateOf(currentConfig.addressee) }
    var subjectTemplate by remember { mutableStateOf(currentConfig.subjectTemplate) }
    var para1 by remember { mutableStateOf(currentConfig.paragraph1) }
    var para2 by remember { mutableStateOf(currentConfig.paragraph2Template) }
    var signatoryName by remember { mutableStateOf(currentConfig.signatoryName) }
    var signatoryDesig by remember { mutableStateOf(currentConfig.signatoryDesignation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Covering Letter Details",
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
                Text(
                    text = "You can customize the 2 paragraphs below 'महोदय' and letter details. Current week dates and total amounts are automatically substituted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = refNo,
                        onValueChange = { refNo = it },
                        label = { Text("Reference No.") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = outwardDate,
                        onValueChange = { outwardDate = it },
                        label = { Text("Date (Optional)") },
                        placeholder = { Text("e.g. 16/11/2026") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = addressee,
                    onValueChange = { addressee = it },
                    label = { Text("Addressee (प्रति)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )

                OutlinedTextField(
                    value = subjectTemplate,
                    onValueChange = { subjectTemplate = it },
                    label = { Text("Subject (विषय)") },
                    supportingText = { Text("Use {DATES_MARATHI} for dynamic week dates") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )

                OutlinedTextField(
                    value = para1,
                    onValueChange = { para1 = it },
                    label = { Text("Paragraph 1 (खालील कर्मचाऱ्यांची नेमणूक)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8
                )

                OutlinedTextField(
                    value = para2,
                    onValueChange = { para2 = it },
                    label = { Text("Paragraph 2 (वेतन व निधी अदा करणेबाबत)") },
                    supportingText = { Text("Placeholders: {START_DATE}, {END_DATE}, {TOTAL_AMOUNT}, {AMOUNT_IN_WORDS}") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = signatoryName,
                        onValueChange = { signatoryName = it },
                        label = { Text("Signatory Name") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = signatoryDesig,
                        onValueChange = { signatoryDesig = it },
                        label = { Text("Signatory Post") },
                        modifier = Modifier.weight(1f),
                        minLines = 2
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        val def = LetterHeadConfig()
                        refNo = def.referenceNo
                        outwardDate = def.outwardDate
                        addressee = def.addressee
                        subjectTemplate = def.subjectTemplate
                        para1 = def.paragraph1
                        para2 = def.paragraph2Template
                        signatoryName = def.signatoryName
                        signatoryDesig = def.signatoryDesignation
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reset to Original Official Text")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    AppHaptics.performHaptic(context)
                    val updated = LetterHeadConfig(
                        referenceNo = refNo.trim(),
                        outwardDate = outwardDate.trim(),
                        addressee = addressee.trim(),
                        subjectTemplate = subjectTemplate.trim(),
                        paragraph1 = para1.trim(),
                        paragraph2Template = para2.trim(),
                        signatoryName = signatoryName.trim(),
                        signatoryDesignation = signatoryDesig.trim()
                    )
                    LetterHeadPreferences.saveConfig(context, updated)
                    onSave(updated)
                }
            ) {
                Text("Save Changes")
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
