package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.CollegeProfile
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.components.SessionManagerDialog
import com.uom.vvdmc.ntsc.ui.theme.LiquidGlassColors
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.CollegeProfileManager
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.IndianNumberToWordsHelper
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class BillDisplayMode {
    CARD,
    GRID,
    TABLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentBillScreen(
    session: AttendanceSession,
    sessions: List<AttendanceSession> = emptyList(),
    entries: List<StaffAttendanceEntry>,
    allSessionEntries: Map<Long, List<StaffAttendanceEntry>> = emptyMap(),
    onSelectSession: (AttendanceSession) -> Unit = {},
    onCreateNewSession: (AttendanceSession) -> Unit = {},
    onDeleteSession: (Long) -> Unit = {},
    onUpdateSession: (AttendanceSession) -> Unit = {},
    onToggleSessionPaidStatus: ((Long, Boolean) -> Unit)? = null,
    pendingAppealsCount: Int = 0,
    onOpenAppealsCenter: () -> Unit = {},
    unreadHelpdeskCount: Int = 0,
    onOpenHelpdesk: () -> Unit = {},
    onOpenMonthlySummary: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    var displayMode by remember { mutableStateOf(BillDisplayMode.CARD) }
    var showSessionManagerDialog by remember { mutableStateOf(false) }
    var showNeftExportDialog by remember { mutableStateOf(false) }
    var showDailyRateDialog by remember { mutableStateOf(false) }
    var previewPdfFile by remember { mutableStateOf<File?>(null) }

    val profile = remember { CollegeProfileManager.getProfile(context) }

    val totalDays = entries.sumOf { it.daysAttended }
    val totalAmount = entries.sumOf { it.daysAttended * session.effectiveRateFor(it.employee) }
    val amountInWords = remember(totalAmount) { IndianNumberToWordsHelper.convertToWords(totalAmount) }
    val displayCommonRate = session.dailyPayRate?.toInt()
        ?: entries.firstOrNull()?.employee?.perDayRate?.toInt()
        ?: 600

    Scaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                CenterAlignedTopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                onOpenMenu()
                            }
                        ) {
                            BadgedBox(
                                badge = {
                                    if (pendingAppealsCount + unreadHelpdeskCount > 0) {
                                        Badge()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                            }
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
                                text = "Non-Teaching Staff Bill",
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
                    actions = {},
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                val paidChipBg = if (session.isPaid) {
                    if (isDark) Color(0xFF143320) else Color(0xFFE8F5E9)
                } else {
                    if (isDark) Color(0xFF3E2723) else Color(0xFFFFF3E0)
                }
                val paidChipFg = if (session.isPaid) {
                    if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
                } else {
                    if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                }
                val hasCustomRate = session.dailyPayRate != null && session.dailyPayRate > 0.0
                val rateChipBg = if (hasCustomRate) {
                    if (isDark) Color(0xFF1E264D) else Color(0xFFE8EAF6)
                } else {
                    if (isDark) Color(0xFF103532) else Color(0xFFE0F2F1)
                }
                val rateChipFg = if (hasCustomRate) {
                    if (isDark) Color(0xFF9FA8DA) else Color(0xFF283593)
                } else {
                    if (isDark) Color(0xFF80CBC4) else Color(0xFF00695C)
                }
                val finalPillBg = if (isDark) Color(0xFF0D2B4E) else Color(0xFFE3F2FD)
                val finalPillFg = if (isDark) Color(0xFF64B5F6) else Color(0xFF1565C0)

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = paidChipBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, paidChipFg.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    AppHaptics.performHaptic(context)
                                    onToggleSessionPaidStatus?.invoke(session.id, !session.isPaid)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (session.isPaid) Icons.Default.CheckCircle else Icons.Default.Pending,
                                        contentDescription = null,
                                        tint = paidChipFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (session.isPaid) "PAID WEEK" else "UNPAID WEEK",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = paidChipFg
                                    )
                                }
                            }

                            Surface(
                                color = rateChipBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, rateChipFg.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    AppHaptics.performHaptic(context)
                                    showDailyRateDialog = true
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Change daily pay rate",
                                        tint = rateChipFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (hasCustomRate) {
                                            "₹$displayCommonRate/DAY *"
                                        } else {
                                            "₹$displayCommonRate/DAY"
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = rateChipFg
                                    )
                                }
                            }

                            Surface(
                                color = finalPillBg,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, finalPillFg.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    AppHaptics.performHaptic(context)
                                    coroutineScope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            PdfGenerator.generateFinalizedBundlePdf(context, session, entries)
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SETTINGS_EXPORT,
                                            action = "Finalized Bundle PDF Generated",
                                            details = "Generated combined Cover Letter + Bill + Attendance PDF (${entries.size} staff)",
                                            session = session
                                        )
                                        PdfGenerator.openPdfInExternalViewer(context, file)
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Finalized",
                                        tint = finalPillFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "FINALIZED",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = finalPillFg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (pendingAppealsCount > 0) {
                val isDarkBanner = LocalIsDarkTheme.current
                val alertBg = if (isDarkBanner) Color(0xFFE65100).copy(alpha = 0.18f) else Color(0xFFFFF3E0)
                val alertTint = if (isDarkBanner) Color(0xFFFFB74D) else Color(0xFFE65100)
                Surface(
                    color = alertBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp)
                        .clickable {
                            AppHaptics.performHaptic(context)
                            onOpenAppealsCenter()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = alertTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$pendingAppealsCount Pending Payment Appeal${if (pendingAppealsCount == 1) "" else "s"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = alertTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Review ▸",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (unreadHelpdeskCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp)
                        .clickable {
                            AppHaptics.performHaptic(context)
                            onOpenHelpdesk()
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$unreadHelpdeskCount Unread Helpdesk Message${if (unreadHelpdeskCount == 1) "" else "s"}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open Chat ▸",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Bill Summary Banner with Amount in Words
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "NON TEACHING STAFF CHANGES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "TOTAL BILL PAYABLE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = String.format(Locale.US, "₹ %,.0f", totalAmount),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${entries.size} Staff",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Amount in Words
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Amount in Words: $amountInWords",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Duty Days: $totalDays",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Prepared: ${profile.preparedByTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // View Mode Toggle Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1-Click Toggle between Card View and Grid View
                FilterChip(
                    selected = displayMode == BillDisplayMode.CARD || displayMode == BillDisplayMode.GRID,
                    onClick = {
                        AppHaptics.performHaptic(context)
                        displayMode = if (displayMode == BillDisplayMode.CARD) {
                            BillDisplayMode.GRID
                        } else {
                            BillDisplayMode.CARD
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (displayMode == BillDisplayMode.GRID) Icons.Default.GridView else Icons.Default.ViewAgenda,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (displayMode == BillDisplayMode.GRID) "Grid View" else "Card View",
                            fontSize = 12.sp
                        )
                    }
                )
                FilterChip(
                    selected = displayMode == BillDisplayMode.TABLE,
                    onClick = {
                        AppHaptics.performHaptic(context)
                        displayMode = BillDisplayMode.TABLE
                    },
                    leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Table", fontSize = 12.sp) }
                )

                Spacer(modifier = Modifier.width(4.dp))

                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        onOpenMonthlySummary()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Monthly / Yearly", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        showNeftExportDialog = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Bank NEFT", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val pdf = withContext(Dispatchers.IO) {
                                PdfGenerator.generateRemunerationBillPdf(context, session, entries)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Payment Bill PDF Previewed",
                                details = "Bill total: ₹${totalAmount.toInt()} across $totalDays days (${entries.size} staff)",
                                session = session
                            )
                            PdfGenerator.openPdfInExternalViewer(context, pdf)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.RemoveRedEye, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preview", fontSize = 11.sp)
                }

                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        coroutineScope.launch {
                            val pdf = withContext(Dispatchers.IO) {
                                PdfGenerator.generateRemunerationBillPdf(context, session, entries)
                            }
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Payment Bill PDF Shared",
                                details = "Shared Bill PDF: ₹${totalAmount.toInt()} across $totalDays days (${entries.size} staff)",
                                session = session
                            )
                            PdfGenerator.sharePdf(context, pdf)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", fontSize = 11.sp)
                }
            }

            // Content Area based on Display Mode
            when (displayMode) {
                BillDisplayMode.CARD -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = entries,
                            key = { _, entry -> entry.employee.id },
                            contentType = { _, _ -> "paymentBillCard" }
                        ) { index, entry ->
                            PaymentBillCardItem(
                                index = index,
                                entry = entry,
                                effectiveRate = session.effectiveRateFor(entry.employee),
                                profile = profile,
                                isDark = isDark
                            )
                        }
                    }
                }

                BillDisplayMode.GRID -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = entries,
                            key = { _, entry -> entry.employee.id },
                            contentType = { _, _ -> "paymentBillGridItem" }
                        ) { index, entry ->
                            PaymentBillGridItem(
                                index = index,
                                entry = entry,
                                effectiveRate = session.effectiveRateFor(entry.employee),
                                isDark = isDark
                            )
                        }
                    }
                }

                BillDisplayMode.TABLE -> {
                    val scrollState = rememberScrollState()
                    val borderColor = Color.Black
                    val borderWidth = 1.dp
                    val thickBorderWidth = 1.5.dp

                    val colSrW = 34.dp
                    val colNameW = 160.dp
                    val colSectionW = 125.dp
                    val colGenderW = 60.dp
                    val colBankW = 125.dp
                    val colIfscW = 100.dp
                    val colDaysW = 55.dp
                    val colRateW = 65.dp
                    val colTotalW = 85.dp

                    val totalW = colSrW + colNameW + colSectionW + colGenderW + colBankW + colIfscW + colDaysW + colRateW + colTotalW
                    val dateRange = IndianTimeHelper.formatSessionDateRangeSlash(session)
                    val commonRate = displayCommonRate

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            color = Color.White,
                            shape = RoundedCornerShape(4.dp),
                            shadowElevation = 2.dp
                        ) {
                            val verticalScrollState = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(verticalScrollState)
                                    .horizontalScroll(scrollState)
                                    .width(totalW)
                                    .padding(8.dp)
                            ) {
                                // Header Row (Two-tier matching p2.pdf)
                                val headerHeight = 74.dp
                                val topTierHeight = 42.dp
                                val subTierHeight = 32.dp

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(headerHeight)
                                        .border(thickBorderWidth, borderColor)
                                        .background(Color(0xFFEEEEEE)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BillHeaderCell("Sr.\nNo.", colSrW, height = headerHeight)
                                    BillHeaderCell("Name", colNameW, height = headerHeight)
                                    BillHeaderCell("Section", colSectionW, height = headerHeight)
                                    BillHeaderCell("Gender", colGenderW, height = headerHeight)
                                    BillHeaderCell("Account Number", colBankW, height = headerHeight)
                                    BillHeaderCell("IFSC Code", colIfscW, height = headerHeight)

                                    // Two-tier grouped column for Total Present Days & Rate
                                    Column(
                                        modifier = Modifier
                                            .width(colDaysW + colRateW)
                                            .fillMaxHeight()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(topTierHeight)
                                                .border(borderWidth, borderColor)
                                                .padding(horizontal = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Total Present Days\nFrom\n${dateRange.first} to\n${dateRange.second}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.5.sp,
                                                color = Color.Black,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 10.sp
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(subTierHeight)
                                        ) {
                                            BillHeaderCell("Days", colDaysW, height = subTierHeight)
                                            BillHeaderCell("Rs. $commonRate\nPer Day", colRateW, height = subTierHeight)
                                        }
                                    }

                                    BillHeaderCell("Total Amount", colTotalW, height = headerHeight)
                                }

                                // Employee Rows with Merged Section Column (Whole Section column merged into 1 continuous vertical cell)
                                val rowHeight = 44.dp
                                val totalDataHeight = rowHeight * entries.size.coerceAtLeast(1)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(totalDataHeight)
                                ) {
                                    // 1. Sr. No Column
                                    Column(modifier = Modifier.width(colSrW)) {
                                        for ((idx, _) in entries.withIndex()) {
                                            BillDataCell((idx + 1).toString(), colSrW, height = rowHeight, isBold = true)
                                        }
                                    }

                                    // 2. Name Column
                                    Column(modifier = Modifier.width(colNameW)) {
                                        for (entry in entries) {
                                            BillDataCell(entry.employee.cleanName, colNameW, height = rowHeight, isBold = false)
                                        }
                                    }

                                    // 3. Section Column - WHOLE COLUMN MERGED INTO 1 CONTINUOUS CELL
                                    val formattedSectionName = remember(profile.collegeName) {
                                        val words = profile.collegeName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                                        buildList {
                                            var cur = ""
                                            for (w in words) {
                                                val cand = if (cur.isEmpty()) w else "$cur $w"
                                                if (cand.length <= 16) cur = cand else {
                                                    if (cur.isNotEmpty()) add(cur)
                                                    cur = w
                                                }
                                            }
                                            if (cur.isNotEmpty()) add(cur)
                                        }.joinToString("\n").ifBlank { profile.collegeName }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(colSectionW)
                                            .fillMaxHeight()
                                            .border(borderWidth, borderColor)
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = formattedSectionName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.Black,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 14.5.sp
                                        )
                                    }

                                    // 4. Gender Column
                                    Column(modifier = Modifier.width(colGenderW)) {
                                        for (entry in entries) {
                                            BillDataCell(entry.employee.resolvedGender, colGenderW, height = rowHeight)
                                        }
                                    }

                                    // 5. Account Number Column
                                    Column(modifier = Modifier.width(colBankW)) {
                                        for (entry in entries) {
                                            BillDataCell(entry.employee.bankAccountNo, colBankW, height = rowHeight)
                                        }
                                    }

                                    // 6. IFSC Code Column
                                    Column(modifier = Modifier.width(colIfscW)) {
                                        for (entry in entries) {
                                            BillDataCell(entry.employee.ifscCode, colIfscW, height = rowHeight)
                                        }
                                    }

                                    // 7. Days Column
                                    Column(modifier = Modifier.width(colDaysW)) {
                                        for (entry in entries) {
                                            BillDataCell(entry.daysAttended.toString(), colDaysW, height = rowHeight, isBold = true)
                                        }
                                    }

                                    // 8. Rate Column
                                    Column(modifier = Modifier.width(colRateW)) {
                                        for (entry in entries) {
                                            BillDataCell(String.format(Locale.US, "%.0f", session.effectiveRateFor(entry.employee)), colRateW, height = rowHeight)
                                        }
                                    }

                                    // 9. Total Amount Column
                                    Column(modifier = Modifier.width(colTotalW)) {
                                        for (entry in entries) {
                                            val amount = entry.daysAttended * session.effectiveRateFor(entry.employee)
                                            BillDataCell(String.format(Locale.US, "%.0f", amount), colTotalW, height = rowHeight, isBold = true)
                                        }
                                    }
                                }

                                // Grand Total Row (Merged unbroken TOTAL cell)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp)
                                        .border(thickBorderWidth, borderColor)
                                        .background(Color(0xFFF5F5F5)),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(colSrW + colNameW + colSectionW + colGenderW + colBankW + colIfscW)
                                            .fillMaxHeight(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("TOTAL", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.Black)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(colDaysW)
                                            .fillMaxHeight()
                                            .border(borderWidth, borderColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(totalDays.toString(), fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.Black)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(colRateW)
                                            .fillMaxHeight()
                                            .border(borderWidth, borderColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(colTotalW)
                                            .fillMaxHeight()
                                            .border(borderWidth, borderColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "₹ %,.0f", totalAmount),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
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
    }

    if (showSessionManagerDialog) {
        SessionManagerDialog(
            sessions = sessions,
            currentSessionId = session.id,
            allSessionEntries = allSessionEntries,
            onSelectSession = onSelectSession,
            onCreateNewSession = onCreateNewSession,
            onDeleteSession = onDeleteSession,
            onDismiss = { showSessionManagerDialog = false }
        )
    }

    if (showNeftExportDialog) {
        val payableCount = entries.count { it.daysAttended > 0 }
        AlertDialog(
            onDismissRequest = { showNeftExportDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bank NEFT / Transfer Sheet", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Export clean bank transfer statement for $payableCount payable staff (${String.format(Locale.US, "₹ %,.0f", totalAmount)}).",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            showNeftExportDialog = false
                            coroutineScope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    PdfGenerator.generateNeftTransferPdf(context, session, entries)
                                }
                                ActivityLogger.log(
                                    context = context,
                                    category = LogCategory.SETTINGS_EXPORT,
                                    action = "Bank NEFT PDF Exported",
                                    details = "Generated NEFT transfer PDF for $payableCount staff (₹${totalAmount.toInt()})",
                                    session = session
                                )
                                PdfGenerator.openPdfInExternalViewer(context, file)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open NEFT Statement PDF", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            showNeftExportDialog = false
                            coroutineScope.launch {
                                val csv = withContext(Dispatchers.IO) {
                                    CsvAndBackupHelper.exportNeftTransferCsv(context, session, entries, profile.collegeName)
                                }
                                ActivityLogger.log(
                                    context = context,
                                    category = LogCategory.SETTINGS_EXPORT,
                                    action = "Bank NEFT CSV Exported",
                                    details = "Shared NEFT transfer CSV for $payableCount staff (₹${totalAmount.toInt()})",
                                    session = session
                                )
                                PdfGenerator.sharePdf(context, csv)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share NEFT Bank CSV", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showNeftExportDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showDailyRateDialog) {
        var rateInput by remember(showDailyRateDialog, session.id, session.dailyPayRate) {
            mutableStateOf(
                session.dailyPayRate?.toInt()?.toString() ?: ""
            )
        }
        val parsedRate = rateInput.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        val previewTotal = entries.sumOf { entry ->
            entry.daysAttended * (parsedRate ?: entry.employee.perDayRate)
        }

        AlertDialog(
            onDismissRequest = { showDailyRateDialog = false },
            title = {
                Text("Week Daily Pay Rate", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Set the daily wage for ${IndianTimeHelper.formatSessionWeekRange(session)} only (e.g. ₹400 for 2025 historical records). Other weeks stay unchanged.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = rateInput.isBlank(),
                            onClick = {
                                AppHaptics.performHaptic(context)
                                rateInput = ""
                            },
                            label = { Text("Staff Default (₹600)", fontSize = 11.5.sp) }
                        )
                        listOf(400, 500, 600, 700).forEach { preset ->
                            FilterChip(
                                selected = rateInput.trim() == preset.toString(),
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    rateInput = preset.toString()
                                },
                                label = { Text("₹$preset", fontSize = 11.5.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { input ->
                            rateInput = input.filter { it.isDigit() || it == '.' }
                        },
                        label = { Text("Daily Pay (₹ / day)") },
                        placeholder = { Text("Leave blank for Staff Default (₹600)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Preview ($totalDays total days): ${String.format(Locale.US, "₹ %,.0f", previewTotal)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    if (session.isPaid) {
                        Text(
                            text = "Note: This week is marked PAID. Saving a new rate will recalculate this week's bill totals.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        if (rateInput.isNotBlank() && parsedRate == null) {
                            Toast.makeText(context, "Enter a valid positive daily pay amount", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        onUpdateSession(session.copy(dailyPayRate = parsedRate))
                        showDailyRateDialog = false
                        Toast.makeText(
                            context,
                            if (parsedRate != null) "Week daily pay set to ₹${parsedRate.toInt()}/day" else "Week daily pay reset to Staff Default",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Save Rate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDailyRateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BillHeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified
) {
    Box(
        modifier = Modifier
            .width(width)
            .then(
                if (height != androidx.compose.ui.unit.Dp.Unspecified) {
                    Modifier.height(height)
                } else {
                    Modifier.fillMaxHeight()
                }
            )
            .border(1.dp, Color.Black)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            color = Color.Black,
            textAlign = TextAlign.Center,
            lineHeight = 11.5.sp
        )
    }
}

@Composable
private fun BillDataCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
    isBold: Boolean = false,
    maxLines: Int = 1
) {
    Box(
        modifier = Modifier
            .width(width)
            .then(
                if (height != androidx.compose.ui.unit.Dp.Unspecified) {
                    Modifier.height(height)
                } else {
                    Modifier.fillMaxHeight()
                }
            )
            .border(1.dp, Color.Black)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (isBold) 10.5.sp else 9.sp,
            color = Color.Black,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 11.5.sp
        )
    }
}

@Composable
private fun PaymentBillCardItem(
    index: Int,
    entry: StaffAttendanceEntry,
    effectiveRate: Double,
    profile: CollegeProfile,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val amount = entry.daysAttended * effectiveRate
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1),
                RoundedCornerShape(12.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF1E293B).copy(alpha = 0.92f) else LiquidGlassColors.GlassCardBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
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
                    Text(
                        text = "#${index + 1}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )

                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        val nameFontSize = if (entry.employee.name.length > 25) 13.sp else 15.sp
                        Text(
                            text = entry.employee.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = nameFontSize,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false
                        )
                        Text(
                            text = entry.employee.designation,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "₹ %,.0f", amount),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "A/C: ${entry.employee.bankAccountNo}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "IFSC: ${entry.employee.ifscCode}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Days: ${entry.daysAttended} × ₹${effectiveRate.toInt()}/day",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Gender: ${entry.employee.resolvedGender}",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "Section: ${profile.collegeName}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val appealNote = entry.dailyStatus[StaffAttendanceEntry.APPEAL_NOTE_KEY]
                ?: entry.dailyStatus["__APPEAL_NOTE__"]
            if (!appealNote.isNullOrBlank()) {
                val appealBg = if (isDark) Color(0xFFE65100).copy(alpha = 0.18f) else Color(0xFFFFF3E0)
                val appealTint = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                val appealSubTint = if (isDark) Color(0xFFFFCC80) else Color(0xFFBF360C)
                Surface(
                    color = appealBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = appealTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "Appeal: Payment Not Received",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = appealTint
                            )
                            if (appealNote.isNotBlank() && appealNote != "Payment not credited to bank account yet.") {
                                Text(
                                    text = appealNote,
                                    fontSize = 11.sp,
                                    color = appealSubTint,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentBillGridItem(
    index: Int,
    entry: StaffAttendanceEntry,
    effectiveRate: Double,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val amount = entry.daysAttended * effectiveRate
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1),
                RoundedCornerShape(12.dp)
            ),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF1E293B).copy(alpha = 0.92f) else LiquidGlassColors.GlassCardBg
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "#${index + 1}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = String.format(Locale.US, "₹ %,.0f", amount),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val nameFontSize = if (entry.employee.name.length > 20) 11.5.sp else 13.sp
            Text(
                text = entry.employee.name,
                fontWeight = FontWeight.Bold,
                fontSize = nameFontSize,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
            Text(
                text = entry.employee.designation,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
            Text(
                text = "${entry.daysAttended} Days @ ₹${effectiveRate.toInt()}",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Acc: ${entry.employee.bankAccountNo.ifBlank { "N/A" }}",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val appealNote = entry.dailyStatus[StaffAttendanceEntry.APPEAL_NOTE_KEY]
                ?: entry.dailyStatus["__APPEAL_NOTE__"]
            if (!appealNote.isNullOrBlank()) {
                val appealBg = if (isDark) Color(0xFFE65100).copy(alpha = 0.18f) else Color(0xFFFFF3E0)
                val appealTint = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                Surface(
                    color = appealBg,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = appealTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Appeal: Payment Not Received",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = appealTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
