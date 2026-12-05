package com.uom.vvdmc.ntsc

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.HelpdeskConfig
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.pdf.PdfGenerator
import com.uom.vvdmc.ntsc.ui.components.ActivityLogsDialog
import com.uom.vvdmc.ntsc.ui.components.AppLockManager
import com.uom.vvdmc.ntsc.ui.components.AppLockSettingsDialog
import com.uom.vvdmc.ntsc.ui.components.AppUnlockScreen
import com.uom.vvdmc.ntsc.ui.components.CollegeProfileDialog
import com.uom.vvdmc.ntsc.ui.components.HapticSettingsDialog
import com.uom.vvdmc.ntsc.ui.components.LeftAppDrawer
import com.uom.vvdmc.ntsc.ui.components.MonthlySummaryDialog
import com.uom.vvdmc.ntsc.ui.components.SessionEditDialog
import com.uom.vvdmc.ntsc.ui.components.SplashScreen
import com.uom.vvdmc.ntsc.ui.screens.AdminHelpdeskDialog
import com.uom.vvdmc.ntsc.ui.screens.AttendanceFormScreen
import com.uom.vvdmc.ntsc.ui.screens.EmployeeDashboardScreen
import com.uom.vvdmc.ntsc.ui.screens.EmployeeHelpdeskScreen
import com.uom.vvdmc.ntsc.ui.screens.EmployeeListScreen
import com.uom.vvdmc.ntsc.ui.screens.LetterHeadScreen
import com.uom.vvdmc.ntsc.ui.screens.LoginScreen
import com.uom.vvdmc.ntsc.ui.screens.PaymentBillScreen
import com.uom.vvdmc.ntsc.ui.screens.ProfileScreen
import com.uom.vvdmc.ntsc.ui.theme.NonTeachingStaffChangesTheme
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.AppSettingsManager
import com.uom.vvdmc.ntsc.util.AppThemeMode
import com.uom.vvdmc.ntsc.util.AppUpdateManager
import com.uom.vvdmc.ntsc.util.AttendanceReminderHelper
import com.uom.vvdmc.ntsc.util.CacheHelper
import com.uom.vvdmc.ntsc.util.CollegeProfileManager
import com.uom.vvdmc.ntsc.util.CsvAndBackupHelper
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import com.uom.vvdmc.ntsc.util.LetterHeadPreferences
import com.uom.vvdmc.ntsc.util.PinSecurityHelper
import com.uom.vvdmc.ntsc.util.UserRoleType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class MainActivity : androidx.fragment.app.FragmentActivity() {

    private lateinit var db: StaffDatabase
    lateinit var backupRestoreLauncher: ActivityResultLauncher<String>
    lateinit var photoPickerLauncher: ActivityResultLauncher<String>
    lateinit var cameraPreviewLauncher: ActivityResultLauncher<Void?>
    lateinit var cameraPermissionLauncher: ActivityResultLauncher<String>
    lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>

    var onRestoreCompleted: (() -> Unit)? = null
    var onPhotoPicked: ((android.net.Uri) -> Unit)? = null
    var onCameraCaptured: ((android.graphics.Bitmap) -> Unit)? = null
    private var pendingCameraPermissionCallback: ((android.graphics.Bitmap) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableHighRefreshRate()
        enableEdgeToEdge()
        db = StaffDatabase(this)
        CoroutineScope(Dispatchers.IO).launch {
            CacheHelper.pruneStaleCache(this@MainActivity)
            AppUpdateManager.cleanupStaleApks(this@MainActivity)
        }
        ActivityLogger.restoreFromLocalBackupIfNeeded(this, db)
        AppSettingsManager.init(this)
        if (!BuildConfig.IS_ADMIN_APP && AppSettingsManager.isReminderEnabled) {
            AttendanceReminderHelper.scheduleReminder(
                this,
                AppSettingsManager.reminderHour,
                AppSettingsManager.reminderMinute
            )
        }
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
        } catch (_: Exception) {}

        backupRestoreLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val success = CsvAndBackupHelper.restoreDatabaseFromBackup(this@MainActivity, uri, db)
                        if (success) {
                            syncRestoredDataToCloud()
                        }
                        withContext(Dispatchers.Main) {
                            if (success) {
                                onRestoreCompleted?.invoke()
                                Toast.makeText(this@MainActivity, "Database restored & synced successfully!", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(this@MainActivity, "Failed to restore backup: invalid format", Toast.LENGTH_LONG).show()
                            }
                        }
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@MainActivity, "Restore error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }

        photoPickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                onPhotoPicked?.invoke(uri)
            }
        }

        cameraPreviewLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap != null) {
                onCameraCaptured?.invoke(bitmap)
            }
        }

        cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val pending = pendingCameraPermissionCallback
            pendingCameraPermissionCallback = null
            if (granted && pending != null) {
                onCameraCaptured = pending
                try {
                    cameraPreviewLauncher.launch(null)
                } catch (e: Exception) {
                    Toast.makeText(this, "Could not open camera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            } else if (!granted) {
                Toast.makeText(this, "Camera permission is required to take a profile photo", Toast.LENGTH_SHORT).show()
            }
        }

        notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Notification preference handled
        }

        setContent {
            val isDark = when (AppSettingsManager.currentThemeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            NonTeachingStaffChangesTheme(darkTheme = isDark) {
                MainApp(
                    db = db,
                    onRequestPostNotifications = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                this,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onLaunchRestore = { callback ->
                        onRestoreCompleted = callback
                        try {
                            backupRestoreLauncher.launch("*/*")
                        } catch (e: Exception) {
                            Toast.makeText(this, "Could not open file picker: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onLaunchPhotoPicker = { callback ->
                        onPhotoPicked = callback
                        try {
                            photoPickerLauncher.launch("image/*")
                        } catch (e: Exception) {
                            Toast.makeText(this, "Could not open photo picker: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onLaunchCamera = { callback ->
                        if (androidx.core.content.ContextCompat.checkSelfPermission(
                                this,
                                android.Manifest.permission.CAMERA
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            onCameraCaptured = callback
                            try {
                                cameraPreviewLauncher.launch(null)
                            } catch (e: Exception) {
                                Toast.makeText(this, "Could not open camera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            pendingCameraPermissionCallback = callback
                            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    }
                )
            }
        }
    }

    private fun syncRestoredDataToCloud() {
        val restoredEmployees = db.getAllEmployees()
        val restoredSessions = db.getAllSessions()
        if (restoredEmployees.isNotEmpty()) {
            FirebaseSyncManager.pushEmployees(restoredEmployees)
        }
        val sessionsWithEntries = restoredSessions.map { sess ->
            sess to db.getStaffAttendanceForSession(sess.id)
        }
        FirebaseSyncManager.replaceAllSessionsInCloud(
            validSessionIds = restoredSessions.map { it.id }.toSet(),
            sessionsWithEntries = sessionsWithEntries
        )
        restoredSessions.firstOrNull()?.let { firstSess ->
            FirebaseSyncManager.pushActiveSessionId(firstSess.id)
        }
        FirebaseSyncManager.pushCollegeProfile(CollegeProfileManager.getProfile(this))
        FirebaseSyncManager.pushLetterHeadConfig(LetterHeadPreferences.getConfig(this))
        ActivityLogger.log(
            context = this,
            category = LogCategory.SETTINGS_EXPORT,
            action = "Database Restored from Backup",
            details = "Restored ${restoredEmployees.size} staff & ${restoredSessions.size} sessions and synced to cloud"
        )
    }

    private fun enableHighRefreshRate() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                val currentDisplay = display
                if (currentDisplay != null) {
                    val maxMode = currentDisplay.supportedModes.maxByOrNull { it.refreshRate }
                    if (maxMode != null) {
                        val layoutParams = window.attributes
                        layoutParams.preferredDisplayModeId = maxMode.modeId
                        layoutParams.preferredRefreshRate = maxMode.refreshRate
                        window.attributes = layoutParams
                    }
                }
            } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                @Suppress("DEPRECATION")
                val currentDisplay = window.windowManager.defaultDisplay
                val maxMode = currentDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
                if (maxMode != null) {
                    val layoutParams = window.attributes
                    layoutParams.preferredDisplayModeId = maxMode.modeId
                    layoutParams.preferredRefreshRate = maxMode.refreshRate
                    window.attributes = layoutParams
                }
            }
        } catch (_: Exception) {
            // Fallback for custom OS or locked refresh rate hardware
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            db.close()
        } catch (_: Exception) {}
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(
    db: StaffDatabase,
    onRequestPostNotifications: () -> Unit = {},
    onLaunchRestore: (onSuccess: () -> Unit) -> Unit = {},
    onLaunchPhotoPicker: (onUriPicked: (android.net.Uri) -> Unit) -> Unit = {},
    onLaunchCamera: (onBitmapCaptured: (android.graphics.Bitmap) -> Unit) -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSplash by remember { mutableStateOf(true) }
    var isAppUnlocked by remember { mutableStateOf(!AppLockManager.isLockEnabled(context)) }

    var userRole by remember {
        mutableStateOf(
            when {
                BuildConfig.IS_ADMIN_APP && AppSettingsManager.currentUserRole == UserRoleType.ADMIN -> UserRoleType.ADMIN
                !BuildConfig.IS_ADMIN_APP && AppSettingsManager.currentUserRole == UserRoleType.EMPLOYEE -> UserRoleType.EMPLOYEE
                else -> UserRoleType.NONE
            }
        )
    }
    var loggedEmployeeId by remember { mutableStateOf(AppSettingsManager.currentEmployeeId) }

    var showLockSettingsDialog by remember { mutableStateOf(false) }
    var showSessionSettingsDialog by remember { mutableStateOf(false) }
    var showCollegeProfileDialog by remember { mutableStateOf(false) }
    var showHapticSettingsDialog by remember { mutableStateOf(false) }
    var showRestoreBackupAuthDialog by remember { mutableStateOf(false) }
    var pendingRestoreFile by remember { mutableStateOf<java.io.File?>(null) }
    var showColleagueDirectoryDialog by remember { mutableStateOf(false) }
    var showAdminProfileDialog by remember { mutableStateOf(false) }
    var showAppealsCenterDialog by remember { mutableStateOf(false) }
    var showAdminHelpdeskDialog by remember { mutableStateOf(false) }
    var showMonthlySummaryDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showPushAppUpdateDialog by remember { mutableStateOf(false) }
    var showExtrasForGeeksDialog by remember { mutableStateOf(false) }
    var isCheckingForUpdate by remember { mutableStateOf(false) }
    var updateCheckStatusTitle by remember { mutableStateOf<String?>(null) }
    var updateCheckStatusMessage by remember { mutableStateOf<String?>(null) }
    var dismissedOptionalUpdateVersionCode by remember { mutableStateOf(0L) }
    val installedVersionCode = remember { AppUpdateManager.getCurrentVersionCode(context) }
    val installedVersionName = remember { AppUpdateManager.getCurrentVersionName(context) }
    var helpdeskInitialEmployeeId by remember { mutableStateOf<Long?>(null) }
    var employeeHelpdeskInitialThreadId by remember { mutableStateOf<String?>(null) }
    var backgroundedAtMs by remember { mutableStateOf(0L) }
    var suppressNextBackgroundLock by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, userRole) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!suppressNextBackgroundLock && userRole == UserRoleType.ADMIN && AppLockManager.isLockEnabled(context)) {
                        backgroundedAtMs = System.currentTimeMillis()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    FirebaseSyncManager.refreshHelpdeskDateIfNeeded()
                    val awayMs = if (backgroundedAtMs > 0L) System.currentTimeMillis() - backgroundedAtMs else 0L
                    if (!suppressNextBackgroundLock &&
                        userRole == UserRoleType.ADMIN &&
                        AppLockManager.isLockEnabled(context) &&
                        awayMs >= AppLockManager.AUTO_RELOCK_TIMEOUT_MS
                    ) {
                        isAppUnlocked = false
                    }
                    backgroundedAtMs = 0L
                    suppressNextBackgroundLock = false
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var selectedTab by remember { mutableIntStateOf(0) }

    BackHandler(enabled = userRole != UserRoleType.NONE && drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }
    BackHandler(enabled = userRole != UserRoleType.NONE && !drawerState.isOpen && selectedTab != 0) {
        selectedTab = 0
    }

    var allSessions by remember { mutableStateOf<List<AttendanceSession>>(emptyList()) }
    var session by remember { mutableStateOf(AttendanceSession()) }
    var employees by remember { mutableStateOf<List<Employee>>(emptyList()) }
    var attendanceEntries by remember { mutableStateOf<List<StaffAttendanceEntry>>(emptyList()) }
    var pendingAppeals by remember { mutableStateOf<List<com.uom.vvdmc.ntsc.data.model.PaymentAppealItem>>(emptyList()) }
    var allSessionEntries by remember { mutableStateOf<Map<Long, List<StaffAttendanceEntry>>>(emptyMap()) }
    val employeeReorderMutex = remember { Mutex() }

    val loggedEmployee = remember(employees, loggedEmployeeId) {
        employees.firstOrNull { it.id == loggedEmployeeId }
    }

    LaunchedEffect(userRole, loggedEmployee, employees) {
        if (userRole == UserRoleType.EMPLOYEE &&
            employees.isNotEmpty() &&
            (loggedEmployee == null || !loggedEmployee.isActive)
        ) {
            userRole = UserRoleType.NONE
            AppSettingsManager.logout(context)
            Toast.makeText(
                context,
                "Your staff account was removed or updated. Please sign in again.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(userRole) {
        if (userRole != UserRoleType.NONE) {
            onRequestPostNotifications()
        }
    }

    suspend fun loadAllDataIntoState() {
        val currentSessionId = session.id
        var updatedEmployees: List<Employee> = emptyList()
        var updatedSessions: List<AttendanceSession> = emptyList()
        var activeSession = AttendanceSession()
        var sessionMap: Map<Long, List<StaffAttendanceEntry>> = emptyMap()
        var entries: List<StaffAttendanceEntry> = emptyList()
        var appeals: List<com.uom.vvdmc.ntsc.data.model.PaymentAppealItem> = emptyList()

        withContext(Dispatchers.IO) {
            updatedEmployees = db.getAllEmployees()
            updatedSessions = db.getAllSessions()
            activeSession = if (updatedSessions.isNotEmpty()) {
                updatedSessions.firstOrNull { it.id == currentSessionId } ?: updatedSessions.first()
            } else {
                AttendanceSession()
            }
            sessionMap = updatedSessions.associateBy({ it.id }) { sess ->
                db.getStaffAttendanceForSession(sess.id)
            }
            entries = sessionMap[activeSession.id] ?: db.getStaffAttendanceForSession(activeSession.id)
            appeals = db.getAllPendingAppeals()
        }

        employees = updatedEmployees
        allSessions = updatedSessions
        allSessionEntries = sessionMap
        session = activeSession
        attendanceEntries = entries
        pendingAppeals = appeals
    }

    fun reloadData() {
        coroutineScope.launch {
            loadAllDataIntoState()
        }
    }

    fun handleToggleSessionPaidStatus(sessId: Long, isPaid: Boolean) {
        val targetSess = allSessions.firstOrNull { it.id == sessId } ?: session
        if (isPaid) {
            val cal = java.util.Calendar.getInstance()
            val dpd = android.app.DatePickerDialog(
                context,
                { _, yr, mo, dy ->
                    val selectedCal = java.util.Calendar.getInstance()
                    selectedCal.set(yr, mo, dy)
                    val pDate = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH).format(selectedCal.time)
                    coroutineScope.launch {
                        withContext(Dispatchers.IO) {
                            db.updateSessionPaidStatus(sessId, true, pDate)
                            val targetEntries = db.getStaffAttendanceForSession(sessId)
                            val updated = targetSess.copy(isPaid = true, paidDate = pDate, isLocked = true)
                            if (session.id == sessId) {
                                session = updated
                            }
                            FirebaseSyncManager.pushSession(updated, targetEntries)
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SESSION,
                                action = "Session Marked PAID",
                                details = "Payment settled on $pDate",
                                session = updated
                            )
                        }
                        reloadData()
                    }
                },
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH),
                cal.get(java.util.Calendar.DAY_OF_MONTH)
            )
            dpd.setTitle("Select Payment Date")
            dpd.show()
        } else {
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    db.updateSessionPaidStatus(sessId, false, "")
                    val targetEntries = db.getStaffAttendanceForSession(sessId).map { entry ->
                        val cleaned = entry.dailyStatus.toMutableMap().apply {
                            remove(StaffAttendanceEntry.APPEAL_NOTE_KEY)
                            remove("__APPEAL_NOTE__")
                            remove(StaffAttendanceEntry.APPEAL_RESOLVED_KEY)
                        }
                        entry.copy(dailyStatus = cleaned)
                    }.also { db.saveStaffAttendance(sessId, it) }
                    val updated = targetSess.copy(isPaid = false, paidDate = "", isLocked = false)
                    if (session.id == sessId) {
                        session = updated
                        attendanceEntries = targetEntries
                    }
                    FirebaseSyncManager.pushSession(updated, targetEntries)
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.SESSION,
                        action = "Session Marked UNPAID",
                        details = "Reverted to Unpaid/Pending and cleared appeals",
                        session = updated
                    )
                }
                reloadData()
            }
        }
    }

    fun handleLogoutAllDevices() {
        when (userRole) {
            UserRoleType.ADMIN -> {
                FirebaseSyncManager.revokeAllAdminSessions()
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.AUTH_SECURITY,
                    action = "Admin Logged Out All Devices",
                    details = "Admin signed out of all active Admin devices",
                    actorRole = LogActorRole.ADMIN,
                    actorId = -1L,
                    actorName = "Admin"
                )
                showLockSettingsDialog = false
                showAdminProfileDialog = false
                AppSettingsManager.logout(context)
                userRole = UserRoleType.NONE
                Toast.makeText(context, "Signed out of all Admin devices", Toast.LENGTH_LONG).show()
            }
            UserRoleType.EMPLOYEE -> {
                val emp = loggedEmployee
                if (emp != null) {
                    FirebaseSyncManager.revokeEmployeeSessions(emp.id)
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.AUTH_SECURITY,
                        action = "Employee Logged Out All Devices",
                        details = "${emp.name} signed out of all devices",
                        actorRole = LogActorRole.EMPLOYEE,
                        actorId = emp.id,
                        actorName = emp.name,
                        targetEmployee = emp
                    )
                    AppSettingsManager.logout(context)
                    userRole = UserRoleType.NONE
                    Toast.makeText(context, "Signed out of all devices for ${emp.cleanName}", Toast.LENGTH_LONG).show()
                }
            }
            UserRoleType.NONE -> {}
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val existingSessions = db.getAllSessions()
            if (existingSessions.isEmpty()) {
                val autoWeek = IndianTimeHelper.getCurrentWeekInfo()
                val newSess = AttendanceSession(
                    title = autoWeek.title,
                    monthYear = autoWeek.monthYear,
                    dateColumns = autoWeek.dateColumns,
                    dayNames = autoWeek.dayNames,
                    sundayDate = autoWeek.sundayDate
                )
                val newId = db.createSessionWithCarriedEmployees(newSess)
                val entries = db.getStaffAttendanceForSession(newId)
                FirebaseSyncManager.pushSession(newSess.copy(id = newId), entries)
            }
        }
        loadAllDataIntoState()
        FirebaseSyncManager.startRealtimeSync(
            context = context,
            db = db,
            onActiveSessionChanged = { activeSessionId ->
                val activeSess = allSessions.firstOrNull { it.id == activeSessionId }
                if (activeSess != null && session.id != activeSessionId) {
                    coroutineScope.launch {
                        val entries = withContext(Dispatchers.IO) {
                            db.getStaffAttendanceForSession(activeSess.id)
                        }
                        session = activeSess
                        attendanceEntries = entries
                    }
                }
            },
            onSessionRevoked = { revokedRole, revokedEmpId ->
                val matchesCurrent = when (revokedRole) {
                    UserRoleType.ADMIN -> userRole == UserRoleType.ADMIN
                    UserRoleType.EMPLOYEE -> userRole == UserRoleType.EMPLOYEE && loggedEmployeeId == revokedEmpId
                    UserRoleType.NONE -> false
                }
                if (matchesCurrent) {
                    val empSnapshot = if (revokedRole == UserRoleType.EMPLOYEE) loggedEmployee else null
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.AUTH_SECURITY,
                        action = "Session Signed Out Remotely",
                        details = "Signed out because Log Out All Devices was triggered",
                        actorRole = if (revokedRole == UserRoleType.ADMIN) LogActorRole.ADMIN else LogActorRole.EMPLOYEE,
                        actorId = empSnapshot?.id ?: -1L,
                        actorName = empSnapshot?.name ?: "Admin",
                        targetEmployee = empSnapshot
                    )
                    showLockSettingsDialog = false
                    showAdminProfileDialog = false
                    AppSettingsManager.logout(context)
                    userRole = UserRoleType.NONE
                    Toast.makeText(
                        context,
                        "Signed out because password/sessions were reset on another device.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            onDataChanged = {
                reloadData()
            }
        )
    }

    LaunchedEffect(userRole, loggedEmployee?.id) {
        FirebaseSyncManager.startHelpdeskSync(
            context = context,
            userRole = userRole,
            employeeId = loggedEmployee?.id
        )
        FirebaseSyncManager.startAuditLogsSync(
            context = context,
            db = db,
            userRole = userRole
        )
    }

    val adminUnreadHelpdeskCount = FirebaseSyncManager.helpdeskThreads
        .filter { it.threadType == HelpdeskConfig.TYPE_ADMIN_STAFF }
        .sumOf { it.unreadFor(HelpdeskConfig.ADMIN_USER_ID) }
    val employeeUnreadHelpdeskCount = run {
        val empId = loggedEmployee?.id ?: -1L
        if (empId > 0L) {
            FirebaseSyncManager.helpdeskThreads.sumOf { it.unreadFor(empId) }
        } else {
            0
        }
    }

    if (showSplash) {
        SplashScreen(
            onFinishSplash = {
                showSplash = false
                isAppUnlocked = !AppLockManager.isLockEnabled(context)
            }
        )
        return
    }

    if (!isAppUnlocked && userRole == UserRoleType.ADMIN) {
        AppUnlockScreen(
            onUnlocked = {
                isAppUnlocked = true
            }
        )
        return
    }

    // LOGIN SCREEN VIEW
    if (userRole == UserRoleType.NONE) {
        LoginScreen(
            employees = employees.filter { it.isActive },
            isAdminApp = BuildConfig.IS_ADMIN_APP,
            onAdminLoginSuccess = {
                if (!BuildConfig.IS_ADMIN_APP) return@LoginScreen
                isAppUnlocked = true
                backgroundedAtMs = 0L
                userRole = UserRoleType.ADMIN
                AppSettingsManager.setUserRole(
                    context = context,
                    role = UserRoleType.ADMIN,
                    seenRevokeToken = FirebaseSyncManager.currentAdminRevokeToken
                )
                selectedTab = 0
                reloadData()
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.AUTH_SECURITY,
                    action = "Admin Signed In",
                    details = "Administrator logged into management portal",
                    actorRole = LogActorRole.ADMIN,
                    actorId = -1L,
                    actorName = "Admin"
                )
            },
            onEmployeeLoginSuccess = { selectedEmp ->
                if (BuildConfig.IS_ADMIN_APP) return@LoginScreen
                userRole = UserRoleType.EMPLOYEE
                loggedEmployeeId = selectedEmp.id
                AppSettingsManager.setUserRole(
                    context = context,
                    role = UserRoleType.EMPLOYEE,
                    employeeId = selectedEmp.id,
                    seenRevokeToken = FirebaseSyncManager.getEmployeeRevokeToken(selectedEmp.id)
                )
                selectedTab = 0
                reloadData()
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.AUTH_SECURITY,
                    action = "Employee Signed In",
                    details = "${selectedEmp.name} (${selectedEmp.designation}) signed in",
                    actorRole = LogActorRole.EMPLOYEE,
                    actorId = selectedEmp.id,
                    actorName = selectedEmp.name,
                    targetEmployee = selectedEmp
                )
            }
        )
        val remoteUpdateOnLogin = FirebaseSyncManager.latestAppUpdateForCurrentApp()
        if (remoteUpdateOnLogin != null &&
            remoteUpdateOnLogin.isNewerThan(installedVersionCode) &&
            ((remoteUpdateOnLogin.isMandatory && !BuildConfig.IS_ADMIN_APP) ||
                dismissedOptionalUpdateVersionCode != remoteUpdateOnLogin.versionCode)
        ) {
            com.uom.vvdmc.ntsc.ui.components.ClientAppUpdateDialog(
                updateConfig = remoteUpdateOnLogin,
                currentVersionCode = installedVersionCode,
                currentVersionName = installedVersionName,
                isAdminUser = BuildConfig.IS_ADMIN_APP,
                onSuppressNextLock = { suppressNextBackgroundLock = true },
                onDismissOptional = {
                    dismissedOptionalUpdateVersionCode = remoteUpdateOnLogin.versionCode
                }
            )
        }
        return
    }

    // MAIN APP NAVIGATION DRAWER (Sliding from Left Overlay)
    LeftAppDrawer(
        drawerState = drawerState,
        userRole = userRole,
        currentEmployee = loggedEmployee,
        selectedTab = selectedTab,
        onSelectTab = { tab ->
            selectedTab = tab
            coroutineScope.launch { drawerState.close() }
        },
        onOpenProfileAndSettings = {
            coroutineScope.launch { drawerState.close() }
            if (userRole == UserRoleType.ADMIN) {
                showAdminProfileDialog = true
            } else {
                selectedTab = 2 // Employee Profile Tab
            }
        },
        onOpenSessionSettings = {
            coroutineScope.launch { drawerState.close() }
            showSessionSettingsDialog = true
        },
        onOpenCollegeProfile = {
            coroutineScope.launch { drawerState.close() }
            showCollegeProfileDialog = true
        },
        onPrintAndShare = {
            coroutineScope.launch { drawerState.close() }
            if (attendanceEntries.isNotEmpty()) {
                val sessSnapshot = session
                val entriesSnapshot = attendanceEntries
                coroutineScope.launch {
                    val pdf = withContext(Dispatchers.IO) {
                        PdfGenerator.generateFinalizedBundlePdf(context, sessSnapshot, entriesSnapshot)
                    }
                    ActivityLogger.log(
                        context = context,
                        category = LogCategory.SETTINGS_EXPORT,
                        action = "Finalized All-Docs PDF Exported",
                        details = "Exported combined Cover Letter + Staff Bill + Attendance PDF from menu (${entriesSnapshot.size} staff)",
                        session = sessSnapshot
                    )
                    PdfGenerator.sharePdf(context, pdf)
                }
            } else {
                Toast.makeText(context, "No staff attendance entries available", Toast.LENGTH_SHORT).show()
            }
        },
        onExportAttendanceCsv = {
            coroutineScope.launch { drawerState.close() }
            val sessSnapshot = session
            val entriesSnapshot = attendanceEntries
            coroutineScope.launch {
                val file = withContext(Dispatchers.IO) {
                    CsvAndBackupHelper.exportAttendanceToCsv(context, sessSnapshot, entriesSnapshot)
                }
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.SETTINGS_EXPORT,
                    action = "Attendance CSV Exported",
                    details = "Exported attendance CSV (${entriesSnapshot.size} staff)",
                    session = sessSnapshot
                )
                PdfGenerator.sharePdf(context, file)
            }
        },
        onExportBackup = {
            coroutineScope.launch { drawerState.close() }
            coroutineScope.launch {
                val file = withContext(Dispatchers.IO) {
                    CsvAndBackupHelper.exportDatabaseBackup(context, db)
                }
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.SETTINGS_EXPORT,
                    action = "Database Backup Exported",
                    details = "Created backup ${file.name}"
                )
                PdfGenerator.sharePdf(context, file)
            }
        },
        onRestoreBackup = {
            coroutineScope.launch { drawerState.close() }
            pendingRestoreFile = null
            showRestoreBackupAuthDialog = true
        },
        onRestoreFromBackupFile = { file ->
            coroutineScope.launch { drawerState.close() }
            pendingRestoreFile = file
            showRestoreBackupAuthDialog = true
        },
        onOpenLockMechanism = {
            coroutineScope.launch { drawerState.close() }
            showLockSettingsDialog = true
        },
        onOpenAppealsCenter = {
            coroutineScope.launch { drawerState.close() }
            showAppealsCenterDialog = true
        },
        pendingAppealsCount = pendingAppeals.size,
        onOpenHelpdesk = {
            coroutineScope.launch { drawerState.close() }
            if (userRole == UserRoleType.ADMIN) {
                helpdeskInitialEmployeeId = null
                showAdminHelpdeskDialog = true
            } else {
                employeeHelpdeskInitialThreadId = null
                selectedTab = 1
            }
        },
        unreadHelpdeskCount = if (userRole == UserRoleType.ADMIN) adminUnreadHelpdeskCount else employeeUnreadHelpdeskCount,
        onOpenMonthlySummary = {
            coroutineScope.launch { drawerState.close() }
            showMonthlySummaryDialog = true
        },
        onOpenLogs = {
            coroutineScope.launch { drawerState.close() }
            showLogsDialog = true
        },
        onOpenHapticSettings = {
            coroutineScope.launch { drawerState.close() }
            showHapticSettingsDialog = true
        },
        onOpenColleagueDirectory = {
            coroutineScope.launch { drawerState.close() }
            showColleagueDirectoryDialog = true
        },
        onManualCloudSync = {
            coroutineScope.launch { drawerState.close() }
            FirebaseSyncManager.manualSyncAll(context, db) { success ->
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.SETTINGS_EXPORT,
                    action = if (success) "Manual Cloud Sync Completed" else "Manual Cloud Sync Offline",
                    details = if (success) "Synced all staff, sessions, settings & local log backups" else "Queued locally while offline"
                )
                if (success) {
                    Toast.makeText(context, "All data synced with Cloud Firebase!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Saved locally. Syncing will resume when online.", Toast.LENGTH_SHORT).show()
                }
            }
        },
        onClearCache = {
            coroutineScope.launch { drawerState.close() }
            CacheHelper.clearCache(context, showToast = true)
            ActivityLogger.log(
                context = context,
                category = LogCategory.SETTINGS_EXPORT,
                action = "App Cache Cleared",
                details = "Temporary cache files cleared by user"
            )
        },
        onCheckForUpdates = {
            coroutineScope.launch { drawerState.close() }
            isCheckingForUpdate = true
            updateCheckStatusTitle = null
            updateCheckStatusMessage = null
            FirebaseSyncManager.checkForAppUpdate { remoteUpdate, errorMsg ->
                isCheckingForUpdate = false
                if (remoteUpdate != null && remoteUpdate.isNewerThan(installedVersionCode)) {
                    dismissedOptionalUpdateVersionCode = 0L
                } else if (errorMsg != null) {
                    updateCheckStatusTitle = "Update Check Failed"
                    updateCheckStatusMessage = errorMsg
                } else {
                    updateCheckStatusTitle = "You're Up to Date"
                    updateCheckStatusMessage = "Installed: v$installedVersionName (Build $installedVersionCode)\nNo newer update is currently available."
                }
            }
        },
        onOpenPushAppUpdate = {
            coroutineScope.launch { drawerState.close() }
            showPushAppUpdateDialog = true
        },
        onOpenExtrasForGeeks = {
            coroutineScope.launch { drawerState.close() }
            showExtrasForGeeksDialog = true
        },
        onLogout = {
            coroutineScope.launch { drawerState.close() }
            val signingOutRole = if (userRole == UserRoleType.ADMIN) LogActorRole.ADMIN else LogActorRole.EMPLOYEE
            val signingOutId = if (userRole == UserRoleType.ADMIN) -1L else (loggedEmployee?.id ?: -1L)
            val signingOutName = if (userRole == UserRoleType.ADMIN) "Admin" else (loggedEmployee?.name ?: "Employee")
            ActivityLogger.log(
                context = context,
                category = LogCategory.AUTH_SECURITY,
                action = "Signed Out",
                details = "$signingOutName signed out / switched account",
                actorRole = signingOutRole,
                actorId = signingOutId,
                actorName = signingOutName,
                targetEmployee = if (userRole == UserRoleType.EMPLOYEE) loggedEmployee else null
            )
            userRole = UserRoleType.NONE
            AppSettingsManager.logout(context)
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    if (userRole == UserRoleType.ADMIN) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 0
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = "Attendance Form") },
                            label = { Text("Attendance") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 1
                            },
                            icon = { Icon(Icons.Default.Payments, contentDescription = "Staff Bill") },
                            label = { Text("Staff Bill") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 2
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.Article, contentDescription = "Letter Head") },
                            label = { Text("Letter Head") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 3
                            },
                            icon = { Icon(Icons.Default.People, contentDescription = "Staff Directory") },
                            label = { Text("Staff Details") }
                        )
                    } else {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 0
                            },
                            icon = { Icon(Icons.Default.EventAvailable, contentDescription = "Duty & Salary") },
                            label = { Text("My Duty") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 1
                            },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (employeeUnreadHelpdeskCount > 0) {
                                            Badge {
                                                Text(employeeUnreadHelpdeskCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Work Helpdesk")
                                }
                            },
                            label = { Text("Helpdesk") }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = {
                                AppHaptics.performHaptic(context)
                                selectedTab = 2
                            },
                            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                            label = { Text("Profile") }
                        )
                    }
                }
            }
        ) { innerPadding ->
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width } + fadeOut()
                        )
                    }.using(SizeTransform(clip = false))
                },
                label = "tab_content_transition"
            ) { currentTab ->
                if (userRole == UserRoleType.ADMIN) {
                    when (currentTab) {
                        2 -> {
                            LetterHeadScreen(
                                session = session,
                                sessions = allSessions,
                                entries = attendanceEntries,
                                allSessionEntries = allSessionEntries,
                                onSelectSession = { selected ->
                                    session = selected
                                    attendanceEntries = db.getStaffAttendanceForSession(selected.id)
                                    FirebaseSyncManager.pushActiveSessionId(selected.id)
                                },
                                onCreateNewSession = { newSession ->
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            CsvAndBackupHelper.autoBackupToVvdcFolder(context, db)
                                            val newId = db.createSessionWithCarriedEmployees(newSession)
                                            val freshSessions = db.getAllSessions()
                                            allSessions = freshSessions
                                            val active = freshSessions.firstOrNull { it.id == newId } ?: freshSessions.first()
                                            session = active
                                            val entries = db.getStaffAttendanceForSession(active.id)
                                            attendanceEntries = entries
                                            FirebaseSyncManager.pushSession(active, entries)
                                            FirebaseSyncManager.pushActiveSessionId(active.id)
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Week Session Created",
                                                details = "Created week ${IndianTimeHelper.formatSessionWeekRange(active)} (${active.monthYear})",
                                                session = active
                                            )
                                        }
                                    }
                                },
                                onDeleteSession = { sessId ->
                                    val targetSess = allSessions.firstOrNull { it.id == sessId }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.deleteSession(sessId)
                                            FirebaseSyncManager.deleteSession(sessId)
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SESSION,
                                            action = "Week Session Deleted",
                                            details = "Deleted week ${targetSess?.let { IndianTimeHelper.formatSessionWeekRange(it) } ?: "#$sessId"}",
                                            session = targetSess,
                                            sessionId = sessId
                                        )
                                        reloadData()
                                    }
                                },
                                onUpdateEmployee = { updatedEmp ->
                                    val prevEmp = employees.firstOrNull { it.id == updatedEmp.id }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.updateEmployee(updatedEmp)
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.STAFF,
                                            action = "Staff Marathi Name Updated",
                                            details = "Marathi name: '${prevEmp?.customMarathiName ?: ""}' -> '${updatedEmp.customMarathiName}'",
                                            targetEmployee = updatedEmp
                                        )
                                        reloadData()
                                    }
                                },
                                onOpenMenu = {
                                    coroutineScope.launch { drawerState.open() }
                                },
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            )
                        }
                        0 -> {
                            AttendanceFormScreen(
                                session = session,
                                sessions = allSessions,
                                entries = attendanceEntries,
                                allSessionEntries = allSessionEntries,
                                allEmployees = employees,
                                pendingAppealsCount = pendingAppeals.size,
                                onOpenAppealsCenter = { showAppealsCenterDialog = true },
                                unreadHelpdeskCount = adminUnreadHelpdeskCount,
                                onOpenHelpdesk = {
                                    helpdeskInitialEmployeeId = null
                                    showAdminHelpdeskDialog = true
                                },
                                onOpenExtrasForGeeks = { showExtrasForGeeksDialog = true },
                                onSelectSession = { selected ->
                                    session = selected
                                    attendanceEntries = db.getStaffAttendanceForSession(selected.id)
                                    FirebaseSyncManager.pushActiveSessionId(selected.id)
                                },
                                onCreateNewSession = { newSession ->
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            CsvAndBackupHelper.autoBackupToVvdcFolder(context, db)
                                            val newId = db.createSessionWithCarriedEmployees(newSession)
                                            val freshSessions = db.getAllSessions()
                                            allSessions = freshSessions
                                            val active = freshSessions.firstOrNull { it.id == newId } ?: freshSessions.first()
                                            session = active
                                            val entries = db.getStaffAttendanceForSession(active.id)
                                            attendanceEntries = entries
                                            FirebaseSyncManager.pushSession(active, entries)
                                            FirebaseSyncManager.pushActiveSessionId(active.id)
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Week Session Created",
                                                details = "Created week ${IndianTimeHelper.formatSessionWeekRange(active)} (${active.monthYear})",
                                                session = active
                                            )
                                        }
                                    }
                                },
                                onDeleteSession = { sessId ->
                                    val targetSess = allSessions.firstOrNull { it.id == sessId }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.deleteSession(sessId)
                                            FirebaseSyncManager.deleteSession(sessId)
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.SESSION,
                                            action = "Week Session Deleted",
                                            details = "Deleted week ${targetSess?.let { IndianTimeHelper.formatSessionWeekRange(it) } ?: "#$sessId"}",
                                            session = targetSess,
                                            sessionId = sessId
                                        )
                                        reloadData()
                                    }
                                },
                                onUpdateSession = { updatedSession ->
                                    val prevSession = session
                                    if (session.id == updatedSession.id) {
                                        session = updatedSession
                                    }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.updateSession(updatedSession)
                                            val recalculated = attendanceEntries.map { entry ->
                                                val newDays = StaffDatabase.calculateAttendedDays(
                                                    dailyStatus = entry.dailyStatus,
                                                    dateColumns = updatedSession.dateColumns,
                                                    holidayDates = updatedSession.holidayDates
                                                )
                                                entry.copy(daysAttended = newDays)
                                            }
                                            db.saveStaffAttendance(updatedSession.id, recalculated)
                                            FirebaseSyncManager.pushSession(updatedSession, recalculated)
                                        }
                                        val addedHolidays = updatedSession.holidayDates - prevSession.holidayDates.toSet()
                                        val removedHolidays = prevSession.holidayDates - updatedSession.holidayDates.toSet()
                                        if (addedHolidays.isNotEmpty() || removedHolidays.isNotEmpty()) {
                                            val diffParts = buildList {
                                                if (addedHolidays.isNotEmpty()) add("Marked Holiday: ${addedHolidays.joinToString(", ")}")
                                                if (removedHolidays.isNotEmpty()) add("Removed Holiday: ${removedHolidays.joinToString(", ")}")
                                            }.joinToString(" | ")
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.ATTENDANCE,
                                                action = "Holiday Dates Updated",
                                                details = diffParts,
                                                session = updatedSession
                                            )
                                        } else if (updatedSession.isAttendanceLocked != prevSession.isAttendanceLocked) {
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.ATTENDANCE,
                                                action = if (updatedSession.isAttendanceLocked) "Attendance Locked" else "Attendance Unlocked",
                                                details = "Attendance ${if (updatedSession.isAttendanceLocked) "locked" else "unlocked"} for ${IndianTimeHelper.formatSessionWeekRange(updatedSession)}",
                                                session = updatedSession
                                            )
                                        } else if (updatedSession.dailyPayRate != prevSession.dailyPayRate) {
                                            val prevRate = prevSession.dailyPayRate?.let { "Rs.${it.toInt()}/day" } ?: "Staff Default"
                                            val newRate = updatedSession.dailyPayRate?.let { "Rs.${it.toInt()}/day" } ?: "Staff Default"
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Weekly Daily Pay Rate Updated",
                                                details = "Daily pay rate: $prevRate -> $newRate",
                                                session = updatedSession
                                            )
                                        } else {
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Session Details Updated",
                                                details = "Updated ${updatedSession.monthYear} (${updatedSession.dateColumns.joinToString(",")})",
                                                session = updatedSession
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onUpdateSessionEmployees = { selectedList ->
                                    val targetSess = session
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.setSessionEmployees(targetSess.id, selectedList)
                                            val refreshedEntries = db.getStaffAttendanceForSession(targetSess.id)
                                            FirebaseSyncManager.pushSession(targetSess, refreshedEntries)
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Week Staff List Updated",
                                                details = "${selectedList.size} staff assigned to ${IndianTimeHelper.formatSessionWeekRange(targetSess)}",
                                                session = targetSess
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onUpdateDays = { staffIndex, newDays ->
                                    val updatedList = attendanceEntries.toMutableList()
                                    if (staffIndex in updatedList.indices) {
                                        val cur = updatedList[staffIndex]
                                        val oldDays = cur.daysAttended
                                        val updatedEntry = cur.copy(daysAttended = newDays)
                                        updatedList[staffIndex] = updatedEntry
                                        attendanceEntries = updatedList

                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.ATTENDANCE,
                                            action = "Attended Days Adjusted",
                                            details = "Days attended: $oldDays -> $newDays",
                                            targetEmployee = cur.employee,
                                            session = session
                                        )

                                        coroutineScope.launch(Dispatchers.IO) {
                                            db.saveStaffAttendance(session.id, updatedList)
                                            FirebaseSyncManager.pushEmployeeSessionEntry(session, updatedEntry)
                                        }
                                    }
                                },
                                onUpdateDailyStatus = { staffIndex, date, newStatus ->
                                    val updatedList = attendanceEntries.toMutableList()
                                    if (staffIndex in updatedList.indices) {
                                        val cur = updatedList[staffIndex]
                                        val oldStatus = cur.dailyStatus[date] ?: "Unmarked"
                                        val oldDays = cur.daysAttended
                                        val newMap = cur.dailyStatus.toMutableMap()
                                        val finalSt = if (newStatus.isEmpty()) {
                                            newMap.remove(date)
                                            "Unmarked"
                                        } else {
                                            val normalized = if (!newStatus.endsWith(":F")) "$newStatus:F" else newStatus
                                            newMap[date] = normalized
                                            normalized
                                        }

                                        val finalDays = StaffDatabase.calculateAttendedDays(
                                            dailyStatus = newMap,
                                            dateColumns = session.dateColumns,
                                            holidayDates = session.holidayDates
                                        )
                                        val updatedEntry = cur.copy(daysAttended = finalDays, dailyStatus = newMap)
                                        updatedList[staffIndex] = updatedEntry
                                        attendanceEntries = updatedList

                                        val dateIdx = session.dateColumns.indexOf(date)
                                        val dayLabel = if (dateIdx in session.dayNames.indices) " (${session.dayNames[dateIdx]})" else ""
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.ATTENDANCE,
                                            action = "Attendance Edited by Admin",
                                            details = "Date $date$dayLabel: $oldStatus -> $finalSt | Total Days: $oldDays -> $finalDays",
                                            targetEmployee = cur.employee,
                                            session = session
                                        )

                                        coroutineScope.launch(Dispatchers.IO) {
                                            db.saveStaffAttendance(session.id, updatedList)
                                            FirebaseSyncManager.pushEmployeeSessionEntry(session, updatedEntry)
                                        }
                                    }
                                },
                                onBatchUpdateEntries = { updatedList ->
                                    val previousList = attendanceEntries
                                    attendanceEntries = updatedList
                                    val changedSummary = updatedList.mapIndexedNotNull { i, item ->
                                        val prev = previousList.getOrNull(i)
                                        if (prev == null || prev.daysAttended != item.daysAttended || prev.dailyStatus != item.dailyStatus) {
                                            "${item.employee.cleanName}: ${prev?.daysAttended ?: 0}->${item.daysAttended}"
                                        } else null
                                    }
                                    ActivityLogger.log(
                                        context = context,
                                        category = LogCategory.ATTENDANCE,
                                        action = "Batch Attendance Marked (All Present)",
                                        details = "Updated ${changedSummary.size} staff (${changedSummary.take(4).joinToString(", ")}${if (changedSummary.size > 4) "..." else ""})",
                                        session = session
                                    )
                                    coroutineScope.launch(Dispatchers.IO) {
                                        db.saveStaffAttendance(session.id, updatedList)
                                        FirebaseSyncManager.pushSession(session, updatedList)
                                    }
                                    coroutineScope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = "Attendance batch updated",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            attendanceEntries = previousList
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.ATTENDANCE,
                                                action = "Batch Attendance Undone",
                                                details = "Reverted batch attendance update via Undo",
                                                session = session
                                            )
                                            withContext(Dispatchers.IO) {
                                                db.saveStaffAttendance(session.id, previousList)
                                                FirebaseSyncManager.pushSession(session, previousList)
                                            }
                                        }
                                    }
                                },
                                onSaveEmployee = { updatedEmp ->
                                    val prevEmp = employees.firstOrNull { it.id == updatedEmp.id }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.updateEmployee(updatedEmp)
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                        }
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.STAFF,
                                            action = "Staff Details Updated",
                                            details = describeEmployeeDiff(prevEmp, updatedEmp),
                                            targetEmployee = updatedEmp,
                                            session = session
                                        )
                                        reloadData()
                                    }
                                },
                                onToggleSessionPaidStatus = { sessId, isPaid ->
                                    handleToggleSessionPaidStatus(sessId, isPaid)
                                },
                                onOpenMenu = {
                                    coroutineScope.launch { drawerState.open() }
                                },
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            )
                        }
                        1 -> {
                            PaymentBillScreen(
                                session = session,
                                sessions = allSessions,
                                entries = attendanceEntries,
                                allSessionEntries = allSessionEntries,
                                pendingAppealsCount = pendingAppeals.size,
                                onOpenAppealsCenter = { showAppealsCenterDialog = true },
                                unreadHelpdeskCount = adminUnreadHelpdeskCount,
                                onOpenHelpdesk = {
                                    helpdeskInitialEmployeeId = null
                                    showAdminHelpdeskDialog = true
                                },
                                onOpenMonthlySummary = { showMonthlySummaryDialog = true },
                                onSelectSession = { selected ->
                                    session = selected
                                    attendanceEntries = db.getStaffAttendanceForSession(selected.id)
                                    FirebaseSyncManager.pushActiveSessionId(selected.id)
                                },
                                onCreateNewSession = { newSession ->
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            CsvAndBackupHelper.autoBackupToVvdcFolder(context, db)
                                            val newId = db.createSessionWithCarriedEmployees(newSession)
                                            val freshSessions = db.getAllSessions()
                                            allSessions = freshSessions
                                            val active = freshSessions.firstOrNull { it.id == newId } ?: freshSessions.first()
                                            session = active
                                            val entries = db.getStaffAttendanceForSession(active.id)
                                            attendanceEntries = entries
                                            FirebaseSyncManager.pushSession(active, entries)
                                            FirebaseSyncManager.pushActiveSessionId(active.id)
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "New Week Session Created",
                                                details = "Created week ${IndianTimeHelper.formatSessionWeekRange(active)} (${active.monthYear}) with ${entries.size} carried staff",
                                                session = active
                                            )
                                        }
                                    }
                                },
                                onDeleteSession = { sessId ->
                                    val deletedSession = allSessions.firstOrNull { it.id == sessId }
                                        ?: if (session.id == sessId) session else null
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.deleteSession(sessId)
                                            FirebaseSyncManager.deleteSession(sessId)
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Week Session Deleted",
                                                details = "Deleted session ${ActivityLogger.sessionLabel(deletedSession).ifBlank { "#$sessId" }}",
                                                session = deletedSession,
                                                sessionId = sessId
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onUpdateSession = { updatedSession ->
                                    val prevSession = session
                                    if (session.id == updatedSession.id) {
                                        session = updatedSession
                                    }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.updateSession(updatedSession)
                                            val currentEntries = db.getStaffAttendanceForSession(updatedSession.id)
                                            FirebaseSyncManager.pushSession(updatedSession, currentEntries)
                                            val prevRate = prevSession.dailyPayRate?.let { "Rs.${it.toInt()}/day" } ?: "Staff Default"
                                            val newRate = updatedSession.dailyPayRate?.let { "Rs.${it.toInt()}/day" } ?: "Staff Default"
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.SESSION,
                                                action = "Weekly Daily Pay Rate Updated",
                                                details = "Daily pay rate: $prevRate -> $newRate for ${IndianTimeHelper.formatSessionWeekRange(updatedSession)}",
                                                session = updatedSession
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onToggleSessionPaidStatus = { sessId, isPaid ->
                                    handleToggleSessionPaidStatus(sessId, isPaid)
                                },
                                onOpenMenu = {
                                    coroutineScope.launch { drawerState.open() }
                                },
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            )
                        }
                        3 -> {
                            EmployeeListScreen(
                                employees = employees,
                                allSessions = allSessions,
                                allSessionEntries = allSessionEntries,
                                onAddEmployee = { newEmp ->
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            val empId = db.insertEmployee(newEmp)
                                            val savedEmp = newEmp.copy(id = empId)
                                            if (savedEmp.isActive) {
                                                val newEntry = StaffAttendanceEntry(savedEmp, daysAttended = 0)
                                                val currentEntries = db.getStaffAttendanceForSession(session.id).toMutableList()
                                                currentEntries.add(newEntry)
                                                db.saveStaffAttendance(session.id, currentEntries)
                                                FirebaseSyncManager.pushSession(session, currentEntries)
                                            }
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.STAFF,
                                                action = if (savedEmp.isActive) "New Staff Added" else "Former Staff Added",
                                                details = "${savedEmp.name} (${savedEmp.designation}) | Rate: Rs.${savedEmp.perDayRate.toInt()}/day | Status: ${if (savedEmp.isActive) "Active" else "Former / Left"}",
                                                targetEmployee = savedEmp,
                                                session = if (savedEmp.isActive) session else null
                                            )
                                        }
                                        if (!newEmp.isActive) {
                                            Toast.makeText(
                                                context,
                                                "Former staff added. Open a past week and tap 'Staff' to include them.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                        reloadData()
                                    }
                                },
                                onAddMultipleEmployees = { newEmployees ->
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            val currentEntries = db.getStaffAttendanceForSession(session.id).toMutableList()
                                            var addedToCurrentSession = false
                                            for (emp in newEmployees) {
                                                val empId = db.insertEmployee(emp)
                                                if (emp.isActive) {
                                                    currentEntries.add(StaffAttendanceEntry(emp.copy(id = empId), daysAttended = 0))
                                                    addedToCurrentSession = true
                                                }
                                            }
                                            if (addedToCurrentSession) {
                                                db.saveStaffAttendance(session.id, currentEntries)
                                                FirebaseSyncManager.pushSession(session, currentEntries)
                                            }
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.STAFF,
                                                action = "Bulk Staff Imported",
                                                details = "Imported ${newEmployees.size} staff members (${newEmployees.take(4).joinToString(", ") { it.cleanName }}${if (newEmployees.size > 4) "..." else ""})",
                                                session = session
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onUpdateEmployee = { updatedEmp ->
                                    val prevEmp = employees.firstOrNull { it.id == updatedEmp.id }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.updateEmployee(updatedEmp)
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.STAFF,
                                                action = "Staff Details Updated",
                                                details = describeEmployeeDiff(prevEmp, updatedEmp),
                                                targetEmployee = updatedEmp
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onDeleteEmployee = { empId ->
                                    val deletedEmp = employees.firstOrNull { it.id == empId }
                                    coroutineScope.launch {
                                        withContext(Dispatchers.IO) {
                                            db.deleteEmployee(empId)
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                            FirebaseSyncManager.pushAllLocalSessionsToCloud(db)
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.STAFF,
                                                action = "Staff Removed",
                                                details = "Removed ${deletedEmp?.name ?: "Staff #$empId"} (${deletedEmp?.designation ?: ""}) from directory",
                                                targetEmployee = deletedEmp,
                                                targetEmployeeId = empId
                                            )
                                        }
                                        reloadData()
                                    }
                                },
                                onReorderEmployees = { reordered ->
                                    val normalized = reordered.mapIndexed { idx, emp ->
                                        emp.copy(displayOrder = idx + 1)
                                    }
                                    employees = normalized
                                    coroutineScope.launch {
                                        employeeReorderMutex.withLock {
                                            val updatedEntries = withContext(Dispatchers.IO) {
                                                db.reorderEmployees(normalized)
                                                FirebaseSyncManager.pushEmployees(normalized)
                                                ActivityLogger.log(
                                                    context = context,
                                                    category = LogCategory.STAFF,
                                                    action = "Staff Order Updated",
                                                    details = "Reordered ${normalized.size} staff members in directory"
                                                )
                                                db.getStaffAttendanceForSession(session.id)
                                            }
                                            attendanceEntries = updatedEntries
                                        }
                                    }
                                },
                                onOpenMenu = {
                                    coroutineScope.launch { drawerState.open() }
                                },
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            )
                        }
                        4 -> {
                            ProfileScreen(
                                userRole = userRole,
                                employee = loggedEmployee,
                                onOpenMenu = {
                                    coroutineScope.launch { drawerState.open() }
                                },
                                onOpenHapticSettings = {
                                    showHapticSettingsDialog = true
                                },
                                onOpenLockSettings = {
                                    showLockSettingsDialog = true
                                },
                                onLogoutAllDevices = { handleLogoutAllDevices() },
                                onUpdateEmployeePassword = { newPassword ->
                                    loggedEmployee?.let { emp ->
                                        val hashed = PinSecurityHelper.sha256Pin(newPassword)
                                        val updated = emp.copy(password = hashed)
                                        coroutineScope.launch(Dispatchers.IO) {
                                            db.updateEmployee(updated)
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.AUTH_SECURITY,
                                                action = "Staff PIN Updated",
                                                details = "${emp.name} updated their login PIN",
                                                targetEmployee = updated
                                            )
                                            withContext(Dispatchers.Main) {
                                                reloadData()
                                            }
                                        }
                                    }
                                },
                                onUpdateEmployee = { updatedEmp ->
                                    val prevEmp = employees.firstOrNull { it.id == updatedEmp.id }
                                    val isPhotoChange = prevEmp?.profilePhotoBase64 != updatedEmp.profilePhotoBase64
                                    coroutineScope.launch(Dispatchers.IO) {
                                        db.updateEmployee(updatedEmp)
                                        FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.STAFF,
                                            action = if (isPhotoChange) {
                                                if (updatedEmp.profilePhotoBase64.isBlank()) "Profile Photo Removed" else "Profile Photo Updated"
                                            } else {
                                                "Profile Updated"
                                            },
                                            details = describeEmployeeDiff(prevEmp, updatedEmp),
                                            targetEmployee = updatedEmp
                                        )
                                        withContext(Dispatchers.Main) {
                                            reloadData()
                                        }
                                    }
                                },
                                onLaunchPhotoPicker = onLaunchPhotoPicker,
                                onLaunchCamera = onLaunchCamera,
                                onLogout = {
                                    ActivityLogger.log(
                                        context = context,
                                        category = LogCategory.AUTH_SECURITY,
                                        action = "Signed Out",
                                        details = "Admin signed out from Profile",
                                        actorRole = LogActorRole.ADMIN,
                                        actorId = -1L,
                                        actorName = "Admin"
                                    )
                                    userRole = UserRoleType.NONE
                                },
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            )
                        }
                    }
                } else {
                    // EMPLOYEE SCREEN VIEWS
                    when (currentTab) {
                        0 -> {
                            loggedEmployee?.let { emp ->
                                EmployeeDashboardScreen(
                                    employee = emp,
                                    activeSession = session,
                                    allSessions = allSessions,
                                    attendanceEntries = attendanceEntries,
                                    allSessionEntries = allSessionEntries,
                                    onUpdateDailyStatus = { date, newStatus ->
                                        val updatedList = attendanceEntries.toMutableList()
                                        val empIdx = updatedList.indexOfFirst { it.employee.id == emp.id }
                                        if (empIdx != -1) {
                                            val cur = updatedList[empIdx]
                                            val oldStatus = cur.dailyStatus[date]?.ifBlank { "Unmarked" } ?: "Unmarked"
                                            val oldDays = cur.daysAttended
                                            val newMap = cur.dailyStatus.toMutableMap()
                                            if (newStatus.isEmpty()) {
                                                newMap.remove(date)
                                            } else {
                                                newMap[date] = newStatus
                                            }

                                            val finalDays = StaffDatabase.calculateAttendedDays(
                                                dailyStatus = newMap,
                                                dateColumns = session.dateColumns,
                                                holidayDates = session.holidayDates
                                            )
                                            val updatedEntry = cur.copy(daysAttended = finalDays, dailyStatus = newMap)
                                            updatedList[empIdx] = updatedEntry
                                            attendanceEntries = updatedList

                                            val dateIdx = session.dateColumns.indexOf(date)
                                            val dayLabel = if (dateIdx in session.dayNames.indices) " (${session.dayNames[dateIdx]})" else ""
                                            val finalSt = newStatus.ifBlank { "Unmarked" }
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.ATTENDANCE,
                                                action = "Employee Submitted Duty",
                                                details = "Date $date$dayLabel: $oldStatus -> $finalSt | Total Days: $oldDays -> $finalDays",
                                                actorRole = LogActorRole.EMPLOYEE,
                                                actorId = emp.id,
                                                actorName = emp.name,
                                                targetEmployee = emp,
                                                session = session
                                            )

                                            coroutineScope.launch(Dispatchers.IO) {
                                                db.saveStaffAttendance(session.id, updatedList)
                                                FirebaseSyncManager.pushEmployeeSessionEntry(session, updatedEntry)
                                                withContext(Dispatchers.Main) {
                                                    reloadData()
                                                }
                                            }
                                        }
                                    },
                                    onFinalizeAllDrafts = { draftUpdates ->
                                        if (draftUpdates.isNotEmpty()) {
                                            val updatedList = attendanceEntries.toMutableList()
                                            val empIdx = updatedList.indexOfFirst { it.employee.id == emp.id }
                                            if (empIdx != -1) {
                                                val cur = updatedList[empIdx]
                                                val oldDays = cur.daysAttended
                                                val newMap = cur.dailyStatus.toMutableMap()
                                                for ((d, st) in draftUpdates) {
                                                    newMap[d] = st
                                                }
                                                val finalDays = StaffDatabase.calculateAttendedDays(
                                                    dailyStatus = newMap,
                                                    dateColumns = session.dateColumns,
                                                    holidayDates = session.holidayDates
                                                )
                                                val updatedEntry = cur.copy(daysAttended = finalDays, dailyStatus = newMap)
                                                updatedList[empIdx] = updatedEntry
                                                attendanceEntries = updatedList

                                                ActivityLogger.log(
                                                    context = context,
                                                    category = LogCategory.ATTENDANCE,
                                                    action = "Employee Finalized Multiple Days",
                                                    details = "Finalized ${draftUpdates.size} day(s): ${draftUpdates.entries.joinToString(", ") { "${it.key}=${it.value}" }} | Total Days: $oldDays -> $finalDays",
                                                    actorRole = LogActorRole.EMPLOYEE,
                                                    actorId = emp.id,
                                                    actorName = emp.name,
                                                    targetEmployee = emp,
                                                    session = session
                                                )

                                                coroutineScope.launch(Dispatchers.IO) {
                                                    db.saveStaffAttendance(session.id, updatedList)
                                                    FirebaseSyncManager.pushEmployeeSessionEntry(session, updatedEntry)
                                                    withContext(Dispatchers.Main) {
                                                        reloadData()
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onUpdateSessionDailyStatus = { targetSessId, targetEmpId, key, value ->
                                        coroutineScope.launch(Dispatchers.IO) {
                                            try {
                                                val targetEntries = db.getStaffAttendanceForSession(targetSessId).toMutableList()
                                                var empIdx = targetEntries.indexOfFirst { it.employee.id == targetEmpId }
                                                if (empIdx == -1) {
                                                    val empObj = employees.firstOrNull { it.id == targetEmpId }
                                                        ?: Employee(id = targetEmpId, name = "Staff #$targetEmpId", designation = "Staff")
                                                    targetEntries.add(StaffAttendanceEntry(employee = empObj))
                                                    empIdx = targetEntries.lastIndex
                                                }
                                                val cur = targetEntries[empIdx]
                                                val newMap = cur.dailyStatus.toMutableMap()
                                                newMap.remove("__APPEAL_NOTE__")
                                                if (key == StaffAttendanceEntry.APPEAL_NOTE_KEY && value.isNotEmpty()) {
                                                    newMap.remove(StaffAttendanceEntry.APPEAL_RESOLVED_KEY)
                                                }
                                                if (value.isEmpty()) {
                                                    newMap.remove(key)
                                                } else {
                                                    newMap[key] = value
                                                }
                                                val updatedEntry = cur.copy(dailyStatus = newMap)
                                                targetEntries[empIdx] = updatedEntry
                                                db.saveStaffAttendance(targetSessId, targetEntries)
                                                val targetSess = db.getAllSessions().firstOrNull { it.id == targetSessId }
                                                    ?: allSessions.firstOrNull { it.id == targetSessId }
                                                if (targetSess != null) {
                                                    FirebaseSyncManager.pushEmployeeSessionEntry(targetSess, updatedEntry)
                                                }
                                                if (key == StaffAttendanceEntry.APPEAL_NOTE_KEY && value.isNotEmpty()) {
                                                    ActivityLogger.log(
                                                        context = context,
                                                        category = LogCategory.APPEAL_HELPDESK,
                                                        action = "Payment Appeal Submitted",
                                                        details = "Note: ${value.take(160)}",
                                                        actorRole = LogActorRole.EMPLOYEE,
                                                        actorId = emp.id,
                                                        actorName = emp.name,
                                                        targetEmployee = emp,
                                                        session = targetSess,
                                                        sessionId = targetSessId
                                                    )
                                                }
                                                withContext(Dispatchers.Main) {
                                                    reloadData()
                                                }
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                    },
                                    onRefreshData = {
                                        reloadData()
                                    },
                                    onOpenHelpdesk = {
                                        employeeHelpdeskInitialThreadId = HelpdeskConfig.adminThreadId(emp.id)
                                        selectedTab = 1
                                    },
                                    totalUsersCount = employees.size.coerceAtLeast(1),
                                    onOpenMenu = {
                                        coroutineScope.launch { drawerState.open() }
                                    },
                                    modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                                )
                            }
                        }
                        1 -> {
                            loggedEmployee?.let { emp ->
                                EmployeeHelpdeskScreen(
                                    employee = emp,
                                    allEmployees = employees,
                                    threads = FirebaseSyncManager.helpdeskThreads,
                                    initialTargetThreadId = employeeHelpdeskInitialThreadId,
                                    onClearInitialTarget = { employeeHelpdeskInitialThreadId = null },
                                    onOpenMenu = {
                                        coroutineScope.launch { drawerState.open() }
                                    },
                                    modifier = Modifier
                                        .padding(bottom = innerPadding.calculateBottomPadding())
                                        .consumeWindowInsets(
                                            androidx.compose.foundation.layout.PaddingValues(
                                                bottom = innerPadding.calculateBottomPadding()
                                            )
                                        )
                                )
                            }
                        }
                        2 -> {
                            ProfileScreen(
                                userRole = userRole,
                                employee = loggedEmployee,
                                onOpenMenu = {
                                    coroutineScope.launch { drawerState.open() }
                                },
                                onOpenHapticSettings = {
                                    showHapticSettingsDialog = true
                                },
                                onOpenLockSettings = {
                                    showLockSettingsDialog = true
                                },
                                onLogoutAllDevices = { handleLogoutAllDevices() },
                                onUpdateEmployeePassword = { newPassword ->
                                    loggedEmployee?.let { emp ->
                                        val hashed = PinSecurityHelper.sha256Pin(newPassword)
                                        val updated = emp.copy(password = hashed)
                                        coroutineScope.launch(Dispatchers.IO) {
                                            db.updateEmployee(updated)
                                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                            ActivityLogger.log(
                                                context = context,
                                                category = LogCategory.AUTH_SECURITY,
                                                action = "Staff PIN Updated",
                                                details = "${emp.name} changed their login PIN",
                                                actorRole = LogActorRole.EMPLOYEE,
                                                actorId = emp.id,
                                                actorName = emp.name,
                                                targetEmployee = updated
                                            )
                                            withContext(Dispatchers.Main) {
                                                reloadData()
                                            }
                                        }
                                    }
                                },
                                onUpdateEmployee = { updatedEmp ->
                                    val prevEmp = employees.firstOrNull { it.id == updatedEmp.id }
                                    val isPhotoChange = prevEmp?.profilePhotoBase64 != updatedEmp.profilePhotoBase64
                                    coroutineScope.launch(Dispatchers.IO) {
                                        db.updateEmployee(updatedEmp)
                                        FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                        ActivityLogger.log(
                                            context = context,
                                            category = LogCategory.STAFF,
                                            action = if (isPhotoChange) {
                                                if (updatedEmp.profilePhotoBase64.isBlank()) "Employee Removed Photo" else "Employee Updated Photo"
                                            } else {
                                                "Employee Updated Profile"
                                            },
                                            details = describeEmployeeDiff(prevEmp, updatedEmp),
                                            actorRole = LogActorRole.EMPLOYEE,
                                            actorId = updatedEmp.id,
                                            actorName = updatedEmp.name,
                                            targetEmployee = updatedEmp
                                        )
                                        withContext(Dispatchers.Main) {
                                            reloadData()
                                        }
                                    }
                                },
                                onLaunchPhotoPicker = onLaunchPhotoPicker,
                                onLaunchCamera = onLaunchCamera,
                                onLogout = {
                                    ActivityLogger.log(
                                        context = context,
                                        category = LogCategory.AUTH_SECURITY,
                                        action = "Signed Out",
                                        details = "${loggedEmployee?.name ?: "Employee"} signed out from Profile",
                                        actorRole = LogActorRole.EMPLOYEE,
                                        actorId = loggedEmployee?.id ?: -1L,
                                        actorName = loggedEmployee?.name ?: "Employee",
                                        targetEmployee = loggedEmployee
                                    )
                                    userRole = UserRoleType.NONE
                                },
                                modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                            )
                        }
                    }
                }
            }
        }
    }

    // College & Institute Profile Dialog
    if (showCollegeProfileDialog) {
        CollegeProfileDialog(
            onDismiss = { showCollegeProfileDialog = false },
            onSaved = { updatedProfile ->
                showCollegeProfileDialog = false
                FirebaseSyncManager.pushCollegeProfile(updatedProfile)
                ActivityLogger.log(
                    context = context,
                    category = LogCategory.SETTINGS_EXPORT,
                    action = "College Profile Updated",
                    details = "Updated institute profile (${updatedProfile.collegeName})"
                )
                Toast.makeText(context, "College Profile Updated!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Session Settings Dialog
    if (showSessionSettingsDialog) {
        SessionEditDialog(
            session = session,
            onSave = { updatedSession ->
                coroutineScope.launch {
                    withContext(Dispatchers.IO) {
                        db.updateSession(updatedSession)
                        val recalculated = attendanceEntries.map { entry ->
                            val newDays = StaffDatabase.calculateAttendedDays(
                                dailyStatus = entry.dailyStatus,
                                dateColumns = updatedSession.dateColumns,
                                holidayDates = updatedSession.holidayDates
                            )
                            entry.copy(daysAttended = newDays)
                        }
                        db.saveStaffAttendance(updatedSession.id, recalculated)
                        FirebaseSyncManager.pushSession(updatedSession, recalculated)
                        ActivityLogger.log(
                            context = context,
                            category = LogCategory.SESSION,
                            action = "Session Settings Updated",
                            details = "Title: ${updatedSession.title} | Dates: ${updatedSession.dateColumns.joinToString(", ")} | Holidays: ${updatedSession.holidayDates.joinToString(", ").ifBlank { "None" }}",
                            session = updatedSession
                        )
                    }
                    session = updatedSession
                    reloadData()
                    showSessionSettingsDialog = false
                    Toast.makeText(context, "Attendance session updated!", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = {
                showSessionSettingsDialog = false
            }
        )
    }

    // App Lock Mechanism Settings Dialog
    if (showLockSettingsDialog) {
        AppLockSettingsDialog(
            onLogoutAllAdminDevices = { handleLogoutAllDevices() },
            onDismiss = {
                showLockSettingsDialog = false
            }
        )
    }

    // Haptic Feedback Intensity Dialog
    if (showHapticSettingsDialog) {
        HapticSettingsDialog(
            onDismiss = {
                showHapticSettingsDialog = false
            }
        )
    }

    // Restore Backup Security Verification Dialog
    if (showRestoreBackupAuthDialog) {
        val targetFile = pendingRestoreFile
        com.uom.vvdmc.ntsc.ui.components.SensitiveActionAuthDialog(
            title = "Restore Database Backup?",
            description = if (targetFile != null) {
                "Restore from ${targetFile.name}? This will overwrite your existing staff database records."
            } else {
                "Restoring a backup file will overwrite your existing staff database records. Please authenticate to proceed."
            },
            confirmButtonText = "Restore Backup",
            onAuthenticated = {
                showRestoreBackupAuthDialog = false
                if (targetFile != null) {
                    pendingRestoreFile = null
                    coroutineScope.launch(Dispatchers.IO) {
                        val success = CsvAndBackupHelper.restoreDatabaseFromFile(targetFile, db, context)
                        if (success) {
                            val restoredEmployees = db.getAllEmployees()
                            val restoredSessions = db.getAllSessions()
                            if (restoredEmployees.isNotEmpty()) {
                                FirebaseSyncManager.pushEmployees(restoredEmployees)
                            }
                            FirebaseSyncManager.replaceAllSessionsInCloud(
                                validSessionIds = restoredSessions.map { it.id }.toSet(),
                                sessionsWithEntries = restoredSessions.map { it to db.getStaffAttendanceForSession(it.id) }
                            )
                            restoredSessions.firstOrNull()?.let { firstSess ->
                                FirebaseSyncManager.pushActiveSessionId(firstSess.id)
                            }
                            FirebaseSyncManager.pushCollegeProfile(CollegeProfileManager.getProfile(context))
                            FirebaseSyncManager.pushLetterHeadConfig(LetterHeadPreferences.getConfig(context))
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.SETTINGS_EXPORT,
                                action = "Database Restored from Local Backup",
                                details = "Restored ${targetFile.name} (${restoredEmployees.size} staff & ${restoredSessions.size} sessions)"
                            )
                        }
                        withContext(Dispatchers.Main) {
                            if (success) {
                                reloadData()
                                Toast.makeText(context, "Restored ${targetFile.name} & synced to cloud!", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Failed to restore ${targetFile.name}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                } else {
                    suppressNextBackgroundLock = true
                    onLaunchRestore {
                        reloadData()
                    }
                }
            },
            onDismiss = {
                pendingRestoreFile = null
                showRestoreBackupAuthDialog = false
            }
        )
    }

    // Colleagues Directory Dialog for Employees
    if (showColleagueDirectoryDialog) {
        com.uom.vvdmc.ntsc.ui.components.ColleagueDirectoryDialog(
            employees = employees.filter { it.isActive },
            onDismiss = { showColleagueDirectoryDialog = false }
        )
    }

    // Full Admin Profile & Settings Dialog
    if (showAdminProfileDialog) {
        Dialog(
            onDismissRequest = { showAdminProfileDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .fillMaxSize(fraction = 0.92f)
                    .padding(12.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                color = androidx.compose.material3.MaterialTheme.colorScheme.background
            ) {
                ProfileScreen(
                    userRole = userRole,
                    employee = loggedEmployee,
                    onOpenMenu = { showAdminProfileDialog = false },
                    showCloseButton = true,
                    onOpenHapticSettings = {
                        showHapticSettingsDialog = true
                    },
                    onOpenLockSettings = {
                        showLockSettingsDialog = true
                    },
                    onLogoutAllDevices = { handleLogoutAllDevices() },
                    onUpdateEmployeePassword = { newPassword ->
                        loggedEmployee?.let { emp ->
                            val hashed = PinSecurityHelper.sha256Pin(newPassword)
                            val updated = emp.copy(password = hashed)
                            coroutineScope.launch(Dispatchers.IO) {
                                db.updateEmployee(updated)
                                FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                                ActivityLogger.log(
                                    context = context,
                                    category = LogCategory.AUTH_SECURITY,
                                    action = "Staff PIN Updated",
                                    details = "${emp.name} updated login PIN",
                                    targetEmployee = updated
                                )
                                withContext(Dispatchers.Main) { reloadData() }
                            }
                        }
                    },
                    onUpdateEmployee = { updatedEmp ->
                        val prevEmp = employees.firstOrNull { it.id == updatedEmp.id }
                        val isPhotoChange = prevEmp?.profilePhotoBase64 != updatedEmp.profilePhotoBase64
                        coroutineScope.launch(Dispatchers.IO) {
                            db.updateEmployee(updatedEmp)
                            FirebaseSyncManager.pushEmployees(db.getAllEmployees())
                            ActivityLogger.log(
                                context = context,
                                category = LogCategory.STAFF,
                                action = if (isPhotoChange) {
                                    if (updatedEmp.profilePhotoBase64.isBlank()) "Profile Photo Removed" else "Profile Photo Updated"
                                } else {
                                    "Profile Updated"
                                },
                                details = describeEmployeeDiff(prevEmp, updatedEmp),
                                targetEmployee = updatedEmp
                            )
                            withContext(Dispatchers.Main) { reloadData() }
                        }
                    },
                    onLaunchPhotoPicker = onLaunchPhotoPicker,
                    onLaunchCamera = onLaunchCamera,
                    onLogout = {
                        showAdminProfileDialog = false
                        ActivityLogger.log(
                            context = context,
                            category = LogCategory.AUTH_SECURITY,
                            action = "Signed Out",
                            details = "Admin signed out from Admin Settings",
                            actorRole = LogActorRole.ADMIN,
                            actorId = -1L,
                            actorName = "Admin"
                        )
                        userRole = UserRoleType.NONE
                        AppSettingsManager.logout(context)
                    }
                )
            }
        }
    }

    // Payment Appeals Center Dialog for Admin
    if (showAppealsCenterDialog) {
        com.uom.vvdmc.ntsc.ui.components.PaymentAppealsDialog(
            appeals = pendingAppeals,
            onResolveAppeal = { appeal ->
                coroutineScope.launch(Dispatchers.IO) {
                    val targetEntries = db.getStaffAttendanceForSession(appeal.session.id).toMutableList()
                    val empIdx = targetEntries.indexOfFirst { it.employee.id == appeal.entry.employee.id }
                    if (empIdx != -1) {
                        val cur = targetEntries[empIdx]
                        val newMap = cur.dailyStatus.toMutableMap()
                        newMap.remove(StaffAttendanceEntry.APPEAL_NOTE_KEY)
                        newMap.remove("__APPEAL_NOTE__")
                        newMap[StaffAttendanceEntry.APPEAL_RESOLVED_KEY] = "true"
                        val updatedEntry = cur.copy(dailyStatus = newMap)
                        targetEntries[empIdx] = updatedEntry
                        db.saveStaffAttendance(appeal.session.id, targetEntries)
                        FirebaseSyncManager.pushEmployeeSessionEntry(appeal.session, updatedEntry)
                        ActivityLogger.log(
                            context = context,
                            category = LogCategory.APPEAL_HELPDESK,
                            action = "Payment Appeal Resolved",
                            details = "Resolved appeal for ${appeal.entry.employee.name} (Note: ${appeal.appealNote.take(120)})",
                            targetEmployee = appeal.entry.employee,
                            session = appeal.session
                        )
                        withContext(Dispatchers.Main) {
                            reloadData()
                        }
                    }
                }
            },
            onSelectSession = { targetSess ->
                session = targetSess
                attendanceEntries = db.getStaffAttendanceForSession(targetSess.id)
                FirebaseSyncManager.pushActiveSessionId(targetSess.id)
            },
            onContactInHelpdesk = { emp ->
                helpdeskInitialEmployeeId = emp.id
                showAdminHelpdeskDialog = true
            },
            onDismiss = { showAppealsCenterDialog = false }
        )
    }

    // Admin In-App Work Helpdesk Inbox & Chat
    if (showAdminHelpdeskDialog) {
        AdminHelpdeskDialog(
            employees = employees,
            threads = FirebaseSyncManager.helpdeskThreads,
            initialEmployeeId = helpdeskInitialEmployeeId,
            onDismiss = {
                showAdminHelpdeskDialog = false
                helpdeskInitialEmployeeId = null
            }
        )
    }

    // Monthly Consolidated Attendance & Remuneration Summary Dialog
    if (showMonthlySummaryDialog) {
        MonthlySummaryDialog(
            allSessions = allSessions,
            allSessionEntries = allSessionEntries,
            employees = employees,
            initialMonthYear = session.monthYear,
            onDismiss = { showMonthlySummaryDialog = false }
        )
    }

    // Admin Audit & Activity Logs Viewer
    if (showLogsDialog) {
        ActivityLogsDialog(
            db = db,
            employees = employees,
            onDismiss = { showLogsDialog = false }
        )
    }

    // Admin Push App Update Dialog
    if (showPushAppUpdateDialog) {
        com.uom.vvdmc.ntsc.ui.components.AdminPushAppUpdateDialog(
            onDismiss = { showPushAppUpdateDialog = false }
        )
    }

    // Extras for Geeks (Firebase Quota, Storage & Diagnostics)
    if (showExtrasForGeeksDialog) {
        com.uom.vvdmc.ntsc.ui.components.ExtrasForGeeksDialog(
            db = db,
            onDismiss = { showExtrasForGeeksDialog = false }
        )
    }

    // Manual Check for Updates Status Dialog (Employee Menu)
    if (isCheckingForUpdate || updateCheckStatusMessage != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                if (!isCheckingForUpdate) {
                    updateCheckStatusTitle = null
                    updateCheckStatusMessage = null
                }
            },
            title = {
                Text(
                    text = if (isCheckingForUpdate) "Checking for Updates" else (updateCheckStatusTitle ?: "App Update"),
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            },
            text = {
                if (isCheckingForUpdate) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text("Contacting server for latest version...")
                    }
                } else {
                    Text(updateCheckStatusMessage.orEmpty())
                }
            },
            confirmButton = {
                if (!isCheckingForUpdate) {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            updateCheckStatusTitle = null
                            updateCheckStatusMessage = null
                        }
                    ) {
                        Text("OK")
                    }
                }
            }
        )
    }

    // Client In-App Update Prompt (triggered from Firestore app_update_config / app_update_config_admin)
    val remoteAppUpdate = FirebaseSyncManager.latestAppUpdateForCurrentApp()
    if (remoteAppUpdate != null &&
        !showPushAppUpdateDialog &&
        remoteAppUpdate.isNewerThan(installedVersionCode) &&
        ((remoteAppUpdate.isMandatory && userRole != UserRoleType.ADMIN) ||
            dismissedOptionalUpdateVersionCode != remoteAppUpdate.versionCode)
    ) {
        com.uom.vvdmc.ntsc.ui.components.ClientAppUpdateDialog(
            updateConfig = remoteAppUpdate,
            currentVersionCode = installedVersionCode,
            currentVersionName = installedVersionName,
            isAdminUser = userRole == UserRoleType.ADMIN,
            onSuppressNextLock = { suppressNextBackgroundLock = true },
            onDismissOptional = { dismissedOptionalUpdateVersionCode = remoteAppUpdate.versionCode }
        )
    }
}

private fun describeEmployeeDiff(oldEmp: Employee?, updatedEmp: Employee): String {
    if (oldEmp == null) return "Updated ${updatedEmp.name} (${updatedEmp.designation})"
    val changes = mutableListOf<String>()
    if (oldEmp.name != updatedEmp.name) changes.add("Name: ${oldEmp.name} -> ${updatedEmp.name}")
    if (oldEmp.designation != updatedEmp.designation) changes.add("Designation: ${oldEmp.designation} -> ${updatedEmp.designation}")
    if (oldEmp.perDayRate != updatedEmp.perDayRate) changes.add("Rate: Rs.${oldEmp.perDayRate.toInt()} -> Rs.${updatedEmp.perDayRate.toInt()}")
    if (oldEmp.bankAccountNo != updatedEmp.bankAccountNo) changes.add("Bank A/C updated")
    if (oldEmp.ifscCode != updatedEmp.ifscCode) changes.add("IFSC: ${oldEmp.ifscCode} -> ${updatedEmp.ifscCode}")
    if (oldEmp.gender != updatedEmp.gender) changes.add("Gender updated")
    if (oldEmp.customMarathiName != updatedEmp.customMarathiName) changes.add("Marathi name updated")
    if (oldEmp.profilePhotoBase64 != updatedEmp.profilePhotoBase64) {
        changes.add(if (updatedEmp.profilePhotoBase64.isBlank()) "Profile photo removed" else "Profile photo updated")
    }
    if (oldEmp.isActive != updatedEmp.isActive) {
        changes.add(if (updatedEmp.isActive) "Status: Former -> Active" else "Status: Active -> Former / Left")
    }
    if (oldEmp.password != updatedEmp.password) changes.add("Login PIN changed")
    return if (changes.isEmpty()) "Saved details for ${updatedEmp.name}" else changes.joinToString(" | ")
}
