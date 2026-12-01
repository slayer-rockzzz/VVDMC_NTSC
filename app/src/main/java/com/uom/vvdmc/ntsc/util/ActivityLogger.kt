package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.data.model.ActivityLog
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogActorRole
import com.uom.vvdmc.ntsc.data.model.LogCategory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

object ActivityLogger {

    private const val MASTER_LOG_FILE = "VVDC_NTSC_All_Logs.jsonl"
    private const val ADMIN_LOG_FILE = "Admin_Changes_Log.jsonl"
    private const val SYSTEM_LOG_FILE = "System_Cloud_Log.jsonl"
    private const val INTERNAL_MIRROR_DIR = "audit_logs_mirror"

    private val logExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    var logsRevision by mutableIntStateOf(0)
        private set

    fun notifyLogsChanged() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            logsRevision++
        } else {
            mainHandler.post { logsRevision++ }
        }
    }

    fun getBackupLogsDirectory(context: Context): File {
        val baseDir = CsvAndBackupHelper.getVvdcBackupDirectory(context)
        val logsDir = File(baseDir, "Logs")
        if (!logsDir.exists()) {
            logsDir.mkdirs()
        }
        return logsDir
    }

    private fun getInternalMirrorDirectory(context: Context): File {
        val mirrorDir = File(context.filesDir, INTERNAL_MIRROR_DIR)
        if (!mirrorDir.exists()) {
            mirrorDir.mkdirs()
        }
        return mirrorDir
    }

    fun formatIstTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.ENGLISH)
        sdf.timeZone = IndianTimeHelper.IST
        return sdf.format(Date(timestamp))
    }

    fun formatIstDateOnly(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        sdf.timeZone = IndianTimeHelper.IST
        return sdf.format(Date(timestamp))
    }

    fun sessionLabel(session: AttendanceSession?): String {
        if (session == null || session.id <= 0L) return ""
        return "${IndianTimeHelper.formatSessionWeekRange(session)} (${session.monthYear})"
    }

    fun log(
        context: Context,
        category: LogCategory,
        action: String,
        details: String = "",
        actorRole: String? = null,
        actorId: Long? = null,
        actorName: String? = null,
        targetEmployee: Employee? = null,
        targetEmployeeId: Long? = targetEmployee?.id,
        targetEmployeeName: String = targetEmployee?.name ?: "",
        session: AttendanceSession? = null,
        sessionId: Long? = session?.id,
        sessionLabel: String = sessionLabel(session),
        pushToCloud: Boolean = true
    ) {
        val appContext = context.applicationContext
        val resolvedRole = actorRole ?: when (AppSettingsManager.currentUserRole) {
            UserRoleType.ADMIN -> LogActorRole.ADMIN
            UserRoleType.EMPLOYEE -> LogActorRole.EMPLOYEE
            UserRoleType.NONE -> LogActorRole.SYSTEM
        }
        val resolvedActorId = actorId ?: when (resolvedRole) {
            LogActorRole.ADMIN -> -1L
            LogActorRole.EMPLOYEE -> AppSettingsManager.currentEmployeeId ?: -1L
            else -> 0L
        }

        val capturedTime = System.currentTimeMillis()
        logExecutor.execute {
            try {
                val db = StaffDatabase(appContext)
                val resolvedActorName = actorName ?: when (resolvedRole) {
                    LogActorRole.ADMIN -> "Admin"
                    LogActorRole.EMPLOYEE -> {
                        if (resolvedActorId > 0L) {
                            db.getAllEmployees().firstOrNull { it.id == resolvedActorId }?.name
                                ?: "Employee #$resolvedActorId"
                        } else {
                            "Employee"
                        }
                    }
                    else -> "System"
                }

                val resolvedTargetName = if (targetEmployeeName.isNotBlank()) {
                    targetEmployeeName
                } else if (targetEmployeeId != null && targetEmployeeId > 0L) {
                    db.getAllEmployees().firstOrNull { it.id == targetEmployeeId }?.name
                        ?: "Staff #$targetEmployeeId"
                } else {
                    ""
                }

                val entry = ActivityLog(
                    timestamp = capturedTime,
                    category = category,
                    actorRole = resolvedRole,
                    actorId = resolvedActorId,
                    actorName = resolvedActorName,
                    targetEmployeeId = targetEmployeeId,
                    targetEmployeeName = resolvedTargetName,
                    sessionId = sessionId,
                    sessionLabel = sessionLabel,
                    action = action,
                    details = details,
                    deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
                )

                val rowId = db.insertLog(entry)
                if (rowId != -1L) {
                    appendLogsToLocalFilesInternal(appContext, listOf(entry.copy(id = rowId)))
                    notifyLogsChanged()
                    if (pushToCloud) {
                        FirebaseSyncManager.pushAuditLog(entry)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun recordSyncedCloudLogs(
        context: Context,
        db: StaffDatabase,
        cloudLogs: List<ActivityLog>
    ) {
        if (cloudLogs.isEmpty()) return
        val appContext = context.applicationContext
        logExecutor.execute {
            try {
                val newlyInserted = db.insertLogsBatch(cloudLogs)
                if (newlyInserted.isNotEmpty()) {
                    appendLogsToLocalFilesInternal(appContext, newlyInserted)
                    notifyLogsChanged()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun restoreFromLocalBackupIfNeeded(context: Context, db: StaffDatabase) {
        val appContext = context.applicationContext
        logExecutor.execute {
            try {
                if (db.getLogsCount() > 0) return@execute

                val primaryMaster = File(getBackupLogsDirectory(appContext), MASTER_LOG_FILE)
                val mirrorMaster = File(getInternalMirrorDirectory(appContext), MASTER_LOG_FILE)

                val restoredLogs = LinkedHashMap<String, ActivityLog>()
                listOf(primaryMaster, mirrorMaster).forEach { file ->
                    if (file.exists() && file.canRead()) {
                        file.forEachLine { line ->
                            val parsed = ActivityLog.fromJsonLine(line)
                            if (parsed != null) {
                                restoredLogs[parsed.uid] = parsed
                            }
                        }
                    }
                }

                if (restoredLogs.isNotEmpty()) {
                    db.insertLogsBatch(restoredLogs.values.toList())
                    notifyLogsChanged()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun appendLogsToLocalFilesInternal(context: Context, logs: List<ActivityLog>) {
        if (logs.isEmpty()) return
        val primaryDir = getBackupLogsDirectory(context)
        val mirrorDir = getInternalMirrorDirectory(context)

        val categoriesDir = File(primaryDir, "Categories").apply { mkdirs() }
        val employeesDir = File(primaryDir, "Employees").apply { mkdirs() }

        val masterPrimary = File(primaryDir, MASTER_LOG_FILE)
        val masterMirror = File(mirrorDir, MASTER_LOG_FILE)
        val adminFile = File(primaryDir, ADMIN_LOG_FILE)
        val systemFile = File(primaryDir, SYSTEM_LOG_FILE)

        for (log in logs) {
            val line = log.toJsonLine() + "\n"
            safeAppendLine(masterPrimary, line)
            safeAppendLine(masterMirror, line)

            // Role-separated backup files
            when (log.actorRole) {
                LogActorRole.ADMIN -> safeAppendLine(adminFile, line)
                LogActorRole.SYSTEM -> safeAppendLine(systemFile, line)
            }

            // Category-separated backup files
            val catFile = File(categoriesDir, log.category.fileName)
            safeAppendLine(catFile, line)

            // Individual employee-separated backup files
            val employeeEntries = LinkedHashMap<Long, String>()
            if (log.actorId > 0L) {
                employeeEntries[log.actorId] = log.actorName
            }
            if (log.targetEmployeeId != null && log.targetEmployeeId > 0L) {
                employeeEntries.putIfAbsent(log.targetEmployeeId, log.targetEmployeeName)
            }
            for ((empId, empName) in employeeEntries) {
                val safeName = empName.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "Staff" }
                val empFile = File(employeesDir, "${safeName}_ID${empId}.jsonl")
                safeAppendLine(empFile, line)
            }
        }
    }

    private fun safeAppendLine(file: File, line: String) {
        try {
            file.parentFile?.let { if (!it.exists()) it.mkdirs() }
            file.appendText(line)
        } catch (_: Exception) {}
    }

    fun syncAllLocalLogsToBackupFiles(context: Context, db: StaffDatabase) {
        val appContext = context.applicationContext
        logExecutor.execute {
            try {
                val allLogs = db.getAllLogs(limit = 0).sortedBy { it.timestamp }
                if (allLogs.isEmpty()) return@execute
                val primaryDir = getBackupLogsDirectory(appContext)
                val mirrorDir = getInternalMirrorDirectory(appContext)
                val categoriesDir = File(primaryDir, "Categories").apply { mkdirs() }
                val employeesDir = File(primaryDir, "Employees").apply { mkdirs() }

                val masterContent = buildString {
                    allLogs.forEach { append(it.toJsonLine()).append('\n') }
                }
                try { File(primaryDir, MASTER_LOG_FILE).writeText(masterContent) } catch (_: Exception) {}
                try { File(mirrorDir, MASTER_LOG_FILE).writeText(masterContent) } catch (_: Exception) {}

                val adminContent = buildString {
                    allLogs.filter { it.actorRole == LogActorRole.ADMIN }.forEach { append(it.toJsonLine()).append('\n') }
                }
                try { File(primaryDir, ADMIN_LOG_FILE).writeText(adminContent) } catch (_: Exception) {}

                val sysContent = buildString {
                    allLogs.filter { it.actorRole == LogActorRole.SYSTEM }.forEach { append(it.toJsonLine()).append('\n') }
                }
                try { File(primaryDir, SYSTEM_LOG_FILE).writeText(sysContent) } catch (_: Exception) {}

                for (cat in LogCategory.entries) {
                    val catContent = buildString {
                        allLogs.filter { it.category == cat }.forEach { append(it.toJsonLine()).append('\n') }
                    }
                    try { File(categoriesDir, cat.fileName).writeText(catContent) } catch (_: Exception) {}
                }

                val empLogsMap = mutableMapOf<Long, MutableList<ActivityLog>>()
                val empNamesMap = mutableMapOf<Long, String>()
                for (log in allLogs) {
                    if (log.actorId > 0L) {
                        empLogsMap.getOrPut(log.actorId) { mutableListOf() }.add(log)
                        if (log.actorName.isNotBlank()) empNamesMap[log.actorId] = log.actorName
                    }
                    val targetId = log.targetEmployeeId
                    if (targetId != null && targetId > 0L && targetId != log.actorId) {
                        empLogsMap.getOrPut(targetId) { mutableListOf() }.add(log)
                        if (log.targetEmployeeName.isNotBlank()) empNamesMap.putIfAbsent(targetId, log.targetEmployeeName)
                    }
                }
                for ((empId, empLogs) in empLogsMap) {
                    val rawName = empNamesMap[empId] ?: "Staff"
                    val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "Staff" }
                    val content = buildString {
                        empLogs.forEach { append(it.toJsonLine()).append('\n') }
                    }
                    try { File(employeesDir, "${safeName}_ID${empId}.jsonl").writeText(content) } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
