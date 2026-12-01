package com.uom.vvdmc.ntsc.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.uom.vvdmc.ntsc.ui.theme.LocalIsDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.HelpdeskConfig
import com.uom.vvdmc.ntsc.data.model.HelpdeskMessage
import com.uom.vvdmc.ntsc.data.model.HelpdeskThread
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.ui.components.EmployeeAvatar
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.UserRoleType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class ActiveChatTarget(
    val threadId: String,
    val threadType: String,
    val title: String,
    val subtitle: String,
    val avatarEmployee: Employee?,
    val participantIds: List<Long>,
    val participantNames: Map<String, String>,
    val participantDesignations: Map<String, String>,
    val isReadOnly: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeHelpdeskScreen(
    employee: Employee,
    allEmployees: List<Employee>,
    threads: List<HelpdeskThread>,
    initialTargetThreadId: String? = null,
    onClearInitialTarget: () -> Unit = {},
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val totalUsers = allEmployees.size.coerceAtLeast(1)
    val dailyLimit = FirebaseSyncManager.getDailyLimitForUsers(totalUsers)
    val remainingToday = FirebaseSyncManager.getRemainingMessagesToday(employee.id, totalUsers)
    val usedToday = (dailyLimit - remainingToday).coerceAtLeast(0)

    fun buildAdminTarget(): ActiveChatTarget = ActiveChatTarget(
        threadId = HelpdeskConfig.adminThreadId(employee.id),
        threadType = HelpdeskConfig.TYPE_ADMIN_STAFF,
        title = "Admin Support",
        subtitle = "Official Helpdesk • Attendance & Salary",
        avatarEmployee = null,
        participantIds = listOf(HelpdeskConfig.ADMIN_USER_ID, employee.id),
        participantNames = mapOf(
            HelpdeskConfig.ADMIN_USER_ID.toString() to "Admin",
            employee.id.toString() to employee.name
        ),
        participantDesignations = mapOf(
            HelpdeskConfig.ADMIN_USER_ID.toString() to "Administrator",
            employee.id.toString() to employee.designation
        )
    )

    fun buildPeerTarget(colleague: Employee): ActiveChatTarget {
        val tId = HelpdeskConfig.peerThreadId(employee.id, colleague.id)
        return ActiveChatTarget(
            threadId = tId,
            threadType = HelpdeskConfig.TYPE_PEER,
            title = colleague.name,
            subtitle = "${colleague.designation} • Staff Chat",
            avatarEmployee = colleague,
            participantIds = listOf(employee.id, colleague.id).sorted(),
            participantNames = mapOf(
                employee.id.toString() to employee.name,
                colleague.id.toString() to colleague.name
            ),
            participantDesignations = mapOf(
                employee.id.toString() to employee.designation,
                colleague.id.toString() to colleague.designation
            )
        )
    }

    var selectedTarget by remember(employee.id) { mutableStateOf<ActiveChatTarget?>(null) }

    LaunchedEffect(initialTargetThreadId, employee.id) {
        if (!initialTargetThreadId.isNullOrBlank()) {
            selectedTarget = if (initialTargetThreadId == HelpdeskConfig.adminThreadId(employee.id)) {
                buildAdminTarget()
            } else {
                val peer = allEmployees.firstOrNull {
                    it.id != employee.id && HelpdeskConfig.peerThreadId(employee.id, it.id) == initialTargetThreadId
                }
                if (peer != null) buildPeerTarget(peer) else buildAdminTarget()
            }
            onClearInitialTarget()
        }
    }

    val activeTarget = selectedTarget
    if (activeTarget != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTarget = null
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Chats")
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (activeTarget.avatarEmployee != null) {
                                EmployeeAvatar(employee = activeTarget.avatarEmployee, size = 36.dp)
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = activeTarget.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeTarget.subtitle,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
            HelpdeskChatContent(
                target = activeTarget,
                currentRole = UserRoleType.EMPLOYEE,
                currentUserId = employee.id,
                senderName = employee.name,
                totalUsersCount = totalUsers,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            )
        }
    } else {
        // Employee Directory (Admin Support + All Colleagues)
        val threadsById = remember(threads) { threads.associateBy { it.threadId } }
        val adminThread = threadsById[HelpdeskConfig.adminThreadId(employee.id)]
        val adminUnread = adminThread?.unreadFor(employee.id) ?: 0

        val colleagues = remember(allEmployees, threadsById, employee.id) {
            allEmployees
                .filter { it.id != employee.id }
                .sortedWith(
                    compareByDescending<Employee> {
                        val t = threadsById[HelpdeskConfig.peerThreadId(employee.id, it.id)]
                        (t?.unreadFor(employee.id) ?: 0) > 0
                    }
                        .thenByDescending {
                            threadsById[HelpdeskConfig.peerThreadId(employee.id, it.id)]?.lastTimestamp ?: 0L
                        }
                        .thenBy { it.displayOrder }
                )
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
                            Icon(Icons.Default.Menu, contentDescription = "Open Drawer")
                        }
                    },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Work Helpdesk & Chat",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = "Admin Support & Colleagues",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "quota_card") {
                    val progress = if (dailyLimit > 0) usedToday.toFloat() / dailyLimit.toFloat() else 1f
                    val quotaColor = when {
                        remainingToday == 0 -> MaterialTheme.colorScheme.error
                        remainingToday <= 5 -> Color(0xFFE65100)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = quotaColor.copy(alpha = 0.08f)
                        ),
                        border = BorderStroke(1.dp, quotaColor.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Speed,
                                        contentDescription = null,
                                        tint = quotaColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Daily Messages: $remainingToday / $dailyLimit remaining",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = quotaColor
                                    )
                                }
                                Text(
                                    text = "$usedToday sent",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = quotaColor,
                                trackColor = quotaColor.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "For official work communication only. Resets daily.",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "admin_header") {
                    Text(
                        text = "OFFICIAL HELPDESK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                    )
                }

                item(key = "admin_support") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                AppHaptics.performHaptic(context)
                                selectedTarget = buildAdminTarget()
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (adminUnread > 0)
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            width = if (adminUnread > 0) 1.5.dp else 1.dp,
                            color = if (adminUnread > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SupportAgent,
                                        contentDescription = "Admin Support",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Admin Support",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (adminThread != null && adminThread.lastTimestamp > 0L) {
                                        Text(
                                            text = formatThreadTime(adminThread.lastTimestamp),
                                            fontSize = 11.sp,
                                            color = if (adminUnread > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (adminUnread > 0) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                                Text(
                                    text = "Attendance, Salary & Payment Helpdesk",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val preview = if (adminThread != null && adminThread.lastMessage.isNotBlank()) {
                                        val prefix = if (adminThread.lastSenderId == employee.id) "You: " else "Admin: "
                                        "$prefix${adminThread.lastMessage}"
                                    } else {
                                        "Tap to message Admin directly"
                                    }
                                    Text(
                                        text = preview,
                                        fontSize = 12.sp,
                                        color = if (adminUnread > 0) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (adminUnread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (adminUnread > 0) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Badge(
                                            containerColor = Color(0xFFE65100),
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = adminUnread.toString(),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "colleagues_header") {
                    Text(
                        text = "COLLEAGUES (${colleagues.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                    )
                }

                itemsIndexed(
                    items = colleagues,
                    key = { _, col -> col.id }
                ) { _, col ->
                    val peerId = HelpdeskConfig.peerThreadId(employee.id, col.id)
                    val peerThread = threadsById[peerId]
                    val unread = peerThread?.unreadFor(employee.id) ?: 0

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                AppHaptics.performHaptic(context)
                                selectedTarget = buildPeerTarget(col)
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (unread > 0)
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            width = if (unread > 0) 1.5.dp else 1.dp,
                            color = if (unread > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmployeeAvatar(employee = col, size = 44.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = col.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (peerThread != null && peerThread.lastTimestamp > 0L) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatThreadTime(peerThread.lastTimestamp),
                                            fontSize = 11.sp,
                                            color = if (unread > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                                Text(
                                    text = col.designation,
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val preview = if (peerThread != null && peerThread.lastMessage.isNotBlank()) {
                                        val prefix = if (peerThread.lastSenderId == employee.id) "You: " else ""
                                        "$prefix${peerThread.lastMessage}"
                                    } else {
                                        "Tap to discuss work"
                                    }
                                    Text(
                                        text = preview,
                                        fontSize = 12.sp,
                                        color = if (unread > 0) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (unread > 0) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Badge(
                                            containerColor = Color(0xFFE65100),
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = unread.toString(),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp)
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHelpdeskDialog(
    employees: List<Employee>,
    threads: List<HelpdeskThread>,
    initialEmployeeId: Long? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val totalUsers = employees.size.coerceAtLeast(1)
    var showQuotaDialog by remember { mutableStateOf(false) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var inboxTab by remember { mutableIntStateOf(0) } // 0 = Direct Staff, 1 = Peer Chats (Audit)

    fun buildDirectTarget(emp: Employee): ActiveChatTarget = ActiveChatTarget(
        threadId = HelpdeskConfig.adminThreadId(emp.id),
        threadType = HelpdeskConfig.TYPE_ADMIN_STAFF,
        title = emp.name,
        subtitle = emp.designation,
        avatarEmployee = emp,
        participantIds = listOf(HelpdeskConfig.ADMIN_USER_ID, emp.id),
        participantNames = mapOf(
            HelpdeskConfig.ADMIN_USER_ID.toString() to "Admin",
            emp.id.toString() to emp.name
        ),
        participantDesignations = mapOf(
            HelpdeskConfig.ADMIN_USER_ID.toString() to "Administrator",
            emp.id.toString() to emp.designation
        ),
        isReadOnly = false
    )

    fun buildPeerAuditTarget(thread: HelpdeskThread): ActiveChatTarget {
        val ids = thread.participantIds
        val firstId = ids.getOrNull(0) ?: 0L
        val secondId = ids.getOrNull(1) ?: 0L
        val firstName = thread.participantNames[firstId.toString()]
            ?: employees.firstOrNull { it.id == firstId }?.name
            ?: "Staff #$firstId"
        val secondName = thread.participantNames[secondId.toString()]
            ?: employees.firstOrNull { it.id == secondId }?.name
            ?: "Staff #$secondId"
        return ActiveChatTarget(
            threadId = thread.threadId,
            threadType = HelpdeskConfig.TYPE_PEER,
            title = "$firstName ↔ $secondName",
            subtitle = "Admin Transparency Audit (Read-Only)",
            avatarEmployee = null,
            participantIds = ids,
            participantNames = thread.participantNames,
            participantDesignations = thread.participantDesignations,
            isReadOnly = true
        )
    }

    var selectedTarget by remember(initialEmployeeId, employees) {
        mutableStateOf(
            if (initialEmployeeId != null) {
                employees.firstOrNull { it.id == initialEmployeeId }?.let { buildDirectTarget(it) }
            } else null
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            val activeTarget = selectedTarget
            if (activeTarget != null) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedTarget = null
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Inbox")
                                }
                            },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (activeTarget.avatarEmployee != null) {
                                        EmployeeAvatar(employee = activeTarget.avatarEmployee, size = 36.dp)
                                    } else {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Visibility,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = activeTarget.title,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = activeTarget.subtitle,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(onClick = onDismiss) {
                                    Icon(Icons.Default.Close, contentDescription = "Close Helpdesk")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                ) { innerPadding ->
                    HelpdeskChatContent(
                        target = activeTarget,
                        currentRole = UserRoleType.ADMIN,
                        currentUserId = HelpdeskConfig.ADMIN_USER_ID,
                        senderName = "Admin",
                        totalUsersCount = totalUsers,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            } else {
                // Admin Inbox View (Direct Chats + Peer Audit Transparency)
                val directThreadsByEmpId = remember(threads) {
                    threads.filter { it.threadType == HelpdeskConfig.TYPE_ADMIN_STAFF }
                        .associateBy { it.primaryEmployeeId() }
                }
                val peerThreads = remember(threads) {
                    threads.filter { it.threadType == HelpdeskConfig.TYPE_PEER }
                        .sortedByDescending { it.lastTimestamp }
                }
                val sortedStaff = remember(employees, directThreadsByEmpId) {
                    employees.sortedWith(
                        compareByDescending<Employee> {
                            (directThreadsByEmpId[it.id]?.unreadFor(HelpdeskConfig.ADMIN_USER_ID) ?: 0) > 0
                        }
                            .thenByDescending { directThreadsByEmpId[it.id]?.lastTimestamp ?: 0L }
                            .thenBy { it.displayOrder }
                    )
                }
                val totalUnread = remember(directThreadsByEmpId) {
                    directThreadsByEmpId.values.sumOf { it.unreadFor(HelpdeskConfig.ADMIN_USER_ID) }
                }
                val perUserLimit = FirebaseSyncManager.getDailyLimitForUsers(totalUsers)

                Scaffold(
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                Box(
                                    modifier = Modifier.padding(start = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SupportAgent,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = "Staff Helpdesk Inbox",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                    Text(
                                        text = if (totalUnread > 0) "$totalUnread unread • Limit: $perUserLimit/user/day"
                                        else "Limit: $perUserLimit msgs/user/day ($totalUsers staff)",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        showBroadcastDialog = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = "Broadcast Notice to All Staff"
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        showQuotaDialog = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Adjust Daily Message Limit"
                                    )
                                }
                                IconButton(onClick = onDismiss) {
                                    Icon(Icons.Default.Close, contentDescription = "Close")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        TabRow(selectedTabIndex = inboxTab) {
                            Tab(
                                selected = inboxTab == 0,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    inboxTab = 0
                                },
                                text = {
                                    Text(
                                        text = if (totalUnread > 0) "Direct Staff ($totalUnread)" else "Direct Staff (${employees.size})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            )
                            Tab(
                                selected = inboxTab == 1,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    inboxTab = 1
                                },
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Peer Chats (${peerThreads.size})",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            )
                        }

                        if (inboxTab == 0) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(
                                    items = sortedStaff,
                                    key = { _, emp -> emp.id }
                                ) { _, emp ->
                                    val thread = directThreadsByEmpId[emp.id]
                                    val unread = thread?.unreadFor(HelpdeskConfig.ADMIN_USER_ID) ?: 0
                                    val hasMessages = thread != null && thread.lastMessage.isNotBlank()

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                AppHaptics.performHaptic(context)
                                                selectedTarget = buildDirectTarget(emp)
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (unread > 0)
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else MaterialTheme.colorScheme.surface
                                        ),
                                        border = BorderStroke(
                                            width = if (unread > 0) 1.5.dp else 1.dp,
                                            color = if (unread > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            EmployeeAvatar(employee = emp, size = 46.dp)
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = emp.name,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 14.5.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (thread != null && thread.lastTimestamp > 0L) {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = formatThreadTime(thread.lastTimestamp),
                                                            fontSize = 11.sp,
                                                            color = if (unread > 0) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = emp.designation,
                                                    fontSize = 11.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )

                                                Spacer(modifier = Modifier.height(4.dp))

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val previewText = if (hasMessages) {
                                                        val prefix = if (thread!!.lastSenderId == HelpdeskConfig.ADMIN_USER_ID) "You: " else ""
                                                        "$prefix${thread.lastMessage}"
                                                    } else {
                                                        "Tap to start a work chat"
                                                    }
                                                    Text(
                                                        text = previewText,
                                                        fontSize = 12.sp,
                                                        color = if (unread > 0) MaterialTheme.colorScheme.onSurface
                                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )

                                                    if (unread > 0) {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Badge(
                                                            containerColor = Color(0xFFE65100),
                                                            contentColor = Color.White
                                                        ) {
                                                            Text(
                                                                text = unread.toString(),
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 4.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Peer Chats (Transparency & Security Audit Tab)
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Transparency Audit: View all staff-to-staff conversations in read-only mode.",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (peerThreads.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "No Staff-to-Staff Chats Yet",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            text = "Peer conversations between employees will appear here automatically for Admin oversight.",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(
                                        items = peerThreads,
                                        key = { _, t -> t.threadId }
                                    ) { _, t ->
                                        val firstId = t.participantIds.getOrNull(0) ?: 0L
                                        val secondId = t.participantIds.getOrNull(1) ?: 0L
                                        val firstName = t.participantNames[firstId.toString()]
                                            ?: employees.firstOrNull { it.id == firstId }?.name
                                            ?: "Staff #$firstId"
                                        val secondName = t.participantNames[secondId.toString()]
                                            ?: employees.firstOrNull { it.id == secondId }?.name
                                            ?: "Staff #$secondId"
                                        val lastSenderName = t.participantNames[t.lastSenderId.toString()] ?: "Staff"

                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    AppHaptics.performHaptic(context)
                                                    selectedTarget = buildPeerAuditTarget(t)
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    modifier = Modifier.size(44.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Default.Visibility,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "$firstName ↔ $secondName",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 13.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (t.lastTimestamp > 0L) {
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(
                                                                text = formatThreadTime(t.lastTimestamp),
                                                                fontSize = 11.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Text(
                                                        text = "$lastSenderName: ${t.lastMessage}",
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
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
                }
            }
        }
    }

    if (showQuotaDialog) {
        HelpdeskQuotaSettingsDialog(
            totalUsersCount = totalUsers,
            currentOrgPool = FirebaseSyncManager.helpdeskDailyOrgPool,
            totalUsedToday = FirebaseSyncManager.getTotalUsedMessagesToday(),
            onSavePool = { newPool ->
                val oldPool = FirebaseSyncManager.helpdeskDailyOrgPool
                FirebaseSyncManager.pushHelpdeskDailyOrgPool(newPool) { ok ->
                    if (ok) {
                        ActivityLogger.log(
                            context = context,
                            category = LogCategory.APPEAL_HELPDESK,
                            action = "Helpdesk Daily Quota Updated",
                            details = "Org daily pool changed: $oldPool -> $newPool messages/day ($totalUsers active staff)",
                            actorRole = LogActorRole.ADMIN,
                            actorId = -1L,
                            actorName = "Admin"
                        )
                        Toast.makeText(context, "Daily chat quota updated for all $totalUsers staff!", Toast.LENGTH_SHORT).show()
                    }
                }
                showQuotaDialog = false
            },
            onDismiss = { showQuotaDialog = false }
        )
    }

    if (showBroadcastDialog) {
        AdminBroadcastDialog(
            employees = employees,
            onDismiss = { showBroadcastDialog = false },
            onSent = { count, topic, message ->
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.APPEAL_HELPDESK,
                    action = "Admin Broadcast Notice Sent",
                    details = "[$topic] Sent to $count staff: ${message.take(120)}",
                    actorRole = LogActorRole.ADMIN,
                    actorId = -1L,
                    actorName = "Admin"
                )
                showBroadcastDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminBroadcastDialog(
    employees: List<Employee>,
    onDismiss: () -> Unit,
    onSent: (sentCount: Int, topic: String, message: String) -> Unit
) {
    val context = LocalContext.current
    var noticeText by remember { mutableStateOf("") }
    var selectedTopic by remember { mutableStateOf("Announcement") }
    var isSending by remember { mutableStateOf(false) }
    val topics = listOf("Announcement", "Holiday Notice", "Salary Update", "Urgent")

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Broadcast to All Staff", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Send one announcement to all ${employees.size} staff members' Helpdesk inbox at once.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    topics.forEach { t ->
                        FilterChip(
                            selected = selectedTopic == t,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTopic = t
                            },
                            label = { Text(t, fontSize = 11.5.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = noticeText,
                    onValueChange = { if (it.length <= HelpdeskConfig.MAX_MESSAGE_LENGTH) noticeText = it },
                    label = { Text("Notice Message") },
                    placeholder = { Text("e.g., College closed tomorrow due to holiday / Remuneration credited...") },
                    minLines = 3,
                    maxLines = 5,
                    supportingText = { Text("${noticeText.length}/${HelpdeskConfig.MAX_MESSAGE_LENGTH}") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSending && noticeText.isNotBlank() && employees.isNotEmpty(),
                onClick = {
                    AppHaptics.performHaptic(context)
                    isSending = true
                    val msgSnapshot = noticeText.trim()
                    FirebaseSyncManager.sendBroadcastNoticeToAllStaff(
                        employees = employees,
                        rawText = msgSnapshot,
                        topic = selectedTopic
                    ) { ok, count ->
                        isSending = false
                        if (ok) {
                            Toast.makeText(context, "Broadcast sent to $count staff!", Toast.LENGTH_SHORT).show()
                            onSent(count, selectedTopic, msgSnapshot)
                        } else {
                            Toast.makeText(context, "Failed to send broadcast. Check internet.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            ) {
                Text(if (isSending) "Sending..." else "Send to ${employees.size} Staff")
            }
        },
        dismissButton = {
            TextButton(enabled = !isSending, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HelpdeskQuotaSettingsDialog(
    totalUsersCount: Int,
    currentOrgPool: Int,
    totalUsedToday: Int,
    onSavePool: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var draftPool by remember(currentOrgPool) { mutableIntStateOf(currentOrgPool) }
    val perUser = HelpdeskConfig.calculatePerUserDailyLimit(draftPool, totalUsersCount)
    val maxDailyWrites = draftPool * 3 // msg + thread + daily usage doc
    val writePercent = (maxDailyWrites / 20000.0) * 100.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Daily Chat Quota", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Protects Firebase Free Tier (20,000 writes/day) so Attendance & Salary sync never stop, and keeps chat focused on work.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Per-Person Limit: $perUser msgs / day",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Formula: $draftPool org pool ÷ $totalUsersCount active staff (auto-adjusts if staff added)",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Used today: $totalUsedToday / $draftPool  •  Max Firebase writes: ${String.format(Locale.US, "%.1f", writePercent)}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text("Organization Daily Message Pool:", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            draftPool = (draftPool - 14).coerceAtLeast(HelpdeskConfig.MIN_ORG_DAILY_POOL)
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                    }
                    Text(
                        text = "$draftPool msgs/day",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    OutlinedButton(
                        onClick = {
                            AppHaptics.performHaptic(context)
                            draftPool = (draftPool + 14).coerceAtMost(HelpdeskConfig.MAX_ORG_DAILY_POOL)
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HelpdeskConfig.PRESET_ORG_POOLS.forEach { preset ->
                        FilterChip(
                            selected = draftPool == preset,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                draftPool = preset
                            },
                            label = {
                                val each = HelpdeskConfig.calculatePerUserDailyLimit(preset, totalUsersCount)
                                Text("$preset ($each/user)", fontSize = 11.sp)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    AppHaptics.performHaptic(context)
                    onSavePool(draftPool)
                }
            ) {
                Text("Save Quota")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun HelpdeskChatContent(
    target: ActiveChatTarget,
    currentRole: UserRoleType,
    currentUserId: Long,
    senderName: String,
    totalUsersCount: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val listState = rememberLazyListState()

    var pageLimit by remember(target.threadId) { mutableLongStateOf(HelpdeskConfig.DEFAULT_PAGE_LIMIT) }
    var messages by remember(target.threadId) { mutableStateOf<List<HelpdeskMessage>>(emptyList()) }
    var draftText by remember(target.threadId) { mutableStateOf("") }
    var selectedTopic by remember(target.threadId) { mutableStateOf(HelpdeskConfig.TOPICS.first()) }
    var isSending by remember { mutableStateOf(false) }

    val myRoleStr = if (currentRole == UserRoleType.ADMIN) HelpdeskConfig.ROLE_ADMIN else HelpdeskConfig.ROLE_EMPLOYEE
    val dailyLimit = FirebaseSyncManager.getDailyLimitForUsers(totalUsersCount)
    val remainingToday = FirebaseSyncManager.getRemainingMessagesToday(currentUserId, totalUsersCount)
    val isQuotaExhausted = remainingToday <= 0

    // Attach on-demand Firestore message listener ONLY while this chat is visible
    DisposableEffect(target.threadId, pageLimit) {
        FirebaseSyncManager.currentlyOpenChatThreadId = target.threadId
        val reg = FirebaseSyncManager.listenToHelpdeskMessages(
            threadId = target.threadId,
            limit = pageLimit
        ) { updatedMsgs ->
            messages = updatedMsgs
        }
        onDispose {
            reg.remove()
            if (FirebaseSyncManager.currentlyOpenChatThreadId == target.threadId) {
                FirebaseSyncManager.currentlyOpenChatThreadId = null
            }
        }
    }

    // Mark unread messages read (unless read-only audit) and scroll to newest
    LaunchedEffect(messages.size, target.threadId) {
        if (!target.isReadOnly) {
            FirebaseSyncManager.markHelpdeskThreadRead(target.threadId, currentUserId)
        }
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier) {
        // Message List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (target.threadType == HelpdeskConfig.TYPE_ADMIN_STAFF && currentRole == UserRoleType.EMPLOYEE)
                                        Icons.Default.AdminPanelSettings else Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (target.isReadOnly) "No Messages in This Thread"
                            else "Start Work Chat with ${target.title}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (target.isReadOnly)
                                "No peer messages have been sent yet."
                            else
                                "Keep messages brief and work-related (attendance, salary, or duty updates). You have $remainingToday/$dailyLimit messages left today.",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.size >= pageLimit) {
                        item(key = "load_older") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        pageLimit += HelpdeskConfig.DEFAULT_PAGE_LIMIT
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Load older messages", fontSize = 11.5.sp)
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = messages,
                        key = { index, msg -> msg.id.ifBlank { "${msg.timestamp}_$index" } }
                    ) { index, msg ->
                        val prevDay = if (index > 0) formatDayHeader(messages[index - 1].timestamp) else null
                        val curDay = formatDayHeader(msg.timestamp)
                        if (curDay != prevDay) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = curDay,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        // In read-only peer audit mode, align participant 0 left and participant 1 right
                        val isMine = if (target.isReadOnly) {
                            msg.senderId == target.participantIds.lastOrNull()
                        } else {
                            msg.senderId == currentUserId
                        }
                        HelpdeskMessageBubble(
                            message = msg,
                            isMine = isMine,
                            showSenderAlways = target.isReadOnly,
                            isDark = isDark
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (target.isReadOnly) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Admin Transparency View • Read-only staff conversation",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Topic selector + Visible Daily Limit Bar + Composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Always-visible Daily Quota Indicator right above chat bar
                    val quotaColor = when {
                        isQuotaExhausted -> MaterialTheme.colorScheme.error
                        remainingToday <= 5 -> Color(0xFFE65100)
                        else -> MaterialTheme.colorScheme.primary
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = quotaColor.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = quotaColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isQuotaExhausted)
                                        "Daily limit reached (0/$dailyLimit left)"
                                    else
                                        "$remainingToday / $dailyLimit messages left today",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = quotaColor
                                )
                            }
                            Text(
                                text = "Resets daily",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HelpdeskConfig.TOPICS.forEach { topic ->
                            FilterChip(
                                selected = selectedTopic == topic,
                                onClick = {
                                    AppHaptics.performHaptic(context)
                                    selectedTopic = topic
                                },
                                label = {
                                    Text(
                                        text = topic,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.height(30.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { incoming ->
                                if (incoming.length <= HelpdeskConfig.MAX_MESSAGE_LENGTH) {
                                    draftText = incoming
                                }
                            },
                            enabled = !isQuotaExhausted,
                            placeholder = {
                                Text(
                                    text = if (isQuotaExhausted)
                                        "Daily limit reached — resets tomorrow"
                                    else
                                        "Type a work message...",
                                    fontSize = 13.5.sp
                                )
                            },
                            supportingText = if (draftText.length > 350) {
                                { Text("${draftText.length}/${HelpdeskConfig.MAX_MESSAGE_LENGTH}", fontSize = 10.sp) }
                            } else null,
                            maxLines = 4,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        // Send button with live remaining counter directly underneath
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(bottom = if (draftText.length > 350) 14.dp else 0.dp)
                        ) {
                            FilledIconButton(
                                onClick = {
                                    val toSend = draftText.trim()
                                    if (toSend.isNotEmpty() && !isSending && !isQuotaExhausted) {
                                        AppHaptics.performHaptic(context)
                                        isSending = true
                                        val topicToSend = if (selectedTopic == "General") "" else selectedTopic
                                        FirebaseSyncManager.sendHelpdeskMessage(
                                            threadId = target.threadId,
                                            threadType = target.threadType,
                                            participantIds = target.participantIds,
                                            participantNames = target.participantNames,
                                            participantDesignations = target.participantDesignations,
                                            senderRole = myRoleStr,
                                            senderId = currentUserId,
                                            senderName = senderName,
                                            rawText = toSend,
                                            topic = topicToSend,
                                            totalUsersCount = totalUsersCount
                                        ) { ok ->
                                            isSending = false
                                            if (ok) {
                                                val preview = toSend.take(80) + if (toSend.length > 80) "..." else ""
                                                val peerTargetId = if (target.threadType == HelpdeskConfig.TYPE_ADMIN_STAFF) {
                                                    target.participantIds.firstOrNull { it != HelpdeskConfig.ADMIN_USER_ID }
                                                } else {
                                                    target.participantIds.firstOrNull { it != currentUserId }
                                                }
                                                val peerTargetName = peerTargetId?.let { target.participantNames[it.toString()] } ?: ""
                                                ActivityLogger.log(
                                                    context = context,
                                                    category = LogCategory.APPEAL_HELPDESK,
                                                    action = "Helpdesk Message Sent",
                                                    details = "${if (topicToSend.isNotBlank()) "[$topicToSend] " else ""}\"$preview\" (${target.title})",
                                                    actorRole = if (myRoleStr == HelpdeskConfig.ROLE_ADMIN) LogActorRole.ADMIN else LogActorRole.EMPLOYEE,
                                                    actorId = currentUserId,
                                                    actorName = senderName,
                                                    targetEmployeeId = peerTargetId?.takeIf { it > 0L },
                                                    targetEmployeeName = peerTargetName
                                                )
                                                draftText = ""
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    "Could not send message. Check connection or daily limit.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                },
                                enabled = draftText.isNotBlank() && !isSending && !isQuotaExhausted,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send Message",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "$remainingToday left",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = quotaColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpdeskMessageBubble(
    message: HelpdeskMessage,
    isMine: Boolean,
    showSenderAlways: Boolean = false,
    isDark: Boolean
) {
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primary
    } else {
        if (isDark) Color(0xFF1E293B) else MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            tonalElevation = if (isMine) 2.dp else 0.dp,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (!isMine || showSenderAlways) {
                    Text(
                        text = if (message.senderRole == HelpdeskConfig.ROLE_ADMIN) "Admin"
                        else message.senderName.ifBlank { "Employee" },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isMine) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                if (message.topic.isNotBlank() && message.topic != "General") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isMine) Color.White.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = message.topic,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = message.text,
                    fontSize = 13.5.sp,
                    color = textColor,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = formatMessageTime(message.timestamp),
                    fontSize = 10.sp,
                    color = metaColor,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

private fun formatMessageTime(ts: Long): String {
    if (ts <= 0L) return ""
    return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(ts))
}

private fun formatDayHeader(ts: Long): String {
    if (ts <= 0L) return "Today"
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    val now = Calendar.getInstance()
    return when {
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> "Today"
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) - 1 -> "Yesterday"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(ts))
    }
}

private fun formatThreadTime(ts: Long): String {
    if (ts <= 0L) return ""
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    val now = Calendar.getInstance()
    return if (cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
        cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
    ) {
        SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(ts))
    } else {
        SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(ts))
    }
}
