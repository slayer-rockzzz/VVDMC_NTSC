package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import com.uom.vvdmc.ntsc.data.model.ActivityLog
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.CollegeProfile
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LetterHeadConfig
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvAndBackupHelper {

    private const val FOLDER_PATH = "Backup/VVDC NTSC"

    /**
     * Resolves the primary storage directory `/storage/Backup/VVDC NTSC`
     * (/storage/emulated/0/Backup/VVDC NTSC) with fallbacks if required.
     */
    fun getVvdcBackupDirectory(context: Context): File {
        // 1. Direct path /storage/emulated/0/Backup/VVDC NTSC
        val rootPath = File("/storage/emulated/0", FOLDER_PATH)
        if (rootPath.exists() || rootPath.mkdirs()) {
            return rootPath
        }

        // 2. Environment.getExternalStorageDirectory()/Backup/VVDC NTSC
        val extStorage = Environment.getExternalStorageDirectory()
        val extPath = File(extStorage, FOLDER_PATH)
        if (extPath.exists() || extPath.mkdirs()) {
            return extPath
        }

        // 3. Documents/VVDC NTSC
        val docsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val docsPath = File(docsDir, "VVDC NTSC")
        if (docsPath.exists() || docsPath.mkdirs()) {
            return docsPath
        }

        // 4. App external files fallback
        val appExt = context.getExternalFilesDir(null)
        val fallback = File(appExt, FOLDER_PATH)
        fallback.mkdirs()
        return fallback
    }

    /**
     * Automatically creates a backup of current database state when a new week is created
     */
    fun autoBackupToVvdcFolder(context: Context, db: StaffDatabase): File? {
        return try {
            val dir = getVvdcBackupDirectory(context)
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
            val autoFile = File(dir, "VVDC_NTSC_AutoBackup_${timestamp}.json")
            val latestFile = File(dir, "VVDC_NTSC_Latest_Backup.json")

            val jsonContent = generateBackupJsonString(db, context)
            autoFile.writeText(jsonContent)
            latestFile.writeText(jsonContent)
            autoFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun exportStaffToCsv(context: Context, employees: List<Employee>): File {
        val dir = getVvdcBackupDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val permFile = File(dir, "Staff_List_${timestamp}.csv")
        val cacheFile = File(context.cacheDir, "Staff_List.csv")

        fun csvEsc(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

        val csvContent = buildString {
            append("Sr No,Employee Name,Designation,Bank Account Number,IFSC Code,Per Day Rate,Gender,Marathi Name\n")
            employees.forEachIndexed { index, emp ->
                append(
                    "${index + 1},${csvEsc(emp.name)},${csvEsc(emp.designation)}," +
                        "${csvEsc(emp.bankAccountNo)},${csvEsc(emp.ifscCode)},${emp.perDayRate}," +
                        "${csvEsc(emp.gender)},${csvEsc(emp.customMarathiName)}\n"
                )
            }
        }

        try { permFile.writeText(csvContent) } catch (_: Exception) {}
        cacheFile.writeText(csvContent)
        return cacheFile
    }

    fun parseStaffFromCsv(context: Context, uri: Uri): List<Employee> {
        val result = mutableListOf<Employee>()
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                var line = reader.readLine() // Header
                var order = 1
                while (reader.readLine()?.also { line = it } != null) {
                    val tokens = parseCsvLine(line)
                    if (tokens.size >= 5) {
                        val name = tokens.getOrNull(1)?.trim() ?: ""
                        val designation = tokens.getOrNull(2)?.trim() ?: ""
                        val bankAcc = tokens.getOrNull(3)?.trim() ?: ""
                        val ifsc = tokens.getOrNull(4)?.trim() ?: ""
                        val rate = tokens.getOrNull(5)?.trim()?.toDoubleOrNull() ?: 600.0
                        val gender = tokens.getOrNull(6)?.trim() ?: ""
                        val marathiName = tokens.getOrNull(7)?.trim() ?: ""

                        if (name.isNotEmpty()) {
                            result.add(
                                Employee(
                                    name = name,
                                    designation = designation,
                                    bankAccountNo = bankAcc,
                                    ifscCode = ifsc,
                                    perDayRate = rate,
                                    displayOrder = order++,
                                    gender = gender,
                                    customMarathiName = marathiName
                                )
                            )
                        }
                    }
                }
            }
        }
        return result
    }

    data class CsvImportAnalysis(
        val totalRows: Int,
        val newEmployees: List<Employee>,
        val duplicates: List<Pair<Employee, Employee>>
    )

    fun analyzeStaffCsvImport(
        imported: List<Employee>,
        existing: List<Employee>
    ): CsvImportAnalysis {
        val newOnes = mutableListOf<Employee>()
        val dupPairs = mutableListOf<Pair<Employee, Employee>>()
        for (candidate in imported) {
            val cleanName = candidate.name.trim().lowercase()
            val cleanAcc = candidate.bankAccountNo.trim()
            val match = existing.firstOrNull { ex ->
                ex.name.trim().lowercase() == cleanName ||
                    (cleanAcc.isNotEmpty() && ex.bankAccountNo.trim() == cleanAcc)
            }
            if (match != null) {
                dupPairs.add(candidate to match)
            } else {
                newOnes.add(candidate)
            }
        }
        return CsvImportAnalysis(
            totalRows = imported.size,
            newEmployees = newOnes,
            duplicates = dupPairs
        )
    }

    fun exportNeftTransferCsv(
        context: Context,
        session: AttendanceSession,
        entries: List<StaffAttendanceEntry>,
        collegeName: String = ""
    ): File {
        val dir = getVvdcBackupDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val sanitized = session.monthYear.replace(" ", "_").replace("/", "-")
        val permFile = File(dir, "NEFT_Transfer_${sanitized}_${timestamp}.csv")
        val cacheFile = File(context.cacheDir, "NEFT_Transfer_${sanitized}.csv")

        fun csvEsc(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""
        val payableEntries = entries.filter { it.daysAttended > 0 }
        val weekLabel = IndianTimeHelper.formatSessionWeekRange(session)
        var grandTotal = 0L

        val csvContent = buildString {
            if (collegeName.isNotBlank()) {
                append("${csvEsc(collegeName)},Week: ${csvEsc(weekLabel)}\n")
            }
            append("Sr No,Beneficiary Name,Designation,Account Number,IFSC Code,Days,Rate (Rs),Net Payable Amount (Rs),Payment Remark\n")
            payableEntries.forEachIndexed { idx, entry ->
                val effRate = session.effectiveRateFor(entry.employee)
                val amount = (entry.daysAttended * effRate).toLong()
                grandTotal += amount
                append(
                    "${idx + 1},${csvEsc(entry.employee.name)},${csvEsc(entry.employee.designation)}," +
                        "${csvEsc(entry.employee.bankAccountNo)},${csvEsc(entry.employee.ifscCode.uppercase())}," +
                        "${entry.daysAttended},${effRate.toLong()},$amount," +
                        "${csvEsc("NTSC Remuneration $weekLabel")}\n"
                )
            }
            append(",,,,,,,TOTAL: $grandTotal,\n")
        }

        try { permFile.writeText(csvContent) } catch (_: Exception) {}
        cacheFile.writeText(csvContent)
        return cacheFile
    }

    fun exportAttendanceToCsv(context: Context, session: AttendanceSession, entries: List<StaffAttendanceEntry>): File {
        val dir = getVvdcBackupDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val sanitized = session.monthYear.replace(" ", "_")
        val permFile = File(dir, "Attendance_${sanitized}_${timestamp}.csv")
        val cacheFile = File(context.cacheDir, "Attendance_${sanitized}.csv")

        val csvContent = buildString {
            val dateHeaders = session.dateColumns.joinToString(",") { "\"Date $it\"" }
            append("Sr No,Employee Name,Designation,$dateHeaders,Total Days,Per Day Rate,Total Amount\n")

            entries.forEachIndexed { index, entry ->
                val dateVals = session.dateColumns.joinToString(",") { d ->
                    val status = entry.dailyStatus[d] ?: ""
                    "\"$status\""
                }
                val effRate = session.effectiveRateFor(entry.employee)
                val amount = entry.daysAttended * effRate
                append("${index + 1},\"${entry.employee.name}\",\"${entry.employee.designation}\",$dateVals,${entry.daysAttended},$effRate,$amount\n")
            }
        }

        try { permFile.writeText(csvContent) } catch (_: Exception) {}
        cacheFile.writeText(csvContent)
        return cacheFile
    }

    fun generateBackupJsonString(db: StaffDatabase, context: Context? = null): String {
        val root = JSONObject()

        val empArray = JSONArray()
        for (emp in db.getAllEmployees()) {
            val obj = JSONObject().apply {
                put("id", emp.id)
                put("name", emp.name)
                put("designation", emp.designation)
                put("bankAccountNo", emp.bankAccountNo)
                put("ifscCode", emp.ifscCode)
                put("perDayRate", emp.perDayRate)
                put("displayOrder", emp.displayOrder)
                put("gender", emp.gender)
                put("marathiName", emp.customMarathiName)
                put("password", PinSecurityHelper.ensureHashedOrEmpty(emp.password))
                put("profilePhotoBase64", emp.profilePhotoBase64)
                put("isActive", emp.isActive)
            }
            empArray.put(obj)
        }
        root.put("employees", empArray)

        val sessArray = JSONArray()
        for (sess in db.getAllSessions()) {
            val obj = JSONObject().apply {
                put("id", sess.id)
                put("title", sess.title)
                put("monthYear", sess.monthYear)
                put("dateColumns", JSONArray(sess.dateColumns))
                put("dayNames", JSONArray(sess.dayNames))
                put("sundayDate", sess.sundayDate)
                put("holidayDates", JSONArray(sess.holidayDates))
                put("createdAt", sess.createdAt)
                put("isPaid", sess.isPaid)
                put("paidDate", sess.paidDate)
                if (sess.isLocked != null) put("isLocked", sess.isLocked)
                if (sess.dailyPayRate != null && sess.dailyPayRate > 0.0) put("dailyPayRate", sess.dailyPayRate)

                val entries = db.getStaffAttendanceForSession(sess.id)
                val attArray = JSONArray()
                for (att in entries) {
                    val attObj = JSONObject().apply {
                        put("employeeId", att.employee.id)
                        put("daysAttended", att.daysAttended)
                        val statusObj = JSONObject()
                        att.dailyStatus.forEach { (k, v) -> statusObj.put(k, v) }
                        put("dailyStatus", statusObj)
                    }
                    attArray.put(attObj)
                }
                put("attendance", attArray)
            }
            sessArray.put(obj)
        }
        root.put("sessions", sessArray)

        val logsArray = JSONArray()
        for (log in db.getAllLogs(limit = 0)) {
            logsArray.put(log.toJsonObject())
        }
        root.put("logs", logsArray)

        if (context != null) {
            val profile = CollegeProfileManager.getProfile(context)
            root.put(
                "collegeProfile",
                JSONObject().apply {
                    put("collegeName", profile.collegeName)
                    put("collegeCode", profile.collegeCode)
                    put("department", profile.department)
                    put("preparedByTitle", profile.preparedByTitle)
                    put("verifiedByTitle", profile.verifiedByTitle)
                    put("approvedByTitle", profile.approvedByTitle)
                }
            )
            val lh = LetterHeadPreferences.getConfig(context)
            root.put(
                "letterHeadConfig",
                JSONObject().apply {
                    put("referenceNo", lh.referenceNo)
                    put("outwardDate", lh.outwardDate)
                    put("addressee", lh.addressee)
                    put("subjectTemplate", lh.subjectTemplate)
                    put("paragraph1", lh.paragraph1)
                    put("paragraph2Template", lh.paragraph2Template)
                    put("signatoryName", lh.signatoryName)
                    put("signatoryDesignation", lh.signatoryDesignation)
                }
            )
        }

        return root.toString(2)
    }

    fun exportDatabaseBackup(context: Context, db: StaffDatabase): File {
        val dir = getVvdcBackupDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val permFile = File(dir, "StaffAttendance_Backup_${timestamp}.json")
        val cacheFile = File(context.cacheDir, "StaffAttendance_Backup_${timestamp}.json")

        val jsonContent = generateBackupJsonString(db, context)
        try { permFile.writeText(jsonContent) } catch (_: Exception) {}
        cacheFile.writeText(jsonContent)
        return cacheFile
    }

    data class BackupFileInfo(
        val file: File,
        val fileName: String,
        val sizeBytes: Long,
        val lastModified: Long
    )

    fun listLocalBackups(context: Context): List<BackupFileInfo> {
        return try {
            val dir = getVvdcBackupDirectory(context)
            dir.listFiles { file ->
                file.isFile && file.name.endsWith(".json", ignoreCase = true)
            }?.sortedByDescending { it.lastModified() }
                ?.map { f ->
                    BackupFileInfo(
                        file = f,
                        fileName = f.name,
                        sizeBytes = f.length(),
                        lastModified = f.lastModified()
                    )
                } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun restoreDatabaseFromFile(file: File, db: StaffDatabase, context: Context): Boolean {
        return try {
            if (!file.exists() || !file.canRead()) return false
            val jsonString = file.readText()
            restoreDatabaseFromJsonString(jsonString, db, context)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun restoreDatabaseFromBackup(context: Context, uri: Uri, db: StaffDatabase): Boolean {
        return try {
            val jsonString = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader().readText()
            } ?: return false
            restoreDatabaseFromJsonString(jsonString, db, context)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun restoreDatabaseFromJsonString(
        jsonString: String,
        db: StaffDatabase,
        context: Context? = null
    ): Boolean {
        return try {
            val root = JSONObject(jsonString)
            val empArray = root.optJSONArray("employees") ?: return false
            val sessArray = root.optJSONArray("sessions") ?: return false

            // Clear current data to prevent duplicate IDs or corruption
            db.clearAllData()

            val oldToNewEmpId = mutableMapOf<Long, Long>()

            // Restore employees
            for (i in 0 until empArray.length()) {
                val obj = empArray.getJSONObject(i)
                val oldId = obj.optLong("id", 0L)
                val emp = Employee(
                    name = obj.getString("name"),
                    designation = obj.getString("designation"),
                    bankAccountNo = obj.getString("bankAccountNo"),
                    ifscCode = obj.getString("ifscCode"),
                    perDayRate = obj.optDouble("perDayRate", 600.0),
                    displayOrder = obj.optInt("displayOrder", i + 1),
                    gender = obj.optString("gender", ""),
                    customMarathiName = obj.optString("marathiName", ""),
                    password = obj.optString("password", ""),
                    profilePhotoBase64 = obj.optString("profilePhotoBase64", ""),
                    isActive = obj.optBoolean("isActive", true)
                )
                val newId = db.insertEmployee(emp)
                oldToNewEmpId[oldId] = newId
            }

            val allRestoredEmployees = db.getAllEmployees()

            // Restore sessions & attendance
            for (i in 0 until sessArray.length()) {
                val obj = sessArray.getJSONObject(i)
                val dateArr = obj.getJSONArray("dateColumns")
                val dates = (0 until dateArr.length()).map { dateArr.getString(it) }
                val dayArr = obj.optJSONArray("dayNames")
                val days = if (dayArr != null) (0 until dayArr.length()).map { dayArr.getString(it) } else emptyList()

                val holidayArr = obj.optJSONArray("holidayDates")
                val holidays = if (holidayArr != null) (0 until holidayArr.length()).map { holidayArr.getString(it) } else emptyList()

                val restoredLocked: Boolean? = if (obj.has("isLocked") && !obj.isNull("isLocked")) {
                    obj.optBoolean("isLocked")
                } else null
                val restoredRate: Double? = if (obj.has("dailyPayRate") && !obj.isNull("dailyPayRate")) {
                    obj.optDouble("dailyPayRate").takeIf { it > 0.0 }
                } else null

                val sess = AttendanceSession(
                    title = obj.getString("title"),
                    monthYear = obj.getString("monthYear"),
                    dateColumns = dates,
                    dayNames = days,
                    sundayDate = obj.getString("sundayDate"),
                    holidayDates = holidays,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    isPaid = obj.optBoolean("isPaid", false),
                    paidDate = obj.optString("paidDate", ""),
                    isLocked = restoredLocked,
                    dailyPayRate = restoredRate
                )
                val newSessId = db.insertSession(sess)

                val attArray = obj.optJSONArray("attendance")
                if (attArray != null) {
                    val entriesToSave = mutableListOf<StaffAttendanceEntry>()
                    for (j in 0 until attArray.length()) {
                        val attObj = attArray.getJSONObject(j)
                        val oldEmpId = attObj.getLong("employeeId")
                        val newEmpId = oldToNewEmpId[oldEmpId] ?: continue
                        val emp = allRestoredEmployees.firstOrNull { it.id == newEmpId } ?: continue

                        val daysAttended = attObj.getInt("daysAttended")
                        val statusObj = attObj.optJSONObject("dailyStatus")
                        val statusMap = mutableMapOf<String, String>()
                        if (statusObj != null) {
                            val keys = statusObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val normalizedKey = if (k == "__APPEAL_NOTE__") StaffAttendanceEntry.APPEAL_NOTE_KEY else k
                                statusMap[normalizedKey] = statusObj.getString(k)
                            }
                        }
                        entriesToSave.add(
                            StaffAttendanceEntry(
                                employee = emp,
                                daysAttended = daysAttended,
                                dailyStatus = statusMap
                            )
                        )
                    }
                    db.saveStaffAttendance(newSessId, entriesToSave)
                }
            }

            // Merge logs from backup if present, remapping shifted employee IDs
            val logsArray = root.optJSONArray("logs")
            if (logsArray != null) {
                val restoredLogs = mutableListOf<ActivityLog>()
                for (i in 0 until logsArray.length()) {
                    val obj = logsArray.optJSONObject(i) ?: continue
                    ActivityLog.fromJsonObject(obj)?.let { rawLog ->
                        val remappedActorId = if (rawLog.actorId > 0L) {
                            oldToNewEmpId[rawLog.actorId] ?: rawLog.actorId
                        } else {
                            rawLog.actorId
                        }
                        val remappedTargetId = rawLog.targetEmployeeId?.let { tid ->
                            if (tid > 0L) (oldToNewEmpId[tid] ?: tid) else tid
                        }
                        restoredLogs.add(
                            rawLog.copy(
                                actorId = remappedActorId,
                                targetEmployeeId = remappedTargetId
                            )
                        )
                    }
                }
                if (restoredLogs.isNotEmpty()) {
                    db.insertLogsBatch(restoredLogs)
                }
            }

            // Restore CollegeProfile and LetterHeadConfig if included in backup
            if (context != null) {
                root.optJSONObject("collegeProfile")?.let { pObj ->
                    val defaultP = CollegeProfile()
                    val profile = CollegeProfile(
                        collegeName = pObj.optString("collegeName", defaultP.collegeName).ifBlank { defaultP.collegeName },
                        collegeCode = pObj.optString("collegeCode", defaultP.collegeCode),
                        department = pObj.optString("department", defaultP.department),
                        preparedByTitle = pObj.optString("preparedByTitle", defaultP.preparedByTitle),
                        verifiedByTitle = pObj.optString("verifiedByTitle", defaultP.verifiedByTitle),
                        approvedByTitle = pObj.optString("approvedByTitle", defaultP.approvedByTitle)
                    )
                    CollegeProfileManager.saveProfile(context, profile)
                }
                root.optJSONObject("letterHeadConfig")?.let { lObj ->
                    val lh = LetterHeadConfig(
                        referenceNo = lObj.optString("referenceNo", LetterHeadConfig.DEFAULT_REF_NO),
                        outwardDate = lObj.optString("outwardDate", ""),
                        addressee = lObj.optString("addressee", LetterHeadConfig.DEFAULT_ADDRESSEE),
                        subjectTemplate = lObj.optString("subjectTemplate", LetterHeadConfig.DEFAULT_SUBJECT),
                        paragraph1 = lObj.optString("paragraph1", LetterHeadConfig.DEFAULT_PARA1),
                        paragraph2Template = lObj.optString("paragraph2Template", LetterHeadConfig.DEFAULT_PARA2),
                        signatoryName = lObj.optString("signatoryName", LetterHeadConfig.DEFAULT_SIGNATORY_NAME),
                        signatoryDesignation = lObj.optString("signatoryDesignation", LetterHeadConfig.DEFAULT_SIGNATORY_DESIG)
                    )
                    LetterHeadPreferences.saveConfig(context, lh)
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun exportMonthlySummaryCsv(
        context: Context,
        monthYear: String,
        monthSessions: List<AttendanceSession>,
        allSessionEntries: Map<Long, List<StaffAttendanceEntry>>,
        employees: List<Employee>,
        isYearly: Boolean = false
    ): File {
        val dir = getVvdcBackupDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val sanitized = monthYear.replace(" ", "_").replace("/", "-")
        val filePrefix = if (isYearly) "Yearly_Summary" else "Monthly_Summary"
        val permFile = File(dir, "${filePrefix}_${sanitized}_${timestamp}.csv")
        val cacheFile = File(context.cacheDir, "${filePrefix}_${sanitized}.csv")

        val csvContent = buildString {
            val weekHeaders = monthSessions.joinToString(",") { "\"${IndianTimeHelper.formatSessionWeekRange(it)}\"" }
            val weekPart = if (weekHeaders.isNotEmpty()) "$weekHeaders," else ""
            append("Sr No,Employee Name,Designation,Account Number,IFSC Code,${weekPart}Total Days,Per Day Rate,Paid Amount,Pending Amount,Total Amount\n")

            val relevantEmployees = if (monthSessions.isEmpty()) {
                employees.filter { it.isActive }
            } else {
                employees.filter { emp ->
                    monthSessions.any { sess ->
                        (allSessionEntries[sess.id] ?: emptyList()).any { it.employee.id == emp.id }
                    }
                }
            }

            relevantEmployees.forEachIndexed { index, emp ->
                var totalDays = 0
                var paidAmt = 0.0
                var pendingAmt = 0.0
                val ratesUsed = mutableSetOf<Int>()
                val weekDays = monthSessions.joinToString(",") { sess ->
                    val entry = (allSessionEntries[sess.id] ?: emptyList()).firstOrNull { it.employee.id == emp.id }
                    val d = entry?.daysAttended ?: 0
                    totalDays += d
                    val effRate = sess.effectiveRateFor(emp)
                    if (entry != null) ratesUsed.add(effRate.toInt())
                    val amt = d * effRate
                    if (sess.isPaid) paidAmt += amt else pendingAmt += amt
                    d.toString()
                }
                val weekValsPart = if (weekDays.isNotEmpty()) "$weekDays," else ""
                val totalAmt = paidAmt + pendingAmt
                val rateLabel = when {
                    ratesUsed.size == 1 -> ratesUsed.first().toString()
                    ratesUsed.size > 1 -> ratesUsed.sorted().joinToString("/")
                    else -> emp.perDayRate.toInt().toString()
                }
                append("${index + 1},\"${emp.name}\",\"${emp.designation}\",\"${emp.bankAccountNo}\",\"${emp.ifscCode}\",${weekValsPart}$totalDays,$rateLabel,${paidAmt.toInt()},${pendingAmt.toInt()},${totalAmt.toInt()}\n")
            }
        }

        try { permFile.writeText(csvContent) } catch (_: Exception) {}
        cacheFile.writeText(csvContent)
        return cacheFile
    }

    fun exportLogsToCsv(
        context: Context,
        logs: List<ActivityLog>,
        filterLabel: String = "All"
    ): File {
        val dir = ActivityLogger.getBackupLogsDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val safeLabel = filterLabel.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "All" }
        val permFile = File(dir, "Audit_Logs_${safeLabel}_${timestamp}.csv")
        val cacheFile = File(context.cacheDir, "Audit_Logs_${safeLabel}_${timestamp}.csv")

        fun csvEsc(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

        val csvContent = buildString {
            append("Sr No,Date & Time (IST),Category,Actor Role,Actor Name,Target Staff,Session Week,Action,Details,Device\n")
            logs.forEachIndexed { idx, log ->
                val istTime = ActivityLogger.formatIstTimestamp(log.timestamp)
                append(
                    "${idx + 1},${csvEsc(istTime)},${csvEsc(log.category.label)},${csvEsc(log.actorRole)}," +
                        "${csvEsc(log.actorName)},${csvEsc(log.targetEmployeeName)},${csvEsc(log.sessionLabel)}," +
                        "${csvEsc(log.action)},${csvEsc(log.details)},${csvEsc(log.deviceInfo)}\n"
                )
            }
        }

        try { permFile.writeText(csvContent) } catch (_: Exception) {}
        cacheFile.writeText(csvContent)
        return cacheFile
    }

    fun exportLogsToJsonBackup(
        context: Context,
        logs: List<ActivityLog>,
        filterLabel: String = "All"
    ): File {
        val dir = ActivityLogger.getBackupLogsDirectory(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val safeLabel = filterLabel.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "All" }
        val permFile = File(dir, "Audit_Logs_${safeLabel}_${timestamp}.json")
        val cacheFile = File(context.cacheDir, "Audit_Logs_${safeLabel}_${timestamp}.json")

        val arr = JSONArray()
        logs.forEach { arr.put(it.toJsonObject()) }
        val root = JSONObject().apply {
            put("exportedAtIst", ActivityLogger.formatIstTimestamp(System.currentTimeMillis()))
            put("filter", filterLabel)
            put("count", logs.size)
            put("logs", arr)
        }
        val content = root.toString(2)
        try { permFile.writeText(content) } catch (_: Exception) {}
        cacheFile.writeText(content)
        return cacheFile
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '\"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        result.add(sb.toString().trim())
        return result
    }
}
