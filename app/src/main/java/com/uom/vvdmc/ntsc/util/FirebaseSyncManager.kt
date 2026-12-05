package com.uom.vvdmc.ntsc.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.uom.vvdmc.ntsc.BuildConfig
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.data.model.ActivityLog
import com.uom.vvdmc.ntsc.data.model.AppUpdateConfig
import com.uom.vvdmc.ntsc.data.model.AppUpdateTarget
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.CollegeProfile
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.HelpdeskConfig
import com.uom.vvdmc.ntsc.data.model.HelpdeskMessage
import com.uom.vvdmc.ntsc.data.model.HelpdeskThread
import com.uom.vvdmc.ntsc.data.model.LetterHeadConfig
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class SyncStatus(val label: String) {
    SYNCED("Cloud Synced"),
    SYNCING("Syncing..."),
    OFFLINE("Offline (Saved Locally)"),
    ERROR("Sync Error")
}

object FirebaseSyncManager {

    private const val COLLECTION_APP_DATA = "vvdc_app_data"
    private const val DOC_EMPLOYEES = "employees"
    private const val DOC_PROFILE = "college_profile"
    private const val DOC_LETTERHEAD = "letterhead"
    private const val DOC_ACTIVE_SESSION = "active_session_config"
    private const val DOC_HELPDESK_CONFIG = "helpdesk_config"
    private const val DOC_SECURITY_CONFIG = "security_config"
    private val DOC_APP_UPDATE_EMPLOYEE = AppUpdateTarget.EMPLOYEE.firestoreDocId
    private val DOC_APP_UPDATE_ADMIN = AppUpdateTarget.ADMIN.firestoreDocId
    private const val COLLECTION_SESSIONS = "vvdc_sessions"
    private const val COLLECTION_HELPDESK_THREADS = "vvdc_helpdesk_threads"
    private const val COLLECTION_HELPDESK_USAGE = "vvdc_helpdesk_usage"
    private const val SUBCOLLECTION_MESSAGES = "messages"
    private const val COLLECTION_AUDIT_LOGS = "vvdc_audit_logs"
    private const val PREFS_AUDIT_SYNC = "audit_log_sync_prefs"
    private const val KEY_LAST_LOG_SYNC_TS = "last_log_sync_ts"
    private const val PREFS_QUOTA_TRACKER = "firebase_quota_tracker"
    private const val KEY_QUOTA_DATE = "quota_pt_date"
    private const val KEY_QUOTA_READS = "quota_reads"
    private const val KEY_QUOTA_WRITES = "quota_writes"
    private const val KEY_QUOTA_DELETES = "quota_deletes"

    const val FIREBASE_PROJECT_ID = "vvdc-ntsc"
    const val SPARK_DAILY_READS_LIMIT = 50_000
    const val SPARK_DAILY_WRITES_LIMIT = 20_000
    const val SPARK_DAILY_DELETES_LIMIT = 20_000
    const val SPARK_STORAGE_LIMIT_BYTES = 1024L * 1024L * 1024L // 1 GiB

    data class FirebaseStorageBreakdown(
        val employeesBytes: Long,
        val employeeCount: Int,
        val photosBytes: Long,
        val sessionsBytes: Long,
        val sessionCount: Int,
        val auditLogsBytes: Long,
        val auditLogCount: Int,
        val helpdeskBytes: Long,
        val helpdeskThreadCount: Int,
        val configBytes: Long,
        val localSqliteBytes: Long
    ) {
        val totalEstimatedCloudBytes: Long
            get() = employeesBytes + sessionsBytes + auditLogsBytes + helpdeskBytes + configBytes
    }

    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    var syncStatus by mutableStateOf(SyncStatus.SYNCING)
        private set

    var lastSyncText by mutableStateOf("Initializing...")
        private set

    var helpdeskThreads by mutableStateOf<List<HelpdeskThread>>(emptyList())
        private set

    var helpdeskDailyOrgPool by mutableStateOf(HelpdeskConfig.DEFAULT_ORG_DAILY_POOL)
        private set

    var helpdeskTodayUsageMap by mutableStateOf<Map<Long, Int>>(emptyMap())
        private set

    var helpdeskTodayDateKey by mutableStateOf(HelpdeskConfig.getIstDateKey())
        private set

    var latestEmployeeAppUpdate by mutableStateOf<AppUpdateConfig?>(null)
        private set

    var latestAdminAppUpdate by mutableStateOf<AppUpdateConfig?>(null)
        private set

    val latestAppUpdate: AppUpdateConfig?
        get() = latestAppUpdateForCurrentApp()

    fun currentAppTarget(): AppUpdateTarget =
        if (BuildConfig.IS_ADMIN_APP) AppUpdateTarget.ADMIN else AppUpdateTarget.EMPLOYEE

    fun latestAppUpdateFor(target: AppUpdateTarget): AppUpdateConfig? = when (target) {
        AppUpdateTarget.EMPLOYEE -> latestEmployeeAppUpdate
        AppUpdateTarget.ADMIN -> latestAdminAppUpdate
    }

    fun latestAppUpdateForCurrentApp(): AppUpdateConfig? = latestAppUpdateFor(currentAppTarget())

    var quotaPtDateKey by mutableStateOf(getPacificDateKey())
        private set

    var todayEstimatedReads by mutableIntStateOf(0)
        private set

    var todayEstimatedWrites by mutableIntStateOf(0)
        private set

    var todayEstimatedDeletes by mutableIntStateOf(0)
        private set

    val isNearDailySparkQuota: Boolean
        get() = highQuotaWarningMessage != null

    val highQuotaWarningMessage: String?
        get() {
            val readRatio = todayEstimatedReads.toDouble() / SPARK_DAILY_READS_LIMIT
            val writeRatio = todayEstimatedWrites.toDouble() / SPARK_DAILY_WRITES_LIMIT
            val deleteRatio = todayEstimatedDeletes.toDouble() / SPARK_DAILY_DELETES_LIMIT
            val alerts = buildList {
                if (readRatio >= 0.80) add("Reads ${(readRatio * 100).toInt()}%")
                if (writeRatio >= 0.80) add("Writes ${(writeRatio * 100).toInt()}%")
                if (deleteRatio >= 0.80) add("Deletes ${(deleteRatio * 100).toInt()}%")
            }
            return if (alerts.isEmpty()) null
            else "Spark daily quota high (${alerts.joinToString(", ")} on this device) — tap to inspect"
        }

    private var appContext: Context? = null

    fun getPacificDateKey(timeMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("America/Los_Angeles")
        return sdf.format(Date(timeMillis))
    }

    fun formatByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    @Synchronized
    fun initQuotaTracker(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        val prefs = appCtx.getSharedPreferences(PREFS_QUOTA_TRACKER, Context.MODE_PRIVATE)
        val ptToday = getPacificDateKey()
        val savedDate = prefs.getString(KEY_QUOTA_DATE, "") ?: ""
        if (savedDate == ptToday) {
            quotaPtDateKey = ptToday
            todayEstimatedReads = prefs.getInt(KEY_QUOTA_READS, 0)
            todayEstimatedWrites = prefs.getInt(KEY_QUOTA_WRITES, 0)
            todayEstimatedDeletes = prefs.getInt(KEY_QUOTA_DELETES, 0)
        } else {
            quotaPtDateKey = ptToday
            todayEstimatedReads = 0
            todayEstimatedWrites = 0
            todayEstimatedDeletes = 0
            prefs.edit()
                .putString(KEY_QUOTA_DATE, ptToday)
                .putInt(KEY_QUOTA_READS, 0)
                .putInt(KEY_QUOTA_WRITES, 0)
                .putInt(KEY_QUOTA_DELETES, 0)
                .apply()
        }
    }

    @Synchronized
    private fun ensureQuotaDayCurrent() {
        val ptToday = getPacificDateKey()
        if (ptToday != quotaPtDateKey) {
            quotaPtDateKey = ptToday
            todayEstimatedReads = 0
            todayEstimatedWrites = 0
            todayEstimatedDeletes = 0
            appContext?.getSharedPreferences(PREFS_QUOTA_TRACKER, Context.MODE_PRIVATE)
                ?.edit()
                ?.putString(KEY_QUOTA_DATE, ptToday)
                ?.putInt(KEY_QUOTA_READS, 0)
                ?.putInt(KEY_QUOTA_WRITES, 0)
                ?.putInt(KEY_QUOTA_DELETES, 0)
                ?.apply()
        }
    }

    @Synchronized
    private fun recordReads(count: Int) {
        if (count <= 0) return
        ensureQuotaDayCurrent()
        val next = (todayEstimatedReads + count).coerceAtLeast(0)
        todayEstimatedReads = next
        appContext?.getSharedPreferences(PREFS_QUOTA_TRACKER, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_QUOTA_DATE, quotaPtDateKey)
            ?.putInt(KEY_QUOTA_READS, next)
            ?.apply()
    }

    @Synchronized
    private fun recordWrites(count: Int) {
        if (count <= 0) return
        ensureQuotaDayCurrent()
        val next = (todayEstimatedWrites + count).coerceAtLeast(0)
        todayEstimatedWrites = next
        appContext?.getSharedPreferences(PREFS_QUOTA_TRACKER, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_QUOTA_DATE, quotaPtDateKey)
            ?.putInt(KEY_QUOTA_WRITES, next)
            ?.apply()
    }

    @Synchronized
    private fun recordDeletes(count: Int) {
        if (count <= 0) return
        ensureQuotaDayCurrent()
        val next = (todayEstimatedDeletes + count).coerceAtLeast(0)
        todayEstimatedDeletes = next
        appContext?.getSharedPreferences(PREFS_QUOTA_TRACKER, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_QUOTA_DATE, quotaPtDateKey)
            ?.putInt(KEY_QUOTA_DELETES, next)
            ?.apply()
    }

    @Synchronized
    fun resetLocalQuotaCounters(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        val ptToday = getPacificDateKey()
        quotaPtDateKey = ptToday
        todayEstimatedReads = 0
        todayEstimatedWrites = 0
        todayEstimatedDeletes = 0
        appCtx.getSharedPreferences(PREFS_QUOTA_TRACKER, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUOTA_DATE, ptToday)
            .putInt(KEY_QUOTA_READS, 0)
            .putInt(KEY_QUOTA_WRITES, 0)
            .putInt(KEY_QUOTA_DELETES, 0)
            .apply()
    }

    fun calculateEstimatedStorageBreakdown(context: Context, db: StaffDatabase): FirebaseStorageBreakdown {
        val employees = db.getAllEmployees()
        var photosBytes = 0L
        var employeesBytes = 64L // doc metadata overhead
        for (emp in employees) {
            val photoLen = emp.profilePhotoBase64.toByteArray(Charsets.UTF_8).size.toLong()
            photosBytes += photoLen
            val textLen = (
                emp.name.length + emp.designation.length + emp.bankAccountNo.length +
                    emp.ifscCode.length + emp.gender.length + emp.customMarathiName.length +
                    emp.password.length + 120
                ).toLong()
            employeesBytes += textLen + photoLen
        }

        val sessions = db.getAllSessions()
        var sessionsBytes = 0L
        for (sess in sessions) {
            val entries = db.getStaffAttendanceForSession(sess.id)
            val headerLen = (
                sess.title.length + sess.monthYear.length +
                    sess.dateColumns.sumOf { it.length + 4 } +
                    sess.dayNames.sumOf { it.length + 4 } +
                    sess.holidayDates.sumOf { it.length + 4 } +
                    sess.paidDate.length + 160
                ).toLong()
            val entriesLen = entries.sumOf { e ->
                64L + e.dailyStatus.entries.sumOf { (k, v) -> (k.length + v.length + 8).toLong() }
            }
            sessionsBytes += headerLen + entriesLen
        }

        val logs = db.getAllLogs(limit = 0)
        val logsBytes = logs.sumOf { log ->
            (
                log.uid.length + log.actorRole.length + log.actorName.length +
                    log.targetEmployeeName.length + log.sessionLabel.length +
                    log.action.length + log.details.length + log.deviceInfo.length + 128
                ).toLong()
        }

        val threads = helpdeskThreads
        val helpdeskBytes = threads.sumOf { t ->
            (
                t.threadId.length + t.lastMessage.length + t.lastTopic.length +
                    t.participantNames.values.sumOf { it.length + 16 } +
                    t.participantDesignations.values.sumOf { it.length + 16 } + 256
                ).toLong()
        }

        val profile = CollegeProfileManager.getProfile(context)
        val letterHead = LetterHeadPreferences.getConfig(context)
        val configBytes = (
            profile.collegeName.length + profile.collegeCode.length + profile.department.length +
                letterHead.referenceNo.length + letterHead.addressee.length +
                letterHead.subjectTemplate.length + letterHead.paragraph1.length +
                letterHead.paragraph2Template.length + 512
            ).toLong()

        val dbFileSize = try {
            context.getDatabasePath(StaffDatabase.DATABASE_NAME).length()
        } catch (_: Exception) {
            0L
        }

        return FirebaseStorageBreakdown(
            employeesBytes = employeesBytes,
            employeeCount = employees.size,
            photosBytes = photosBytes,
            sessionsBytes = sessionsBytes,
            sessionCount = sessions.size,
            auditLogsBytes = logsBytes,
            auditLogCount = logs.size,
            helpdeskBytes = helpdeskBytes,
            helpdeskThreadCount = threads.size,
            configBytes = configBytes,
            localSqliteBytes = dbFileSize
        )
    }

    var currentAdminRevokeToken: String = ""
        private set

    var currentEmployeeRevokeTokens: Map<String, String> = emptyMap()
        private set

    fun getEmployeeRevokeToken(employeeId: Long): String {
        return currentEmployeeRevokeTokens[employeeId.toString()] ?: ""
    }

    fun shouldForceLogoutForRevokeToken(seenToken: String?, cloudToken: String): Boolean {
        return seenToken != null && cloudToken.isNotBlank() && cloudToken != seenToken
    }

    var currentlyOpenChatThreadId: String? = null

    private var employeeListener: ListenerRegistration? = null
    private var sessionsListener: ListenerRegistration? = null
    private var profileListener: ListenerRegistration? = null
    private var letterHeadListener: ListenerRegistration? = null
    private var activeSessionListener: ListenerRegistration? = null
    private var helpdeskThreadsListener: ListenerRegistration? = null
    private var helpdeskLegacyAdminListener: ListenerRegistration? = null
    private var helpdeskConfigListener: ListenerRegistration? = null
    private var helpdeskUsageListener: ListenerRegistration? = null
    private var auditLogsListener: ListenerRegistration? = null
    private var securityConfigListener: ListenerRegistration? = null
    private var employeeAppUpdateListener: ListenerRegistration? = null
    private var adminAppUpdateListener: ListenerRegistration? = null
    private var hasLoadedInitialHelpdesk = false
    private val lastNotifiedHelpdeskTs = mutableMapOf<String, Long>()
    private val helpdeskThreadCache = mutableMapOf<String, HelpdeskThread>()

    fun startRealtimeSync(
        context: Context,
        db: StaffDatabase,
        onActiveSessionChanged: ((Long) -> Unit)? = null,
        onSessionRevoked: ((UserRoleType, Long?) -> Unit)? = null,
        onDataChanged: () -> Unit
    ) {
        initQuotaTracker(context)
        val scope = CoroutineScope(Dispatchers.IO)

        // 1. Real-time Employees Listener
        employeeListener?.remove()
        employeeListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_EMPLOYEES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    syncStatus = SyncStatus.OFFLINE
                    lastSyncText = "Offline mode"
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.metadata.isFromCache) {
                    recordReads(1)
                }

                if (snapshot != null && snapshot.exists()) {
                    val rawList = snapshot.get("employees") as? List<Map<String, Any?>>
                    if (rawList != null && rawList.isNotEmpty()) {
                        scope.launch {
                            try {
                                val parsedEmployees = rawList.mapIndexedNotNull { idx, map ->
                                    try {
                                        val rawOrder = (map["displayOrder"] as? Number)?.toInt() ?: 0
                                        Employee(
                                            id = (map["id"] as? Number)?.toLong() ?: 0L,
                                            name = (map["name"] as? String) ?: "",
                                            designation = (map["designation"] as? String) ?: "",
                                            bankAccountNo = (map["bankAccountNo"] as? String) ?: "",
                                            ifscCode = (map["ifscCode"] as? String) ?: "",
                                            perDayRate = (map["perDayRate"] as? Number)?.toDouble() ?: 600.0,
                                            displayOrder = if (rawOrder > 0) rawOrder else (idx + 1),
                                            gender = (map["gender"] as? String) ?: "",
                                            customMarathiName = (map["marathiName"] as? String) ?: "",
                                            password = (map["password"] as? String) ?: "",
                                            profilePhotoBase64 = (map["profilePhotoBase64"] as? String) ?: "",
                                            isActive = (map["isActive"] as? Boolean) ?: true
                                        )
                                    } catch (_: Exception) {
                                        null
                                    }
                                }.sortedWith(compareBy<Employee> { it.displayOrder }.thenBy { it.id })
                                if (parsedEmployees.isNotEmpty()) {
                                    db.replaceEmployeesFromCloud(parsedEmployees)
                                    updateSyncSuccess()
                                    CoroutineScope(Dispatchers.Main).launch { onDataChanged() }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }
                } else if (snapshot != null && !snapshot.exists()) {
                    scope.launch {
                        val localEmployees = db.getAllEmployees()
                        if (localEmployees.isNotEmpty()) {
                            pushEmployees(localEmployees)
                        }
                    }
                }
            }

        // 2. Real-time Sessions & Attendance Listener
        sessionsListener?.remove()
        sessionsListener = firestore.collection(COLLECTION_SESSIONS)
            .addSnapshotListener { querySnapshot, error ->
                if (error != null) {
                    syncStatus = SyncStatus.OFFLINE
                    lastSyncText = "Offline mode"
                    return@addSnapshotListener
                }

                if (querySnapshot != null && querySnapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (querySnapshot != null && !querySnapshot.metadata.isFromCache) {
                    val serverChanges = querySnapshot.documentChanges.size
                    recordReads(if (serverChanges > 0) serverChanges else if (querySnapshot.isEmpty) 1 else 0)
                }

                if (querySnapshot != null && !querySnapshot.isEmpty) {
                    scope.launch {
                        try {
                            val allEmployees = db.getAllEmployees().associateBy { it.id }

                            // 1. Identify active session IDs in cloud and remove deleted sessions from local SQLite
                            val cloudSessionIds = querySnapshot.documents.mapNotNull {
                                (it.get("id") as? Number)?.toLong() ?: it.id.toLongOrNull()
                            }.toSet()

                            val localSessions = db.getAllSessions()
                            for (localSess in localSessions) {
                                if (localSess.id !in cloudSessionIds) {
                                    db.deleteSession(localSess.id)
                                }
                            }

                            // 2. Upsert active cloud sessions
                            for (doc in querySnapshot.documents) {
                                val id = (doc.get("id") as? Number)?.toLong() ?: doc.id.toLongOrNull() ?: continue
                                val title = doc.getString("title") ?: ""
                                val monthYear = doc.getString("monthYear") ?: ""
                                val dateCols = (doc.get("dateColumns") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                val dayNames = (doc.get("dayNames") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                val sundayDate = doc.getString("sundayDate") ?: ""
                                val (repairedDays, wasRepaired) = IndianTimeHelper.repairSessionDayNames(
                                    dates = dateCols,
                                    storedDayNames = dayNames,
                                    monthYear = monthYear,
                                    sundayDate = sundayDate
                                )
                                val resolvedSunday = if (wasRepaired && repairedDays.size == dateCols.size) {
                                    val sunIdx = repairedDays.indexOfFirst { d -> d.equals("SUN", ignoreCase = true) }
                                    if (sunIdx in dateCols.indices) dateCols[sunIdx] else sundayDate
                                } else sundayDate
                                val holidayDates = (doc.get("holidayDates") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                val createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: System.currentTimeMillis()
                                val isPaid = doc.getBoolean("isPaid") ?: false
                                val paidDate = doc.getString("paidDate") ?: ""
                                val isLocked = doc.get("isLocked") as? Boolean
                                val dailyPayRate = (doc.get("dailyPayRate") as? Number)?.toDouble()?.takeIf { it > 0.0 }

                                val session = AttendanceSession(
                                    id = id,
                                    title = title,
                                    monthYear = monthYear,
                                    dateColumns = dateCols,
                                    dayNames = repairedDays,
                                    sundayDate = resolvedSunday,
                                    holidayDates = holidayDates,
                                    createdAt = createdAt,
                                    isPaid = isPaid,
                                    paidDate = paidDate,
                                    isLocked = isLocked,
                                    dailyPayRate = dailyPayRate
                                )

                                val attendanceRaw = doc.get("attendance") as? List<Map<String, Any?>>
                                val entries = attendanceRaw?.mapNotNull { attMap ->
                                    val empId = (attMap["employeeId"] as? Number)?.toLong() ?: return@mapNotNull null
                                    val emp = allEmployees[empId] ?: Employee(id = empId, name = "Staff #$empId", designation = "Staff")
                                    val daysAttended = (attMap["daysAttended"] as? Number)?.toInt() ?: 0
                                    val dailyStatus = (attMap["dailyStatus"] as? Map<*, *>)?.mapNotNull { (k, v) ->
                                        if (k != null && v != null) {
                                            val keyStr = k.toString()
                                            val normalizedKey = if (keyStr == "__APPEAL_NOTE__") StaffAttendanceEntry.APPEAL_NOTE_KEY else keyStr
                                            normalizedKey to v.toString()
                                        } else null
                                    }?.toMap() ?: emptyMap()

                                    StaffAttendanceEntry(
                                        employee = emp,
                                        daysAttended = daysAttended,
                                        dailyStatus = dailyStatus
                                    )
                                } ?: emptyList()

                                val existingLocal = db.getAllSessions().firstOrNull { it.id == id }
                                if (!BuildConfig.IS_ADMIN_APP && existingLocal != null && !existingLocal.isPaid && isPaid) {
                                    AttendanceReminderReceiver().sendPaymentNotification(context, session.title)
                                }

                                val localEntriesMap = db.getStaffAttendanceForSession(id).associateBy { it.employee.id }
                                for (entry in entries) {
                                    val newAppeal = entry.dailyStatus[StaffAttendanceEntry.APPEAL_NOTE_KEY]
                                        ?: entry.dailyStatus["__APPEAL_NOTE__"]
                                    val oldAppeal = localEntriesMap[entry.employee.id]?.dailyStatus?.get(StaffAttendanceEntry.APPEAL_NOTE_KEY)
                                        ?: localEntriesMap[entry.employee.id]?.dailyStatus?.get("__APPEAL_NOTE__")
                                    if (!newAppeal.isNullOrBlank() && newAppeal != oldAppeal) {
                                        // Only notify the Admin app when an employee files or updates an appeal
                                        if (BuildConfig.IS_ADMIN_APP && AppSettingsManager.currentUserRole == UserRoleType.ADMIN) {
                                            AttendanceReminderReceiver().sendAppealNotification(context, entry.employee.name, session.title)
                                        }
                                    }
                                }

                                db.upsertSessionAndAttendanceFromCloud(session, entries)
                            }
                            updateSyncSuccess()
                            CoroutineScope(Dispatchers.Main).launch { onDataChanged() }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                } else if (querySnapshot != null && querySnapshot.isEmpty) {
                    scope.launch {
                        val localSessions = db.getAllSessions()
                        if (localSessions.isNotEmpty()) {
                            // If cloud is fresh/empty, seed cloud from local database
                            for (sess in localSessions) {
                                val entries = db.getStaffAttendanceForSession(sess.id)
                                pushSession(sess, entries)
                            }
                        }
                        updateSyncSuccess()
                        CoroutineScope(Dispatchers.Main).launch { onDataChanged() }
                    }
                }
            }

        // 3. Real-time Profile Listener
        profileListener?.remove()
        profileListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_PROFILE)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.metadata.isFromCache) {
                    recordReads(1)
                }
                if (snapshot != null && snapshot.exists()) {
                    try {
                        val profile = CollegeProfile(
                            collegeName = snapshot.getString("collegeName") ?: "Vijayalakshmi Vishwanath Dalvie College",
                            collegeCode = snapshot.getString("collegeCode") ?: "",
                            department = snapshot.getString("department") ?: "STAFF ATTENDANCE & BILL",
                            preparedByTitle = snapshot.getString("preparedByTitle") ?: "Jr. Ty. Clerk",
                            verifiedByTitle = snapshot.getString("verifiedByTitle") ?: "Superintendent",
                            approvedByTitle = snapshot.getString("approvedByTitle") ?: "Principal"
                        )
                        CollegeProfileManager.saveProfile(context, profile)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                } else if (snapshot != null && !snapshot.exists()) {
                    pushCollegeProfile(CollegeProfileManager.getProfile(context))
                }
            }

        // 4. Real-time Letterhead Listener
        letterHeadListener?.remove()
        letterHeadListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_LETTERHEAD)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.metadata.isFromCache) {
                    recordReads(1)
                }
                if (snapshot != null && snapshot.exists()) {
                    try {
                        val config = LetterHeadConfig(
                            referenceNo = snapshot.getString("referenceNo") ?: LetterHeadConfig.DEFAULT_REF_NO,
                            outwardDate = snapshot.getString("outwardDate") ?: "",
                            addressee = snapshot.getString("addressee") ?: LetterHeadConfig.DEFAULT_ADDRESSEE,
                            subjectTemplate = snapshot.getString("subjectTemplate") ?: LetterHeadConfig.DEFAULT_SUBJECT,
                            paragraph1 = snapshot.getString("paragraph1") ?: LetterHeadConfig.DEFAULT_PARA1,
                            paragraph2Template = snapshot.getString("paragraph2Template") ?: LetterHeadConfig.DEFAULT_PARA2,
                            signatoryName = snapshot.getString("signatoryName") ?: LetterHeadConfig.DEFAULT_SIGNATORY_NAME,
                            signatoryDesignation = snapshot.getString("signatoryDesignation") ?: LetterHeadConfig.DEFAULT_SIGNATORY_DESIG
                        )
                        LetterHeadPreferences.saveConfig(context, config)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                } else if (snapshot != null && !snapshot.exists()) {
                    pushLetterHeadConfig(LetterHeadPreferences.getConfig(context))
                }
            }

        // 5. Real-time Active Session Listener
        activeSessionListener?.remove()
        activeSessionListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_ACTIVE_SESSION)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.metadata.isFromCache) {
                    recordReads(1)
                }
                if (snapshot != null && snapshot.exists()) {
                    val activeId = (snapshot.get("activeSessionId") as? Number)?.toLong()
                    if (activeId != null && activeId > 0L) {
                        CoroutineScope(Dispatchers.Main).launch {
                            onActiveSessionChanged?.invoke(activeId)
                        }
                    }
                }
            }

        // 6. Real-time Admin Security PIN Hash Listener
        securityConfigListener?.remove()
        securityConfigListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_SECURITY_CONFIG)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.metadata.isFromCache) {
                    recordReads(1)
                }
                if (snapshot != null && snapshot.exists()) {
                    val hash = snapshot.getString("adminPinHash") ?: ""
                    val len = (snapshot.get("adminPinLength") as? Number)?.toInt() ?: 4
                    if (hash.isNotBlank()) {
                        com.uom.vvdmc.ntsc.ui.components.AppLockManager.setSyncedAdminPinHash(context, hash, len)
                    }

                    val adminToken = snapshot.getString("adminRevokeToken") ?: ""
                    currentAdminRevokeToken = adminToken

                    @Suppress("UNCHECKED_CAST")
                    val rawEmpTokens = snapshot.get("employeeRevokeTokens") as? Map<String, Any?>
                    val parsedEmpTokens = rawEmpTokens?.mapNotNull { (k, v) ->
                        val str = v as? String
                        if (str != null) k to str else null
                    }?.toMap() ?: emptyMap()
                    currentEmployeeRevokeTokens = parsedEmpTokens

                    val activeRole = AppSettingsManager.currentUserRole
                    val activeEmpId = AppSettingsManager.currentEmployeeId
                    if (activeRole == UserRoleType.ADMIN) {
                        val seen = AppSettingsManager.getSeenAdminRevokeToken(context)
                        if (seen == null) {
                            AppSettingsManager.setSeenAdminRevokeToken(context, adminToken)
                        } else if (shouldForceLogoutForRevokeToken(seen, adminToken)) {
                            CoroutineScope(Dispatchers.Main).launch {
                                onSessionRevoked?.invoke(UserRoleType.ADMIN, null)
                            }
                        }
                    } else if (activeRole == UserRoleType.EMPLOYEE && activeEmpId != null && activeEmpId > 0L) {
                        val cloudEmpToken = parsedEmpTokens[activeEmpId.toString()] ?: ""
                        val seen = AppSettingsManager.getSeenEmployeeRevokeToken(context)
                        if (seen == null) {
                            AppSettingsManager.setSeenEmployeeRevokeToken(context, cloudEmpToken)
                        } else if (shouldForceLogoutForRevokeToken(seen, cloudEmpToken)) {
                            CoroutineScope(Dispatchers.Main).launch {
                                onSessionRevoked?.invoke(UserRoleType.EMPLOYEE, activeEmpId)
                            }
                        }
                    }
                } else if (snapshot != null && !snapshot.exists()) {
                    val localHash = com.uom.vvdmc.ntsc.ui.components.AppLockManager.getAdminPinHash(context)
                    val localLen = com.uom.vvdmc.ntsc.ui.components.AppLockManager.getPinLength(context)
                    if (localHash.isNotBlank()) {
                        pushAdminPinHash(localHash, localLen)
                    }
                }
            }

        // 7. Real-time In-App Update Config Listeners
        employeeAppUpdateListener?.remove()
        employeeAppUpdateListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_APP_UPDATE_EMPLOYEE)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.metadata.isFromCache) {
                    recordReads(1)
                }
                if (snapshot != null && snapshot.exists()) {
                    latestEmployeeAppUpdate = parseAppUpdateSnapshot(snapshot)
                } else if (snapshot != null && !snapshot.exists()) {
                    latestEmployeeAppUpdate = null
                }
            }

        adminAppUpdateListener?.remove()
        if (BuildConfig.IS_ADMIN_APP) {
            adminAppUpdateListener = firestore.collection(COLLECTION_APP_DATA)
                .document(DOC_APP_UPDATE_ADMIN)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null && snapshot.metadata.hasPendingWrites()) {
                        return@addSnapshotListener
                    }
                    if (snapshot != null && !snapshot.metadata.isFromCache) {
                        recordReads(1)
                    }
                    if (snapshot != null && snapshot.exists()) {
                        latestAdminAppUpdate = parseAppUpdateSnapshot(snapshot)
                    } else if (snapshot != null && !snapshot.exists()) {
                        latestAdminAppUpdate = null
                    }
                }
        }
    }

    private fun parseAppUpdateSnapshot(snapshot: com.google.firebase.firestore.DocumentSnapshot): AppUpdateConfig? {
        val isActive = snapshot.getBoolean("isActive") ?: true
        val versionCode = (snapshot.get("versionCode") as? Number)?.toLong() ?: 0L
        val downloadUrl = snapshot.getString("downloadUrl")?.trim().orEmpty()
        return if (isActive && versionCode > 0L && downloadUrl.isNotBlank()) {
            AppUpdateConfig(
                versionCode = versionCode,
                versionName = snapshot.getString("versionName")?.trim().orEmpty(),
                downloadUrl = downloadUrl,
                releaseNotes = snapshot.getString("releaseNotes")?.trim().orEmpty(),
                sha256 = snapshot.getString("sha256")?.trim().orEmpty(),
                isMandatory = snapshot.getBoolean("isMandatory") ?: false,
                publishedAtMillis = (snapshot.get("publishedAtMillis") as? Number)?.toLong() ?: 0L,
                publishedBy = snapshot.getString("publishedBy") ?: "Admin"
            )
        } else {
            null
        }
    }

    private fun updateSyncSuccess() {
        syncStatus = SyncStatus.SYNCED
        val timeStr = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date())
        lastSyncText = "Synced at $timeStr"
    }

    // --- Push Changes to Cloud Firestore ---

    fun pushActiveSessionId(activeSessionId: Long) {
        if (activeSessionId <= 0L) return
        val data = mapOf(
            "activeSessionId" to activeSessionId,
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_ACTIVE_SESSION)
            .set(data, SetOptions.merge())
    }

    fun pushEmployees(employees: List<Employee>) {
        syncStatus = SyncStatus.SYNCING

        val list = employees.map { emp ->
            mapOf(
                "id" to emp.id,
                "name" to emp.name,
                "designation" to emp.designation,
                "bankAccountNo" to emp.bankAccountNo,
                "ifscCode" to emp.ifscCode,
                "perDayRate" to emp.perDayRate,
                "displayOrder" to emp.displayOrder,
                "gender" to emp.gender,
                "marathiName" to emp.customMarathiName,
                "password" to emp.password,
                "profilePhotoBase64" to emp.profilePhotoBase64,
                "isActive" to emp.isActive
            )
        }

        val data = mapOf(
            "employees" to list,
            "updatedAt" to System.currentTimeMillis()
        )

        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_EMPLOYEES)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                updateSyncSuccess()
            }
            .addOnFailureListener {
                syncStatus = SyncStatus.OFFLINE
            }
    }

    fun sanitizeDailyStatusForFirestore(dailyStatus: Map<String, String>): Map<String, String> {
        val safeStatus = mutableMapOf<String, String>()
        for ((k, v) in dailyStatus) {
            val safeKey = when {
                k == "__APPEAL_NOTE__" -> StaffAttendanceEntry.APPEAL_NOTE_KEY
                k.startsWith("__") && k.endsWith("__") -> k.removePrefix("__").removeSuffix("__")
                else -> k
            }
            if (safeKey.isNotBlank()) {
                safeStatus[safeKey] = v
            }
        }
        return safeStatus
    }

    fun pushSession(session: AttendanceSession, entries: List<StaffAttendanceEntry>) {
        syncStatus = SyncStatus.SYNCING

        val attendanceList = entries.map { entry ->
            mapOf(
                "employeeId" to entry.employee.id,
                "daysAttended" to entry.daysAttended,
                "dailyStatus" to sanitizeDailyStatusForFirestore(entry.dailyStatus)
            )
        }

        val data = mapOf(
            "id" to session.id,
            "title" to session.title,
            "monthYear" to session.monthYear,
            "dateColumns" to session.dateColumns,
            "dayNames" to session.dayNames,
            "sundayDate" to session.sundayDate,
            "holidayDates" to session.holidayDates,
            "createdAt" to session.createdAt,
            "isPaid" to session.isPaid,
            "paidDate" to session.paidDate,
            "isLocked" to session.isLocked,
            "dailyPayRate" to session.dailyPayRate,
            "updatedAt" to System.currentTimeMillis(),
            "attendance" to attendanceList
        )

        try {
            recordWrites(1)
            firestore.collection(COLLECTION_SESSIONS)
                .document(session.id.toString())
                .set(data, SetOptions.merge())
                .addOnSuccessListener {
                    updateSyncSuccess()
                }
                .addOnFailureListener { e ->
                    android.util.Log.e("FirebaseSyncManager", "Failed to push session ${session.id}: ${e.message}", e)
                    syncStatus = SyncStatus.OFFLINE
                    lastSyncText = "Sync failed: ${e.localizedMessage ?: "Offline"}"
                }
        } catch (e: Exception) {
            android.util.Log.e("FirebaseSyncManager", "Invalid payload pushing session ${session.id}: ${e.message}", e)
            syncStatus = SyncStatus.ERROR
            lastSyncText = "Sync error: ${e.localizedMessage ?: "Invalid data"}"
        }
    }

    fun pushEmployeeSessionEntry(session: AttendanceSession, entry: StaffAttendanceEntry) {
        syncStatus = SyncStatus.SYNCING
        val docRef = firestore.collection(COLLECTION_SESSIONS).document(session.id.toString())
        val updatedEntryMap = mapOf(
            "employeeId" to entry.employee.id,
            "daysAttended" to entry.daysAttended,
            "dailyStatus" to sanitizeDailyStatusForFirestore(entry.dailyStatus)
        )

        recordReads(1)
        recordWrites(1)
        firestore.runTransaction { tx ->
            val snap = tx.get(docRef)
            val currentList = (snap.get("attendance") as? List<*>)
                ?.mapNotNull { it as? Map<*, *> }
                ?.mapNotNull { raw ->
                    val empId = (raw["employeeId"] as? Number)?.toLong() ?: return@mapNotNull null
                    val safeDaily = (raw["dailyStatus"] as? Map<*, *>)
                        ?.mapNotNull { (k, v) -> if (k != null && v != null) k.toString() to v.toString() else null }
                        ?.toMap() ?: emptyMap()
                    empId to mapOf(
                        "employeeId" to empId,
                        "daysAttended" to ((raw["daysAttended"] as? Number)?.toInt() ?: 0),
                        "dailyStatus" to sanitizeDailyStatusForFirestore(safeDaily)
                    )
                }
                ?.toMap()
                ?.toMutableMap()
                ?: mutableMapOf()

            currentList[entry.employee.id] = updatedEntryMap

            val payload = mapOf(
                "id" to session.id,
                "title" to session.title,
                "monthYear" to session.monthYear,
                "dateColumns" to session.dateColumns,
                "dayNames" to session.dayNames,
                "sundayDate" to session.sundayDate,
                "holidayDates" to session.holidayDates,
                "createdAt" to session.createdAt,
                "isPaid" to session.isPaid,
                "paidDate" to session.paidDate,
                "isLocked" to session.isLocked,
                "dailyPayRate" to session.dailyPayRate,
                "updatedAt" to System.currentTimeMillis(),
                "attendance" to currentList.values.toList()
            )
            tx.set(docRef, payload, SetOptions.merge())
        }.addOnSuccessListener {
            updateSyncSuccess()
        }.addOnFailureListener {
            // Fallback to queued offline write if transaction cannot run offline
            val fallbackData = mapOf(
                "id" to session.id,
                "title" to session.title,
                "monthYear" to session.monthYear,
                "dateColumns" to session.dateColumns,
                "dayNames" to session.dayNames,
                "sundayDate" to session.sundayDate,
                "holidayDates" to session.holidayDates,
                "createdAt" to session.createdAt,
                "isPaid" to session.isPaid,
                "paidDate" to session.paidDate,
                "isLocked" to session.isLocked,
                "dailyPayRate" to session.dailyPayRate,
                "updatedAt" to System.currentTimeMillis()
            )
            docRef.set(fallbackData, SetOptions.merge())
            syncStatus = SyncStatus.OFFLINE
            lastSyncText = "Offline (Saved Locally)"
        }
    }

    fun replaceAllSessionsInCloud(
        validSessionIds: Set<Long>,
        sessionsWithEntries: List<Pair<AttendanceSession, List<StaffAttendanceEntry>>>
    ) {
        firestore.collection(COLLECTION_SESSIONS)
            .get()
            .addOnSuccessListener { snapshot ->
                recordReads(snapshot.size().coerceAtLeast(1))
                val batch = firestore.batch()
                var deletes = 0
                for (doc in snapshot.documents) {
                    val docId = (doc.get("id") as? Number)?.toLong() ?: doc.id.toLongOrNull()
                    if (docId == null || docId !in validSessionIds) {
                        batch.delete(doc.reference)
                        deletes++
                    }
                }
                if (deletes > 0) {
                    recordDeletes(deletes)
                    batch.commit()
                }
                for ((sess, entries) in sessionsWithEntries) {
                    pushSession(sess, entries)
                }
            }
            .addOnFailureListener {
                for ((sess, entries) in sessionsWithEntries) {
                    pushSession(sess, entries)
                }
            }
    }

    fun deleteSession(sessionId: Long) {
        recordDeletes(1)
        firestore.collection(COLLECTION_SESSIONS)
            .document(sessionId.toString())
            .delete()
    }

    fun pushCollegeProfile(profile: CollegeProfile) {
        val data = mapOf(
            "collegeName" to profile.collegeName,
            "collegeCode" to profile.collegeCode,
            "department" to profile.department,
            "preparedByTitle" to profile.preparedByTitle,
            "verifiedByTitle" to profile.verifiedByTitle,
            "approvedByTitle" to profile.approvedByTitle,
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_PROFILE)
            .set(data, SetOptions.merge())
    }

    fun pushLetterHeadConfig(config: LetterHeadConfig) {
        val data = mapOf(
            "referenceNo" to config.referenceNo,
            "outwardDate" to config.outwardDate,
            "addressee" to config.addressee,
            "subjectTemplate" to config.subjectTemplate,
            "paragraph1" to config.paragraph1,
            "paragraph2Template" to config.paragraph2Template,
            "signatoryName" to config.signatoryName,
            "signatoryDesignation" to config.signatoryDesignation,
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_LETTERHEAD)
            .set(data, SetOptions.merge())
    }

    fun pushAdminPinHash(pinHash: String, pinLength: Int) {
        if (pinHash.isBlank()) return
        val data = mapOf(
            "adminPinHash" to pinHash,
            "adminPinLength" to pinLength.coerceIn(4, 6),
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_SECURITY_CONFIG)
            .set(data, SetOptions.merge())
    }

    fun revokeAllAdminSessions(): String {
        val token = java.util.UUID.randomUUID().toString()
        currentAdminRevokeToken = token
        val data = mapOf(
            "adminRevokeToken" to token,
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_SECURITY_CONFIG)
            .set(data, SetOptions.merge())
        return token
    }

    fun revokeEmployeeSessions(employeeId: Long): String {
        val token = java.util.UUID.randomUUID().toString()
        val updated = currentEmployeeRevokeTokens.toMutableMap()
        updated[employeeId.toString()] = token
        currentEmployeeRevokeTokens = updated
        val data = mapOf(
            "employeeRevokeTokens" to mapOf(employeeId.toString() to token),
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_SECURITY_CONFIG)
            .set(data, SetOptions.merge())
        return token
    }

    fun pushAllLocalSessionsToCloud(db: StaffDatabase) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val sessions = db.getAllSessions()
                for (s in sessions) {
                    val entries = db.getStaffAttendanceForSession(s.id)
                    pushSession(s, entries)
                }
            } catch (_: Exception) {}
        }
    }

    fun manualSyncAll(context: Context, db: StaffDatabase, onComplete: (Boolean) -> Unit) {
        syncStatus = SyncStatus.SYNCING
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 1. Upload employees
                val employees = db.getAllEmployees()
                if (employees.isNotEmpty()) {
                    pushEmployees(employees)
                }

                // 2. Upload all sessions
                val sessions = db.getAllSessions()
                for (s in sessions) {
                    val entries = db.getStaffAttendanceForSession(s.id)
                    pushSession(s, entries)
                }

                // 3. Upload profile and letterhead
                pushCollegeProfile(CollegeProfileManager.getProfile(context))
                pushLetterHeadConfig(LetterHeadPreferences.getConfig(context))

                // 4. Refresh separated local log backup files
                ActivityLogger.syncAllLocalLogsToBackupFiles(context, db)

                CoroutineScope(Dispatchers.Main).launch {
                    updateSyncSuccess()
                    onComplete(true)
                }
            } catch (e: Exception) {
                CoroutineScope(Dispatchers.Main).launch {
                    syncStatus = SyncStatus.ERROR
                    lastSyncText = "Sync error: ${e.localizedMessage}"
                    onComplete(false)
                }
            }
        }
    }

    // --- In-App Work Helpdesk Chat (Peer + Admin Transparency + Dynamic Quota) ---

    fun normalizeHelpdeskMessageText(raw: String): String {
        return raw.trim().take(HelpdeskConfig.MAX_MESSAGE_LENGTH)
    }

    fun getDailyLimitForUsers(totalUsersCount: Int): Int {
        return HelpdeskConfig.calculatePerUserDailyLimit(helpdeskDailyOrgPool, totalUsersCount)
    }

    fun getSentMessagesToday(userId: Long): Int {
        val currentIstDate = HelpdeskConfig.getIstDateKey()
        if (currentIstDate != helpdeskTodayDateKey) {
            return 0
        }
        return helpdeskTodayUsageMap[userId] ?: 0
    }

    fun getRemainingMessagesToday(userId: Long, totalUsersCount: Int): Int {
        val limit = getDailyLimitForUsers(totalUsersCount)
        val used = getSentMessagesToday(userId)
        return (limit - used).coerceAtLeast(0)
    }

    fun getTotalUsedMessagesToday(): Int {
        val currentIstDate = HelpdeskConfig.getIstDateKey()
        if (currentIstDate != helpdeskTodayDateKey) {
            return 0
        }
        return helpdeskTodayUsageMap.values.sum()
    }

    private fun parseHelpdeskThread(doc: DocumentSnapshot): HelpdeskThread? {
        if (!doc.exists()) return null
        val threadId = doc.getString("threadId") ?: doc.id
        val inferredType = doc.getString("threadType")
            ?: if (threadId.startsWith("peer_")) HelpdeskConfig.TYPE_PEER else HelpdeskConfig.TYPE_ADMIN_STAFF

        val rawParticipants = (doc.get("participantIds") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toLong() }
            ?: emptyList()
        val legacyEmpId = (doc.get("employeeId") as? Number)?.toLong() ?: doc.id.toLongOrNull()
        val participantIds = if (rawParticipants.isNotEmpty()) {
            rawParticipants
        } else if (inferredType == HelpdeskConfig.TYPE_ADMIN_STAFF && legacyEmpId != null) {
            listOf(HelpdeskConfig.ADMIN_USER_ID, legacyEmpId)
        } else {
            emptyList()
        }

        val participantNames = (doc.get("participantNames") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> if (k != null && v != null) k.toString() to v.toString() else null }
            ?.toMap()
            ?: if (legacyEmpId != null) {
                mapOf(
                    HelpdeskConfig.ADMIN_USER_ID.toString() to "Admin",
                    legacyEmpId.toString() to (doc.getString("employeeName") ?: "")
                )
            } else emptyMap()

        val participantDesignations = (doc.get("participantDesignations") as? Map<*, *>)
            ?.mapNotNull { (k, v) -> if (k != null && v != null) k.toString() to v.toString() else null }
            ?.toMap()
            ?: if (legacyEmpId != null) {
                mapOf(
                    HelpdeskConfig.ADMIN_USER_ID.toString() to "Administrator",
                    legacyEmpId.toString() to (doc.getString("employeeDesignation") ?: "")
                )
            } else emptyMap()

        val rawUnreadMap = (doc.get("unreadCounts") as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                val count = (v as? Number)?.toInt()
                if (k != null && count != null) k.toString() to count else null
            }?.toMap()
        val unreadCounts = if (!rawUnreadMap.isNullOrEmpty()) {
            rawUnreadMap
        } else if (legacyEmpId != null) {
            mapOf(
                HelpdeskConfig.ADMIN_USER_ID.toString() to ((doc.get("unreadByAdmin") as? Number)?.toInt() ?: 0),
                legacyEmpId.toString() to ((doc.get("unreadByEmployee") as? Number)?.toInt() ?: 0)
            )
        } else emptyMap()

        val lastSenderRole = doc.getString("lastSenderRole") ?: ""
        val lastSenderId = (doc.get("lastSenderId") as? Number)?.toLong()
            ?: if (lastSenderRole == HelpdeskConfig.ROLE_ADMIN) HelpdeskConfig.ADMIN_USER_ID else (legacyEmpId ?: 0L)

        return HelpdeskThread(
            threadId = threadId,
            threadType = inferredType,
            participantIds = participantIds,
            participantNames = participantNames,
            participantDesignations = participantDesignations,
            lastMessage = doc.getString("lastMessage") ?: "",
            lastSenderRole = lastSenderRole,
            lastSenderId = lastSenderId,
            lastTopic = doc.getString("lastTopic") ?: "",
            lastTimestamp = (doc.get("lastTimestamp") as? Number)?.toLong() ?: 0L,
            unreadCounts = unreadCounts
        )
    }

    private fun attachTodayUsageListener(dateKey: String) {
        helpdeskUsageListener?.remove()
        helpdeskTodayDateKey = dateKey
        helpdeskTodayUsageMap = emptyMap()

        helpdeskUsageListener = firestore.collection(COLLECTION_HELPDESK_USAGE)
            .document(dateKey)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (!snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    recordReads(1)
                }
                if (snapshot.exists()) {
                    val rawCounts = (snapshot.get("counts") as? Map<*, *>)
                        ?.mapNotNull { (k, v) ->
                            val uid = k?.toString()?.toLongOrNull()
                            val cnt = (v as? Number)?.toInt()
                            if (uid != null && cnt != null) uid to cnt else null
                        }?.toMap() ?: emptyMap()
                    helpdeskTodayUsageMap = rawCounts
                } else {
                    helpdeskTodayUsageMap = emptyMap()
                }
            }
    }

    fun refreshHelpdeskDateIfNeeded() {
        val currentIstDate = HelpdeskConfig.getIstDateKey()
        if (currentIstDate != helpdeskTodayDateKey) {
            attachTodayUsageListener(currentIstDate)
        }
    }

    fun startHelpdeskSync(
        context: Context,
        userRole: UserRoleType,
        employeeId: Long?
    ) {
        initQuotaTracker(context)
        helpdeskThreadsListener?.remove()
        helpdeskThreadsListener = null
        helpdeskLegacyAdminListener?.remove()
        helpdeskLegacyAdminListener = null
        helpdeskConfigListener?.remove()
        helpdeskConfigListener = null
        helpdeskUsageListener?.remove()
        helpdeskUsageListener = null
        helpdeskThreadCache.clear()
        hasLoadedInitialHelpdesk = false

        if (userRole == UserRoleType.NONE) {
            helpdeskThreads = emptyList()
            helpdeskTodayUsageMap = emptyMap()
            currentlyOpenChatThreadId = null
            return
        }

        // Listen to adjustable org daily pool config (1 doc)
        helpdeskConfigListener = firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_HELPDESK_CONFIG)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (!snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    recordReads(1)
                }
                if (snapshot.exists()) {
                    val pool = (snapshot.get("dailyOrgPool") as? Number)?.toInt()
                        ?: HelpdeskConfig.DEFAULT_ORG_DAILY_POOL
                    helpdeskDailyOrgPool = pool.coerceIn(
                        HelpdeskConfig.MIN_ORG_DAILY_POOL,
                        HelpdeskConfig.MAX_ORG_DAILY_POOL
                    )
                } else {
                    helpdeskDailyOrgPool = HelpdeskConfig.DEFAULT_ORG_DAILY_POOL
                }
            }

        // Listen to today's IST usage document (1 doc)
        attachTodayUsageListener(HelpdeskConfig.getIstDateKey())

        if (userRole == UserRoleType.ADMIN) {
            // Admin listens to all threads (Direct + Peer Audit for full transparency)
            helpdeskThreadsListener = firestore.collection(COLLECTION_HELPDESK_THREADS)
                .addSnapshotListener { querySnapshot, error ->
                    if (error != null || querySnapshot == null) return@addSnapshotListener
                    if (!querySnapshot.metadata.isFromCache && !querySnapshot.metadata.hasPendingWrites()) {
                        val changes = querySnapshot.documentChanges.size
                        recordReads(if (changes > 0) changes else if (querySnapshot.isEmpty) 1 else 0)
                    }
                    val parsed = querySnapshot.documents
                        .mapNotNull { parseHelpdeskThread(it) }
                        .sortedByDescending { it.lastTimestamp }

                    if (!hasLoadedInitialHelpdesk) {
                        hasLoadedInitialHelpdesk = true
                        parsed.forEach { t ->
                            lastNotifiedHelpdeskTs[t.threadId] = t.lastTimestamp
                        }
                    } else if (!querySnapshot.metadata.hasPendingWrites()) {
                        for (t in parsed) {
                            // Only send push notifications to Admin for direct Admin-Staff threads
                            if (t.threadType == HelpdeskConfig.TYPE_ADMIN_STAFF) {
                                val prevTs = lastNotifiedHelpdeskTs[t.threadId] ?: 0L
                                val unread = t.unreadFor(HelpdeskConfig.ADMIN_USER_ID)
                                if (unread > 0 &&
                                    t.lastSenderId != HelpdeskConfig.ADMIN_USER_ID &&
                                    t.lastTimestamp > prevTs
                                ) {
                                    lastNotifiedHelpdeskTs[t.threadId] = t.lastTimestamp
                                    if (currentlyOpenChatThreadId != t.threadId) {
                                        val empId = t.primaryEmployeeId()
                                        val senderName = t.participantNames[empId.toString()]
                                            ?.ifBlank { "Staff #$empId" } ?: "Staff #$empId"
                                        AttendanceReminderReceiver().sendHelpdeskNotification(
                                            context = context,
                                            senderName = senderName,
                                            messagePreview = t.lastMessage,
                                            threadId = t.threadId,
                                            isToAdmin = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                    helpdeskThreads = parsed
                }
        } else if (userRole == UserRoleType.EMPLOYEE && employeeId != null && employeeId > 0L) {
            fun handleEmployeeThreadUpdate(updatedThreads: List<HelpdeskThread>, hasPendingWrites: Boolean) {
                updatedThreads.forEach { t ->
                    helpdeskThreadCache[t.threadId] = t
                }
                val merged = helpdeskThreadCache.values.sortedByDescending { it.lastTimestamp }
                if (!hasLoadedInitialHelpdesk) {
                    hasLoadedInitialHelpdesk = true
                    merged.forEach { t ->
                        lastNotifiedHelpdeskTs[t.threadId] = t.lastTimestamp
                    }
                } else if (!hasPendingWrites) {
                    for (t in updatedThreads) {
                        val prevTs = lastNotifiedHelpdeskTs[t.threadId] ?: 0L
                        val unread = t.unreadFor(employeeId)
                        if (unread > 0 &&
                            t.lastSenderId != employeeId &&
                            t.lastTimestamp > prevTs
                        ) {
                            lastNotifiedHelpdeskTs[t.threadId] = t.lastTimestamp
                            if (currentlyOpenChatThreadId != t.threadId) {
                                val senderName = if (t.lastSenderId == HelpdeskConfig.ADMIN_USER_ID) {
                                    "Admin"
                                } else {
                                    t.participantNames[t.lastSenderId.toString()]
                                        ?.ifBlank { "Colleague" } ?: "Colleague"
                                }
                                AttendanceReminderReceiver().sendHelpdeskNotification(
                                    context = context,
                                    senderName = senderName,
                                    messagePreview = t.lastMessage,
                                    threadId = t.threadId,
                                    isToAdmin = false
                                )
                            }
                        }
                    }
                }
                helpdeskThreads = merged
            }

            // Listen to all threads containing this employee (Admin + Peer threads)
            helpdeskThreadsListener = firestore.collection(COLLECTION_HELPDESK_THREADS)
                .whereArrayContains("participantIds", employeeId)
                .addSnapshotListener { querySnapshot, error ->
                    if (error != null || querySnapshot == null) return@addSnapshotListener
                    if (!querySnapshot.metadata.isFromCache && !querySnapshot.metadata.hasPendingWrites()) {
                        val changes = querySnapshot.documentChanges.size
                        recordReads(if (changes > 0) changes else if (querySnapshot.isEmpty) 1 else 0)
                    }
                    val parsed = querySnapshot.documents.mapNotNull { parseHelpdeskThread(it) }
                    handleEmployeeThreadUpdate(parsed, querySnapshot.metadata.hasPendingWrites())
                }

            // Also listen to legacy single-doc Admin thread id for backward compatibility
            helpdeskLegacyAdminListener = firestore.collection(COLLECTION_HELPDESK_THREADS)
                .document(HelpdeskConfig.adminThreadId(employeeId))
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    if (!snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                        recordReads(1)
                    }
                    val parsed = parseHelpdeskThread(snapshot)
                    if (parsed != null) {
                        handleEmployeeThreadUpdate(listOf(parsed), snapshot.metadata.hasPendingWrites())
                    }
                }
        }
    }

    fun pushHelpdeskDailyOrgPool(
        newPool: Int,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val safePool = newPool.coerceIn(
            HelpdeskConfig.MIN_ORG_DAILY_POOL,
            HelpdeskConfig.MAX_ORG_DAILY_POOL
        )
        helpdeskDailyOrgPool = safePool
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(DOC_HELPDESK_CONFIG)
            .set(
                mapOf(
                    "dailyOrgPool" to safePool,
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { onComplete(false) }
    }

    fun listenToHelpdeskMessages(
        threadId: String,
        limit: Long = HelpdeskConfig.DEFAULT_PAGE_LIMIT,
        onMessagesUpdated: (List<HelpdeskMessage>) -> Unit
    ): ListenerRegistration {
        return firestore.collection(COLLECTION_HELPDESK_THREADS)
            .document(threadId)
            .collection(SUBCOLLECTION_MESSAGES)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limitToLast(limit)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (!snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    val changes = snapshot.documentChanges.size
                    recordReads(if (changes > 0) changes else if (snapshot.isEmpty) 1 else 0)
                }
                val msgs = snapshot.documents.mapNotNull { doc ->
                    val text = doc.getString("text") ?: return@mapNotNull null
                    HelpdeskMessage(
                        id = doc.getString("id") ?: doc.id,
                        senderRole = doc.getString("senderRole") ?: HelpdeskConfig.ROLE_EMPLOYEE,
                        senderId = (doc.get("senderId") as? Number)?.toLong() ?: 0L,
                        senderName = doc.getString("senderName") ?: "",
                        text = text,
                        topic = doc.getString("topic") ?: "",
                        timestamp = (doc.get("timestamp") as? Number)?.toLong() ?: 0L
                    )
                }
                onMessagesUpdated(msgs)
            }
    }

    fun sendHelpdeskMessage(
        threadId: String,
        threadType: String,
        participantIds: List<Long>,
        participantNames: Map<String, String>,
        participantDesignations: Map<String, String>,
        senderRole: String,
        senderId: Long,
        senderName: String,
        rawText: String,
        topic: String = "",
        totalUsersCount: Int = 7,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val cleanText = normalizeHelpdeskMessageText(rawText)
        if (cleanText.isBlank() || threadId.isBlank()) {
            onComplete(false)
            return
        }

        val todayKey = HelpdeskConfig.getIstDateKey()
        if (todayKey != helpdeskTodayDateKey) {
            attachTodayUsageListener(todayKey)
        }
        val remaining = getRemainingMessagesToday(senderId, totalUsersCount)
        if (remaining <= 0) {
            onComplete(false)
            return
        }

        val now = System.currentTimeMillis()
        val threadRef = firestore.collection(COLLECTION_HELPDESK_THREADS).document(threadId)
        val msgRef = threadRef.collection(SUBCOLLECTION_MESSAGES).document()
        val usageRef = firestore.collection(COLLECTION_HELPDESK_USAGE).document(todayKey)

        val msgPayload = mapOf(
            "id" to msgRef.id,
            "senderRole" to senderRole,
            "senderId" to senderId,
            "senderName" to senderName,
            "text" to cleanText,
            "topic" to topic,
            "timestamp" to now
        )

        val unreadUpdate = mutableMapOf<String, Any>()
        for (pid in participantIds) {
            if (pid == senderId) {
                unreadUpdate[pid.toString()] = 0
            } else {
                unreadUpdate[pid.toString()] = FieldValue.increment(1)
            }
        }

        val threadPayload = mutableMapOf<String, Any>(
            "threadId" to threadId,
            "threadType" to threadType,
            "participantIds" to participantIds,
            "participantNames" to participantNames,
            "participantDesignations" to participantDesignations,
            "lastMessage" to cleanText,
            "lastSenderRole" to senderRole,
            "lastSenderId" to senderId,
            "lastTopic" to topic,
            "lastTimestamp" to now,
            "unreadCounts" to unreadUpdate
        )

        // Keep legacy fields synced on ADMIN_STAFF threads
        if (threadType == HelpdeskConfig.TYPE_ADMIN_STAFF) {
            val empId = participantIds.firstOrNull { it != HelpdeskConfig.ADMIN_USER_ID } ?: 0L
            threadPayload["employeeId"] = empId
            threadPayload["employeeName"] = participantNames[empId.toString()] ?: ""
            threadPayload["employeeDesignation"] = participantDesignations[empId.toString()] ?: ""
            if (senderId == HelpdeskConfig.ADMIN_USER_ID) {
                threadPayload["unreadByAdmin"] = 0
                threadPayload["unreadByEmployee"] = FieldValue.increment(1)
            } else {
                threadPayload["unreadByEmployee"] = 0
                threadPayload["unreadByAdmin"] = FieldValue.increment(1)
            }
        }

        val usagePayload = mapOf(
            "date" to todayKey,
            "counts" to mapOf(senderId.toString() to FieldValue.increment(1)),
            "updatedAt" to now
        )

        // Optimistically update local usage count to guard against rapid double-taps
        val updatedUsage = helpdeskTodayUsageMap.toMutableMap()
        updatedUsage[senderId] = (updatedUsage[senderId] ?: 0) + 1
        helpdeskTodayUsageMap = updatedUsage

        val batch = firestore.batch()
        batch.set(msgRef, msgPayload)
        batch.set(threadRef, threadPayload, SetOptions.merge())
        batch.set(usageRef, usagePayload, SetOptions.merge())
        recordWrites(3)
        batch.commit()
            .addOnSuccessListener {
                updateSyncSuccess()
                onComplete(true)
            }
            .addOnFailureListener { e ->
                // Revert optimistic local increment on failure
                val reverted = helpdeskTodayUsageMap.toMutableMap()
                reverted[senderId] = ((reverted[senderId] ?: 1) - 1).coerceAtLeast(0)
                helpdeskTodayUsageMap = reverted
                android.util.Log.e("FirebaseSyncManager", "Failed to send helpdesk message: ${e.message}", e)
                onComplete(false)
            }
    }

    fun markHelpdeskThreadRead(threadId: String, readerUserId: Long) {
        if (threadId.isBlank()) return
        val existing = helpdeskThreads.firstOrNull { it.threadId == threadId } ?: return
        // Only participants clear their own unread count (Admin read-only audit does NOT clear peer unread counts!)
        if (readerUserId !in existing.participantIds) return
        if (existing.unreadFor(readerUserId) <= 0) return

        val payload = mutableMapOf<String, Any>(
            "unreadCounts" to mapOf(readerUserId.toString() to 0)
        )
        if (existing.threadType == HelpdeskConfig.TYPE_ADMIN_STAFF) {
            if (readerUserId == HelpdeskConfig.ADMIN_USER_ID) {
                payload["unreadByAdmin"] = 0
            } else {
                payload["unreadByEmployee"] = 0
            }
        }

        recordWrites(1)
        firestore.collection(COLLECTION_HELPDESK_THREADS)
            .document(threadId)
            .set(payload, SetOptions.merge())
    }

    fun sendBroadcastNoticeToAllStaff(
        employees: List<Employee>,
        rawText: String,
        topic: String = "Announcement",
        onComplete: (Boolean, Int) -> Unit = { _, _ -> }
    ) {
        val cleanText = normalizeHelpdeskMessageText(rawText)
        if (cleanText.isBlank() || employees.isEmpty()) {
            onComplete(false, 0)
            return
        }

        val now = System.currentTimeMillis()
        val batch = firestore.batch()
        for (emp in employees) {
            val threadId = HelpdeskConfig.adminThreadId(emp.id)
            val threadRef = firestore.collection(COLLECTION_HELPDESK_THREADS).document(threadId)
            val msgRef = threadRef.collection(SUBCOLLECTION_MESSAGES).document()
            val participantIds = listOf(HelpdeskConfig.ADMIN_USER_ID, emp.id)
            val participantNames = mapOf(
                HelpdeskConfig.ADMIN_USER_ID.toString() to "Admin",
                emp.id.toString() to emp.name
            )
            val participantDesignations = mapOf(
                HelpdeskConfig.ADMIN_USER_ID.toString() to "Administrator",
                emp.id.toString() to emp.designation
            )
            batch.set(
                msgRef,
                mapOf(
                    "id" to msgRef.id,
                    "senderRole" to HelpdeskConfig.ROLE_ADMIN,
                    "senderId" to HelpdeskConfig.ADMIN_USER_ID,
                    "senderName" to "Admin",
                    "text" to cleanText,
                    "topic" to topic,
                    "timestamp" to now
                )
            )
            batch.set(
                threadRef,
                mapOf(
                    "threadId" to threadId,
                    "threadType" to HelpdeskConfig.TYPE_ADMIN_STAFF,
                    "participantIds" to participantIds,
                    "participantNames" to participantNames,
                    "participantDesignations" to participantDesignations,
                    "lastMessage" to cleanText,
                    "lastSenderRole" to HelpdeskConfig.ROLE_ADMIN,
                    "lastSenderId" to HelpdeskConfig.ADMIN_USER_ID,
                    "lastTopic" to topic,
                    "lastTimestamp" to now,
                    "unreadCounts" to mapOf(
                        HelpdeskConfig.ADMIN_USER_ID.toString() to 0,
                        emp.id.toString() to FieldValue.increment(1)
                    ),
                    "employeeId" to emp.id,
                    "employeeName" to emp.name,
                    "employeeDesignation" to emp.designation,
                    "unreadByAdmin" to 0,
                    "unreadByEmployee" to FieldValue.increment(1)
                ),
                SetOptions.merge()
            )
        }

        recordWrites(employees.size * 2)
        batch.commit()
            .addOnSuccessListener {
                updateSyncSuccess()
                onComplete(true, employees.size)
            }
            .addOnFailureListener {
                onComplete(false, 0)
            }
    }

    // --- Cloud Audit Logs Sync ---

    fun pushAuditLog(log: ActivityLog) {
        if (log.uid.isBlank()) return
        val payload = hashMapOf<String, Any?>(
            "uid" to log.uid,
            "timestamp" to log.timestamp,
            "category" to log.category.name,
            "actorRole" to log.actorRole,
            "actorId" to log.actorId,
            "actorName" to log.actorName,
            "targetEmployeeId" to log.targetEmployeeId,
            "targetEmployeeName" to log.targetEmployeeName,
            "sessionId" to log.sessionId,
            "sessionLabel" to log.sessionLabel,
            "action" to log.action,
            "details" to log.details,
            "deviceInfo" to log.deviceInfo
        )
        try {
            recordWrites(1)
            firestore.collection(COLLECTION_AUDIT_LOGS)
                .document(log.uid)
                .set(payload, SetOptions.merge())
        } catch (_: Exception) {}
    }

    private fun parseAuditLogDoc(doc: DocumentSnapshot): ActivityLog? {
        val uid = doc.getString("uid") ?: doc.id
        val ts = (doc.get("timestamp") as? Number)?.toLong() ?: return null
        val targetEmpId = (doc.get("targetEmployeeId") as? Number)?.toLong()?.takeIf { it > 0L }
        val sessId = (doc.get("sessionId") as? Number)?.toLong()?.takeIf { it > 0L }
        return ActivityLog(
            uid = uid,
            timestamp = ts,
            category = LogCategory.fromName(doc.getString("category")),
            actorRole = doc.getString("actorRole") ?: LogActorRole.SYSTEM,
            actorId = (doc.get("actorId") as? Number)?.toLong() ?: -1L,
            actorName = doc.getString("actorName") ?: "",
            targetEmployeeId = targetEmpId,
            targetEmployeeName = doc.getString("targetEmployeeName") ?: "",
            sessionId = sessId,
            sessionLabel = doc.getString("sessionLabel") ?: "",
            action = doc.getString("action") ?: "",
            details = doc.getString("details") ?: "",
            deviceInfo = doc.getString("deviceInfo") ?: ""
        )
    }

    private fun catchUpAuditLogsFromCloud(
        context: Context,
        db: StaffDatabase,
        afterTimestamp: Long,
        lastDoc: DocumentSnapshot? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_AUDIT_SYNC, Context.MODE_PRIVATE)
        var q = firestore.collection(COLLECTION_AUDIT_LOGS)
            .whereGreaterThan("timestamp", afterTimestamp)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .limit(500)
        if (lastDoc != null) {
            q = q.startAfter(lastDoc)
        }
        q.get().addOnSuccessListener { snapshot ->
            if (snapshot != null && !snapshot.metadata.isFromCache) {
                recordReads(snapshot.documents.size.coerceAtLeast(1))
            }
            if (snapshot == null || snapshot.isEmpty) return@addOnSuccessListener
            val parsed = snapshot.documents.mapNotNull { parseAuditLogDoc(it) }
            if (parsed.isNotEmpty()) {
                ActivityLogger.recordSyncedCloudLogs(context, db, parsed)
                val currentSaved = prefs.getLong(KEY_LAST_LOG_SYNC_TS, 0L)
                val maxTs = parsed.maxOf { it.timestamp }
                if (maxTs > currentSaved) {
                    prefs.edit().putLong(KEY_LAST_LOG_SYNC_TS, maxTs).apply()
                }
            }
            if (snapshot.documents.size >= 500) {
                catchUpAuditLogsFromCloud(
                    context = context,
                    db = db,
                    afterTimestamp = afterTimestamp,
                    lastDoc = snapshot.documents.last()
                )
            }
        }
    }

    fun startAuditLogsSync(
        context: Context,
        db: StaffDatabase,
        userRole: UserRoleType
    ) {
        initQuotaTracker(context)
        auditLogsListener?.remove()
        auditLogsListener = null
        if (userRole != UserRoleType.ADMIN) return

        val prefs = context.getSharedPreferences(PREFS_AUDIT_SYNC, Context.MODE_PRIVATE)
        val lastSyncTs = prefs.getLong(KEY_LAST_LOG_SYNC_TS, 0L)
        val queryStartTs = if (lastSyncTs > 60_000L) lastSyncTs - 60_000L else 0L

        // 1. Paginated catch-up so >500 cloud logs never stall
        catchUpAuditLogsFromCloud(context, db, queryStartTs)

        // 2. Real-time listener for newest logs across all devices
        val liveQuery = firestore.collection(COLLECTION_AUDIT_LOGS)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(150)

        auditLogsListener = liveQuery.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) return@addSnapshotListener
            if (snapshot.metadata.hasPendingWrites()) return@addSnapshotListener
            if (!snapshot.metadata.isFromCache) {
                val changes = snapshot.documentChanges.size
                recordReads(if (changes > 0) changes else if (snapshot.isEmpty) 1 else 0)
            }

            val parsed = snapshot.documents.mapNotNull { parseAuditLogDoc(it) }
            if (parsed.isNotEmpty()) {
                ActivityLogger.recordSyncedCloudLogs(context, db, parsed)
                val currentSaved = prefs.getLong(KEY_LAST_LOG_SYNC_TS, 0L)
                val maxTs = parsed.maxOf { it.timestamp }
                if (maxTs > currentSaved) {
                    prefs.edit().putLong(KEY_LAST_LOG_SYNC_TS, maxTs).apply()
                }
            }
        }
    }

    fun pruneOldCloudAuditLogs(
        daysToKeep: Int = 60,
        onComplete: (deletedCount: Int, success: Boolean) -> Unit
    ) {
        val cutoffTs = System.currentTimeMillis() - (daysToKeep.toLong() * 24L * 60L * 60L * 1000L)
        var totalDeleted = 0

        fun deleteNextBatch() {
            firestore.collection(COLLECTION_AUDIT_LOGS)
                .whereLessThan("timestamp", cutoffTs)
                .limit(400)
                .get()
                .addOnSuccessListener { snapshot ->
                    if (snapshot != null && !snapshot.metadata.isFromCache) {
                        recordReads(snapshot.documents.size.coerceAtLeast(1))
                    }
                    if (snapshot == null || snapshot.isEmpty) {
                        onComplete(totalDeleted, true)
                        return@addOnSuccessListener
                    }
                    val batch = firestore.batch()
                    snapshot.documents.forEach { batch.delete(it.reference) }
                    recordDeletes(snapshot.documents.size)
                    batch.commit()
                        .addOnSuccessListener {
                            totalDeleted += snapshot.documents.size
                            if (snapshot.documents.size >= 400) {
                                deleteNextBatch()
                            } else {
                                onComplete(totalDeleted, true)
                            }
                        }
                        .addOnFailureListener {
                            onComplete(totalDeleted, false)
                        }
                }
                .addOnFailureListener {
                    onComplete(totalDeleted, false)
                }
        }

        deleteNextBatch()
    }

    fun publishAppUpdate(
        config: AppUpdateConfig,
        target: AppUpdateTarget = currentAppTarget(),
        onResult: (success: Boolean, errorMsg: String?) -> Unit
    ) {
        val now = System.currentTimeMillis()
        val payload = mapOf(
            "isActive" to true,
            "targetApp" to target.name,
            "versionCode" to config.versionCode,
            "versionName" to config.versionName.trim(),
            "downloadUrl" to config.downloadUrl.trim(),
            "releaseNotes" to config.releaseNotes.trim(),
            "sha256" to AppUpdateConfig.normalizeSha256(config.sha256),
            "isMandatory" to config.isMandatory,
            "publishedAtMillis" to now,
            "publishedBy" to config.publishedBy.ifBlank { "Admin" }
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(target.firestoreDocId)
            .set(payload)
            .addOnSuccessListener {
                val updated = config.copy(publishedAtMillis = now)
                when (target) {
                    AppUpdateTarget.EMPLOYEE -> latestEmployeeAppUpdate = updated
                    AppUpdateTarget.ADMIN -> latestAdminAppUpdate = updated
                }
                onResult(true, null)
            }
            .addOnFailureListener { e ->
                onResult(false, e.localizedMessage ?: "Failed to publish update")
            }
    }

    fun clearAppUpdate(
        target: AppUpdateTarget = currentAppTarget(),
        onResult: (success: Boolean, errorMsg: String?) -> Unit
    ) {
        val payload = mapOf(
            "isActive" to false,
            "updatedAt" to System.currentTimeMillis()
        )
        recordWrites(1)
        firestore.collection(COLLECTION_APP_DATA)
            .document(target.firestoreDocId)
            .set(payload, SetOptions.merge())
            .addOnSuccessListener {
                when (target) {
                    AppUpdateTarget.EMPLOYEE -> latestEmployeeAppUpdate = null
                    AppUpdateTarget.ADMIN -> latestAdminAppUpdate = null
                }
                onResult(true, null)
            }
            .addOnFailureListener { e ->
                onResult(false, e.localizedMessage ?: "Failed to clear update")
            }
    }

    fun checkForAppUpdate(
        target: AppUpdateTarget = currentAppTarget(),
        onResult: (update: AppUpdateConfig?, errorMsg: String?) -> Unit
    ) {
        firestore.collection(COLLECTION_APP_DATA)
            .document(target.firestoreDocId)
            .get(Source.SERVER)
            .addOnSuccessListener { snapshot ->
                recordReads(1)
                val parsed = if (snapshot != null && snapshot.exists()) {
                    parseAppUpdateSnapshot(snapshot)
                } else {
                    null
                }
                when (target) {
                    AppUpdateTarget.EMPLOYEE -> latestEmployeeAppUpdate = parsed
                    AppUpdateTarget.ADMIN -> latestAdminAppUpdate = parsed
                }
                onResult(parsed, null)
            }
            .addOnFailureListener { e ->
                onResult(latestAppUpdateFor(target), e.localizedMessage ?: "Unable to reach server. Check your internet connection.")
            }
    }
}
