package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.R
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.components.LetterHeadEditDialog
import com.uom.vvdmc.ntsc.ui.components.SessionManagerDialog
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import com.uom.vvdmc.ntsc.util.LetterHeadPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterHeadScreen(
    session: AttendanceSession,
    sessions: List<AttendanceSession> = emptyList(),
    entries: List<StaffAttendanceEntry>,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>> = emptyMap(),
    onSelectSession: (AttendanceSession) -> Unit = {},
    onCreateNewSession: (AttendanceSession) -> Unit = {},
    onDeleteSession: (Long) -> Unit = {},
    onUpdateEmployee: (Employee) -> Unit = {},
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var showSessionManagerDialog by remember { mutableStateOf(false) }
    var showEditLetterDialog by remember { mutableStateOf(false) }
    var employeeForMarathiNameEdit by remember { mutableStateOf<Employee?>(null) }
    var previewPdfFile by remember { mutableStateOf<File?>(null) }

    var config by remember { mutableStateOf(LetterHeadPreferences.getConfig(context)) }

    // Re-read preferences when screen is displayed
    LaunchedEffect(Unit) {
        config = LetterHeadPreferences.getConfig(context)
    }

    // Dynamic Marathi calculations linked to current week session & entries
    val marathiDateRange = IndianTimeHelper.formatSessionDateRangeMarathiWords(session)
    val (startSlash, endSlash) = IndianTimeHelper.formatSessionDateRangeSlashMarathi(session)
    val totalAmount = entries.sumOf { it.daysAttended * session.effectiveRateFor(it.employee).toInt() }
    val totalDigits = IndianTimeHelper.toMarathiDigits(String.format(Locale.US, "%,d", totalAmount))
    val amountWordsMarathi = IndianTimeHelper.convertAmountToMarathiWords(totalAmount.toLong())

    val annotatedSubject = remember(config.subjectTemplate, marathiDateRange) {
        val tmpl = config.subjectTemplate
        val placeholder = "{DATES_MARATHI}"
        buildAnnotatedString {
            if (tmpl.contains(placeholder)) {
                val parts = tmpl.split(placeholder)
                append(parts[0])
                withStyle(
                    style = SpanStyle(
                        fontWeight = FontWeight.Bold,
                        textDecoration = TextDecoration.Underline
                    )
                ) {
                    append(marathiDateRange)
                }
                if (parts.size > 1) {
                    append(parts[1])
                }
            } else {
                append(tmpl)
            }
        }
    }

    val resolvedPara2 = config.paragraph2Template
        .replace("{START_DATE}", startSlash)
        .replace("{END_DATE}", endSlash)
        .replace("{TOTAL_AMOUNT}", totalDigits)
        .replace("{AMOUNT_IN_WORDS}", amountWordsMarathi)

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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable {
                            AppHaptics.performHaptic(context)
                            showSessionManagerDialog = true
                        }
                    ) {
                        Text(
                            text = "Covering Letter",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${IndianTimeHelper.formatSessionWeekRange(session)} ▾",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            showEditLetterDialog = true
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Letter Details")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
            // Action Buttons Row: Edit, Preview, Share, Print
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Quick Prev/Next Week Navigation
                FilledTonalButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        val sorted = sessions.sortedBy { IndianTimeHelper.getSessionCalendarTimestamp(it) }
                        val currentIndex = sorted.indexOfFirst { it.id == session.id }
                        if (currentIndex > 0) {
                            onSelectSession(sorted[currentIndex - 1])
                        } else {
                            val prevWeek = IndianTimeHelper.getPreviousUniqueWeekInfo(sessions)
                            val newSess = AttendanceSession(
                                title = prevWeek.title,
                                monthYear = prevWeek.monthYear,
                                dateColumns = prevWeek.dateColumns,
                                dayNames = prevWeek.dayNames,
                                sundayDate = prevWeek.sundayDate
                            )
                            onCreateNewSession(newSess)
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Prev Week", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Prev Week", fontSize = 12.sp)
                }

                FilledTonalButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        val sorted = sessions.sortedBy { IndianTimeHelper.getSessionCalendarTimestamp(it) }
                        val currentIndex = sorted.indexOfFirst { it.id == session.id }
                        if (currentIndex >= 0 && currentIndex < sorted.size - 1) {
                            onSelectSession(sorted[currentIndex + 1])
                        } else {
                            val nextWeek = IndianTimeHelper.getNextUniqueWeekInfo(sessions)
                            val newSess = AttendanceSession(
                                title = nextWeek.title,
                                monthYear = nextWeek.monthYear,
                                dateColumns = nextWeek.dateColumns,
                                dayNames = nextWeek.dayNames,
                                sundayDate = nextWeek.sundayDate
                            )
                            onCreateNewSession(newSess)
                        }
                    }
                ) {
                    Text("Next Week", fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Week", modifier = Modifier.size(16.dp))
                }

                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfGenerator.generateCoverLetterPdf(context, session, entries, config)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Cover Letter PDF Previewed",
                                details = "Ref: ${config.referenceNo} | Total: ₹$totalAmount",
                                session = session
                            )
                            PdfGenerator.openPdfInExternalViewer(context, file)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = "Preview PDF", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfGenerator.generateCoverLetterPdf(context, session, entries, config)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Cover Letter PDF Shared",
                                details = "Shared Cover Letter (Ref: ${config.referenceNo}, Total: ₹$totalAmount)",
                                session = session
                            )
                            PdfGenerator.sharePdf(context, file)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Share PDF", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PdfGenerator.generateCoverLetterPdf(context, session, entries, config)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Cover Letter Printed",
                                details = "Sent Cover Letter to Print Manager (Ref: ${config.referenceNo})",
                                session = session
                            )
                            PdfGenerator.printPortraitPdf(context, file, "Covering_Letter_${session.monthYear}")
                        }
                    }
                ) {
                    Icon(Icons.Default.Print, contentDescription = "Print PDF", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Print", fontSize = 12.sp)
                }
            }

            // Portrait Official Letter View
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(3.dp, RoundedCornerShape(4.dp)),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, Color(0xFFD1D5DB))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        // 1. Header (Logo + University / College Details)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.college_logo),
                                contentDescription = "University Crest",
                                modifier = Modifier
                                    .size(70.dp)
                                    .padding(end = 6.dp)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "University of Mumbai’s",
                                    fontSize = 13.sp,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "VIJAYALAKSHMI VISHWANATH DALVIE COLLEGE",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "(RUSA and Govt. of Maharashtra Funded Model Degree College)",
                                    fontSize = 8.5.sp,
                                    color = Color(0xFF222222),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "NH-66, At Post-Talere, Tal- Kankavali, Dist. - Sindhudurg - 416801. (M.S.)",
                                    fontSize = 8.sp,
                                    color = Color(0xFF222222),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "(Reg. No.-Aff./ICD/1983/2014)",
                                    fontSize = 8.sp,
                                    color = Color(0xFF222222),
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Email- dalviecollege@mu.ac.in",
                                        fontSize = 7.5.sp,
                                        color = Color.Black
                                    )
                                    Text(
                                        text = "Contact No. 02367-240241",
                                        fontSize = 7.5.sp,
                                        color = Color.Black
                                    )
                                }
                            }
                        }

                        // Dividing Line
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            thickness = 1.2.dp,
                            color = Color.Black
                        )

                        // 2. Reference No & Date
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = config.referenceNo,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.Black
                            )
                            Text(
                                text = if (config.outwardDate.isNotBlank()) "Date – ${config.outwardDate}" else "Date –",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.Black,
                                modifier = Modifier
                                    .padding(end = 16.dp)
                                    .widthIn(min = 118.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // 3. Addressee (प्रति)
                        Text(
                            text = config.addressee,
                            fontSize = 11.5.sp,
                            color = Color.Black,
                            lineHeight = 17.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // 4. Subject (विषय - Linked to current week in Marathi with Underline on dates)
                        Text(
                            text = annotatedSubject,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            lineHeight = 19.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // 5. Salutation (महोदय)
                        Text(
                            text = "महोदय,",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.Black
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // 6. Paragraph 1 (Editable)
                        Text(
                            text = config.paragraph1,
                            fontSize = 11.sp,
                            color = Color.Black,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Justify
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // 7. Paragraph 2 (Editable with dynamic values substituted)
                        Text(
                            text = resolvedPara2,
                            fontSize = 11.sp,
                            color = Color.Black,
                            lineHeight = 17.sp,
                            textAlign = TextAlign.Justify
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // 8. Staff Table (Portrait fit, 5 Columns, uniform height, पद centered)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color.Black)
                        ) {
                            // Uniform Header Row (Height 38.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFF3F4F6))
                                    .height(38.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(2.3f).fillMaxHeight().padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
                                    Text("कर्मचाऱ्यांचे नाव", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.Black, textAlign = TextAlign.Center)
                                }
                                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                Box(modifier = Modifier.weight(2.1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                                    Text("पद", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.Black, textAlign = TextAlign.Center)
                                }
                                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                Box(modifier = Modifier.weight(1.0f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                                    Text("उपस्थित\nदिवस", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Black, textAlign = TextAlign.Center, lineHeight = 13.sp)
                                }
                                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                Box(modifier = Modifier.weight(1.0f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                                    Text("प्रति\nदिन", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Black, textAlign = TextAlign.Center, lineHeight = 13.sp)
                                }
                                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                Box(modifier = Modifier.weight(1.1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                                    Text("एकूण\nरक्कम", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Black, textAlign = TextAlign.Center, lineHeight = 13.sp)
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = Color.Black)

                            // Uniform Data Rows (Every row has exact identical height of 38.dp, पद centered)
                            entries.forEachIndexed { idx, entry ->
                                val emp = entry.employee
                                val name = emp.marathiName
                                val desig = emp.marathiDesignation
                                val daysStr = IndianTimeHelper.toMarathiDigits(entry.daysAttended.toString())
                                val effRate = session.effectiveRateFor(emp).toInt()
                                val rateStr = "${IndianTimeHelper.toMarathiDigits(effRate.toString())}/-"
                                val lineAmount = entry.daysAttended * effRate
                                val amountStr = IndianTimeHelper.toMarathiDigits(lineAmount.toString())

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(2.3f)
                                            .fillMaxHeight()
                                            .clickable {
                                                AppHaptics.performHaptic(context)
                                                employeeForMarathiNameEdit = emp
                                            }
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(name, fontSize = 10.5.sp, color = Color.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                    // पद (Designation) column centered to the column
                                    Box(modifier = Modifier.weight(2.1f).fillMaxHeight().padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
                                        Text(desig, fontSize = 10.sp, color = Color.Black, textAlign = TextAlign.Center, lineHeight = 13.sp)
                                    }
                                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                    Box(modifier = Modifier.weight(1.0f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        Text(daysStr, fontSize = 10.5.sp, color = Color.Black)
                                    }
                                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                    Box(modifier = Modifier.weight(1.0f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        Text(rateStr, fontSize = 10.5.sp, color = Color.Black)
                                    }
                                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.Black))
                                    Box(modifier = Modifier.weight(1.1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                        Text(amountStr, fontSize = 10.5.sp, color = Color.Black)
                                    }
                                }

                                if (idx < entries.lastIndex) {
                                    HorizontalDivider(thickness = 1.dp, color = Color.Black)
                                }
                            }
                        }

                        // Generous distance between table and signature for signing & official stamp
                        Spacer(modifier = Modifier.height(56.dp))

                        // 9. Signatory at bottom right (Right-aligned on page, but centered with respect to each other)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                Text(
                                    text = config.signatoryName,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = config.signatoryDesignation,
                                    fontSize = 11.sp,
                                    color = Color.Black,
                                    lineHeight = 15.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    // Dialogs
    if (showSessionManagerDialog) {
        SessionManagerDialog(
            sessions = sessions,
            currentSessionId = session.id,
            allSessionEntries = allSessionEntries,
            onSelectSession = { sel ->
                showSessionManagerDialog = false
                onSelectSession(sel)
            },
            onCreateNewSession = { newSess ->
                showSessionManagerDialog = false
                onCreateNewSession(newSess)
            },
            onDeleteSession = { sessId ->
                onDeleteSession(sessId)
            },
            onDismiss = { showSessionManagerDialog = false }
        )
    }

    if (showEditLetterDialog) {
        LetterHeadEditDialog(
            currentConfig = config,
            onDismiss = { showEditLetterDialog = false },
            onSave = { updated ->
                config = updated
                showEditLetterDialog = false
                FirebaseSyncManager.pushLetterHeadConfig(updated)
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.SETTINGS_EXPORT,
                    action = "Covering Letter Template Updated",
                    details = "Ref: ${updated.referenceNo}, Signatory: ${updated.signatoryName}",
                    session = session
                )
                Toast.makeText(context, "Covering Letter updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    employeeForMarathiNameEdit?.let { emp ->
        var editedMarathiName by remember(emp) { mutableStateOf(emp.marathiName) }
        AlertDialog(
            onDismissRequest = { employeeForMarathiNameEdit = null },
            title = {
                Text("Edit Marathi Name", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Staff: ${emp.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editedMarathiName,
                        onValueChange = { editedMarathiName = it },
                        label = { Text("Marathi Name (कर्मचाऱ्यांचे नाव)") },
                        placeholder = { Text("उदा. श्री.प्रसाद रमेश धुरे") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        onUpdateEmployee(emp.copy(customMarathiName = editedMarathiName.trim()))
                        employeeForMarathiNameEdit = null
                        Toast.makeText(context, "Staff Marathi name updated!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        employeeForMarathiNameEdit = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
