package com.uom.vvdmc.ntsc.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.uom.vvdmc.ntsc.data.model.ActivityLog
import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import org.json.JSONArray
import org.json.JSONObject

class StaffDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "staff_attendance.db"
        const val DATABASE_VERSION = 3

        const val TABLE_EMPLOYEES = "employees"
        const val COL_EMP_ID = "id"
        const val COL_EMP_NAME = "name"
        const val COL_EMP_DESIGNATION = "designation"
        const val COL_EMP_BANK_ACC = "bank_account"
        const val COL_EMP_IFSC = "ifsc"
        const val COL_EMP_RATE = "per_day_rate"
        const val COL_EMP_ORDER = "display_order"
        const val COL_EMP_GENDER = "gender"
        const val COL_EMP_MARATHI_NAME = "marathi_name"
        const val COL_EMP_PASSWORD = "password"
        const val COL_EMP_PHOTO = "profile_photo"
        const val COL_EMP_IS_ACTIVE = "is_active"

        const val TABLE_SESSIONS = "attendance_sessions"
        const val COL_SESS_ID = "id"
        const val COL_SESS_TITLE = "title"
        const val COL_SESS_MONTH_YEAR = "month_year"
        const val COL_SESS_DATE_COLS = "date_columns"
        const val COL_SESS_DAY_NAMES = "day_names"
        const val COL_SESS_SUNDAY_DATE = "sunday_date"
        const val COL_SESS_HOLIDAY_DATES = "holiday_dates"
        const val COL_SESS_CREATED_AT = "created_at"
        const val COL_SESS_IS_PAID = "is_paid"
        const val COL_SESS_PAID_DATE = "paid_date"
        const val COL_SESS_LOCKED_STATE = "locked_state"
        const val COL_SESS_DAILY_RATE = "daily_pay_rate"

        const val TABLE_ATTENDANCE = "attendance_records"
        const val COL_ATT_ID = "id"
        const val COL_ATT_SESS_ID = "session_id"
        const val COL_ATT_EMP_ID = "employee_id"
        const val COL_ATT_DAYS = "days_attended"
        const val COL_ATT_DAILY_STATUS = "daily_status_json"

        const val TABLE_LOGS = "activity_logs"
        const val COL_LOG_ID = "id"
        const val COL_LOG_UID = "uid"
        const val COL_LOG_TS = "timestamp"
        const val COL_LOG_CATEGORY = "category"
        const val COL_LOG_ACTOR_ROLE = "actor_role"
        const val COL_LOG_ACTOR_ID = "actor_id"
        const val COL_LOG_ACTOR_NAME = "actor_name"
        const val COL_LOG_TARGET_EMP_ID = "target_employee_id"
        const val COL_LOG_TARGET_EMP_NAME = "target_employee_name"
        const val COL_LOG_SESSION_ID = "session_id"
        const val COL_LOG_SESSION_LABEL = "session_label"
        const val COL_LOG_ACTION = "action_title"
        const val COL_LOG_DETAILS = "details"
        const val COL_LOG_DEVICE_INFO = "device_info"

        fun calculateAttendedDays(
            dailyStatus: Map<String, String>,
            dateColumns: List<String>? = null,
            holidayDates: List<String> = emptyList()
        ): Int {
            val holidaySet = holidayDates.toSet()
            var count = 0
            if (dateColumns != null && dateColumns.isNotEmpty()) {
                for (d in dateColumns) {
                    if (d in holidaySet) continue
                    val st = dailyStatus[d] ?: ""
                    val cleanStatus = st.split(":").firstOrNull() ?: st
                    if (cleanStatus == "P") {
                        count++
                    }
                }
            } else {
                for ((k, status) in dailyStatus) {
                    if (k.startsWith("__") ||
                        k == StaffAttendanceEntry.APPEAL_NOTE_KEY ||
                        k == StaffAttendanceEntry.APPEAL_RESOLVED_KEY ||
                        k in holidaySet
                    ) {
                        continue
                    }
                    val cleanStatus = status.split(":").firstOrNull() ?: status
                    if (cleanStatus == "P") {
                        count++
                    }
                }
            }
            return count.coerceIn(0, 7)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_EMPLOYEES (
                $COL_EMP_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_EMP_NAME TEXT NOT NULL,
                $COL_EMP_DESIGNATION TEXT NOT NULL,
                $COL_EMP_BANK_ACC TEXT NOT NULL,
                $COL_EMP_IFSC TEXT NOT NULL,
                $COL_EMP_RATE REAL NOT NULL DEFAULT 600.0,
                $COL_EMP_ORDER INTEGER NOT NULL DEFAULT 0,
                $COL_EMP_GENDER TEXT NOT NULL DEFAULT '',
                $COL_EMP_MARATHI_NAME TEXT NOT NULL DEFAULT '',
                $COL_EMP_PASSWORD TEXT NOT NULL DEFAULT '',
                $COL_EMP_PHOTO TEXT NOT NULL DEFAULT '',
                $COL_EMP_IS_ACTIVE INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_SESSIONS (
                $COL_SESS_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_SESS_TITLE TEXT NOT NULL,
                $COL_SESS_MONTH_YEAR TEXT NOT NULL,
                $COL_SESS_DATE_COLS TEXT NOT NULL,
                $COL_SESS_DAY_NAMES TEXT NOT NULL DEFAULT '[]',
                $COL_SESS_SUNDAY_DATE TEXT NOT NULL,
                $COL_SESS_HOLIDAY_DATES TEXT NOT NULL DEFAULT '[]',
                $COL_SESS_CREATED_AT INTEGER NOT NULL,
                $COL_SESS_IS_PAID INTEGER NOT NULL DEFAULT 0,
                $COL_SESS_PAID_DATE TEXT NOT NULL DEFAULT '',
                $COL_SESS_LOCKED_STATE INTEGER NOT NULL DEFAULT -1,
                $COL_SESS_DAILY_RATE REAL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_ATTENDANCE (
                $COL_ATT_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_ATT_SESS_ID INTEGER NOT NULL,
                $COL_ATT_EMP_ID INTEGER NOT NULL,
                $COL_ATT_DAYS INTEGER NOT NULL DEFAULT 0,
                $COL_ATT_DAILY_STATUS TEXT NOT NULL DEFAULT '{}',
                UNIQUE($COL_ATT_SESS_ID, $COL_ATT_EMP_ID) ON CONFLICT REPLACE
            )
            """.trimIndent()
        )

        ensureLogsTableExists(db)
        seedDefaultData(db)
    }

    private fun ensureLogsTableExists(db: SQLiteDatabase) {
        try {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_LOGS (
                    $COL_LOG_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                    $COL_LOG_UID TEXT NOT NULL UNIQUE,
                    $COL_LOG_TS INTEGER NOT NULL,
                    $COL_LOG_CATEGORY TEXT NOT NULL,
                    $COL_LOG_ACTOR_ROLE TEXT NOT NULL,
                    $COL_LOG_ACTOR_ID INTEGER NOT NULL DEFAULT -1,
                    $COL_LOG_ACTOR_NAME TEXT NOT NULL DEFAULT '',
                    $COL_LOG_TARGET_EMP_ID INTEGER,
                    $COL_LOG_TARGET_EMP_NAME TEXT NOT NULL DEFAULT '',
                    $COL_LOG_SESSION_ID INTEGER,
                    $COL_LOG_SESSION_LABEL TEXT NOT NULL DEFAULT '',
                    $COL_LOG_ACTION TEXT NOT NULL,
                    $COL_LOG_DETAILS TEXT NOT NULL DEFAULT '',
                    $COL_LOG_DEVICE_INFO TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_logs_ts ON $TABLE_LOGS($COL_LOG_TS DESC)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_logs_cat ON $TABLE_LOGS($COL_LOG_CATEGORY)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_logs_target ON $TABLE_LOGS($COL_LOG_TARGET_EMP_ID)")
        } catch (_: Exception) {}
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_DAY_NAMES TEXT NOT NULL DEFAULT '[]'")
            } catch (_: Exception) {}
        }
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_MARATHI_NAME TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
        }
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_IS_PAID INTEGER NOT NULL DEFAULT 0")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_PASSWORD TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_PHOTO TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_PAID_DATE TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_IS_ACTIVE INTEGER NOT NULL DEFAULT 1")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_LOCKED_STATE INTEGER NOT NULL DEFAULT -1")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_DAILY_RATE REAL")
        } catch (_: Exception) {}
        ensureLogsTableExists(db)
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        ensureLogsTableExists(db)
        // Ensure day_names, gender, marathi_name, is_paid, password, paid_date, profile_photo, is_active, locked_state, daily_pay_rate columns exist
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_DAY_NAMES TEXT NOT NULL DEFAULT '[]'")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_GENDER TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_MARATHI_NAME TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_IS_PAID INTEGER NOT NULL DEFAULT 0")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_PASSWORD TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_PHOTO TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_EMPLOYEES ADD COLUMN $COL_EMP_IS_ACTIVE INTEGER NOT NULL DEFAULT 1")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_PAID_DATE TEXT NOT NULL DEFAULT ''")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_HOLIDAY_DATES TEXT NOT NULL DEFAULT '[]'")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_LOCKED_STATE INTEGER NOT NULL DEFAULT -1")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE $TABLE_SESSIONS ADD COLUMN $COL_SESS_DAILY_RATE REAL")
        } catch (_: Exception) {}
        // Migrate legacy __APPEAL_NOTE__ key (invalid in Firestore) to appeal_note
        try {
            db.execSQL(
                "UPDATE $TABLE_ATTENDANCE SET $COL_ATT_DAILY_STATUS = REPLACE($COL_ATT_DAILY_STATUS, '\"__APPEAL_NOTE__\"', '\"${StaffAttendanceEntry.APPEAL_NOTE_KEY}\"') WHERE $COL_ATT_DAILY_STATUS LIKE '%__APPEAL_NOTE__%'"
            )
        } catch (_: Exception) {}
    }

    private fun seedDefaultData(db: SQLiteDatabase) {
        val sampleStaff = listOf(
            Employee(name = "Mr. Prasad R. Dhure", designation = "Jr. Ty. Clerk", customMarathiName = "श्री.प्रसाद रमेश धुरे", bankAccountNo = "10234567890", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 1),
            Employee(name = "Ms. Nimisha N. Talekar", designation = "Jr. Ty. Clerk", customMarathiName = "कु.निमिषा नितीन तळेकर", bankAccountNo = "10234567891", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 2),
            Employee(name = "Mrs. Prachi P. Mungekar", designation = "Jr. Ty. Clerk", customMarathiName = "श्रीमती.प्राची प्रवीण मुणगेकर", bankAccountNo = "10234567892", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 3),
            Employee(name = "Mr. Jeevan G. Pujari", designation = "IT Lab - Assistant", customMarathiName = "श्री.जीवन गंगाराम पुजारी", bankAccountNo = "10234567893", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 4),
            Employee(name = "Mr. Minesh B. Talekar", designation = "Librarian", customMarathiName = "श्री.मिनेश बळवंत तळेकर", bankAccountNo = "10234567894", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 5),
            Employee(name = "Mr. Ganesh S. Chindarkar", designation = "Shipai-Cum- Hamal", customMarathiName = "श्री.गणेश सत्यविजय चिंदरकर", bankAccountNo = "10234567895", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 6),
            Employee(name = "Mrs.Vaidehi V. Patil", designation = "Shipai-Cum-Hamal", customMarathiName = "श्रीमती. वैदेही विजय पाटील", bankAccountNo = "10234567896", ifscCode = "SBIN0000300", perDayRate = 600.0, displayOrder = 7)
        )

        val empIds = mutableListOf<Long>()
        for (emp in sampleStaff) {
            val cv = ContentValues().apply {
                put(COL_EMP_NAME, emp.name)
                put(COL_EMP_DESIGNATION, emp.designation)
                put(COL_EMP_BANK_ACC, emp.bankAccountNo)
                put(COL_EMP_IFSC, emp.ifscCode)
                put(COL_EMP_RATE, emp.perDayRate)
                put(COL_EMP_ORDER, emp.displayOrder)
                put(COL_EMP_MARATHI_NAME, emp.customMarathiName)
            }
            val id = db.insert(TABLE_EMPLOYEES, null, cv)
            empIds.add(id)
        }

        // Auto-fetch Indian Time Zone week info (dates, days, month)
        val autoInfo = IndianTimeHelper.getCurrentWeekInfo()
        val sessCv = ContentValues().apply {
            put(COL_SESS_TITLE, autoInfo.title)
            put(COL_SESS_MONTH_YEAR, autoInfo.monthYear)
            put(COL_SESS_DATE_COLS, JSONArray(autoInfo.dateColumns).toString())
            put(COL_SESS_DAY_NAMES, JSONArray(autoInfo.dayNames).toString())
            put(COL_SESS_SUNDAY_DATE, autoInfo.sundayDate)
            put(COL_SESS_CREATED_AT, System.currentTimeMillis())
        }
        val sessId = db.insert(TABLE_SESSIONS, null, sessCv)

        // Seed initial attended days (default 0 days attended when no dates marked P)
        for (i in empIds.indices) {
            val attCv = ContentValues().apply {
                put(COL_ATT_SESS_ID, sessId)
                put(COL_ATT_EMP_ID, empIds[i])
                put(COL_ATT_DAYS, 0)
                put(COL_ATT_DAILY_STATUS, "{}")
            }
            db.insert(TABLE_ATTENDANCE, null, attCv)
        }
    }

    // --- Employee Operations ---

    fun getAllEmployees(): List<Employee> {
        val list = mutableListOf<Employee>()
        val db = readableDatabase
        val cursor = db.query(TABLE_EMPLOYEES, null, null, null, null, null, "$COL_EMP_ORDER ASC, $COL_EMP_ID ASC")
        cursor.use {
            while (it.moveToNext()) {
                val genderColIdx = it.getColumnIndex(COL_EMP_GENDER)
                val gender = if (genderColIdx != -1) it.getString(genderColIdx) ?: "" else ""
                val marathiColIdx = it.getColumnIndex(COL_EMP_MARATHI_NAME)
                val marathi = if (marathiColIdx != -1) it.getString(marathiColIdx) ?: "" else ""
                val pwdColIdx = it.getColumnIndex(COL_EMP_PASSWORD)
                val pwd = if (pwdColIdx != -1) it.getString(pwdColIdx) ?: "" else ""
                val photoColIdx = it.getColumnIndex(COL_EMP_PHOTO)
                val photo = if (photoColIdx != -1) it.getString(photoColIdx) ?: "" else ""
                val activeColIdx = it.getColumnIndex(COL_EMP_IS_ACTIVE)
                val isActive = if (activeColIdx != -1) it.getInt(activeColIdx) != 0 else true
                list.add(
                    Employee(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_EMP_ID)),
                        name = it.getString(it.getColumnIndexOrThrow(COL_EMP_NAME)),
                        designation = it.getString(it.getColumnIndexOrThrow(COL_EMP_DESIGNATION)),
                        bankAccountNo = it.getString(it.getColumnIndexOrThrow(COL_EMP_BANK_ACC)),
                        ifscCode = it.getString(it.getColumnIndexOrThrow(COL_EMP_IFSC)),
                        perDayRate = it.getDouble(it.getColumnIndexOrThrow(COL_EMP_RATE)),
                        displayOrder = it.getInt(it.getColumnIndexOrThrow(COL_EMP_ORDER)),
                        gender = gender,
                        customMarathiName = marathi,
                        password = pwd,
                        profilePhotoBase64 = photo,
                        isActive = isActive
                    )
                )
            }
        }
        return list
    }

    fun insertEmployee(emp: Employee): Long {
        val db = writableDatabase
        val effectiveOrder = if (emp.displayOrder > 0) {
            emp.displayOrder
        } else {
            val maxCursor = db.rawQuery("SELECT COALESCE(MAX($COL_EMP_ORDER), 0) FROM $TABLE_EMPLOYEES", null)
            var nextOrder = 1
            maxCursor.use {
                if (it.moveToFirst()) {
                    nextOrder = it.getInt(0) + 1
                }
            }
            nextOrder
        }
        val cv = ContentValues().apply {
            if (emp.id > 0) {
                put(COL_EMP_ID, emp.id)
            }
            put(COL_EMP_NAME, emp.name)
            put(COL_EMP_DESIGNATION, emp.designation)
            put(COL_EMP_BANK_ACC, emp.bankAccountNo)
            put(COL_EMP_IFSC, emp.ifscCode)
            put(COL_EMP_RATE, emp.perDayRate)
            put(COL_EMP_ORDER, effectiveOrder)
            put(COL_EMP_GENDER, emp.gender.ifBlank { emp.resolvedGender })
            put(COL_EMP_MARATHI_NAME, emp.customMarathiName)
            put(COL_EMP_PASSWORD, emp.password)
            put(COL_EMP_PHOTO, emp.profilePhotoBase64)
            put(COL_EMP_IS_ACTIVE, if (emp.isActive) 1 else 0)
        }
        return db.insertWithOnConflict(TABLE_EMPLOYEES, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun replaceEmployeesFromCloud(cloudEmployees: List<Employee>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_EMPLOYEES, null, null)
            for (emp in cloudEmployees) {
                val cv = ContentValues().apply {
                    put(COL_EMP_ID, emp.id)
                    put(COL_EMP_NAME, emp.name)
                    put(COL_EMP_DESIGNATION, emp.designation)
                    put(COL_EMP_BANK_ACC, emp.bankAccountNo)
                    put(COL_EMP_IFSC, emp.ifscCode)
                    put(COL_EMP_RATE, emp.perDayRate)
                    put(COL_EMP_ORDER, emp.displayOrder)
                    put(COL_EMP_GENDER, emp.gender.ifBlank { emp.resolvedGender })
                    put(COL_EMP_MARATHI_NAME, emp.customMarathiName)
                    put(COL_EMP_PASSWORD, emp.password)
                    put(COL_EMP_PHOTO, emp.profilePhotoBase64)
                    put(COL_EMP_IS_ACTIVE, if (emp.isActive) 1 else 0)
                }
                db.insert(TABLE_EMPLOYEES, null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun updateEmployee(emp: Employee): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_EMP_NAME, emp.name)
            put(COL_EMP_DESIGNATION, emp.designation)
            put(COL_EMP_BANK_ACC, emp.bankAccountNo)
            put(COL_EMP_IFSC, emp.ifscCode)
            put(COL_EMP_RATE, emp.perDayRate)
            put(COL_EMP_ORDER, emp.displayOrder)
            put(COL_EMP_GENDER, emp.gender.ifBlank { emp.resolvedGender })
            put(COL_EMP_MARATHI_NAME, emp.customMarathiName)
            put(COL_EMP_PASSWORD, emp.password)
            put(COL_EMP_PHOTO, emp.profilePhotoBase64)
            put(COL_EMP_IS_ACTIVE, if (emp.isActive) 1 else 0)
        }
        return db.update(TABLE_EMPLOYEES, cv, "$COL_EMP_ID = ?", arrayOf(emp.id.toString()))
    }

    fun updateEmployeePassword(id: Long, newPassword: String): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_EMP_PASSWORD, newPassword)
        }
        return db.update(TABLE_EMPLOYEES, cv, "$COL_EMP_ID = ?", arrayOf(id.toString()))
    }

    fun deleteEmployee(id: Long): Int {
        val db = writableDatabase
        db.delete(TABLE_ATTENDANCE, "$COL_ATT_EMP_ID = ?", arrayOf(id.toString()))
        return db.delete(TABLE_EMPLOYEES, "$COL_EMP_ID = ?", arrayOf(id.toString()))
    }

    fun reorderEmployees(orderedEmployees: List<Employee>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            orderedEmployees.forEachIndexed { index, emp ->
                val cv = ContentValues().apply {
                    put(COL_EMP_ORDER, index + 1)
                }
                db.update(TABLE_EMPLOYEES, cv, "$COL_EMP_ID = ?", arrayOf(emp.id.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- Session & Attendance Operations ---

    fun getAllSessions(): List<AttendanceSession> {
        val list = mutableListOf<AttendanceSession>()
        val db = readableDatabase
        val cursor = db.query(TABLE_SESSIONS, null, null, null, null, null, "$COL_SESS_CREATED_AT DESC, $COL_SESS_ID DESC")
        cursor.use {
            while (it.moveToNext()) {
                val datesJson = it.getString(it.getColumnIndexOrThrow(COL_SESS_DATE_COLS))
                val dates = mutableListOf<String>()
                try {
                    val arr = JSONArray(datesJson)
                    for (i in 0 until arr.length()) {
                        dates.add(arr.getString(i))
                    }
                } catch (_: Exception) {}

                val days = mutableListOf<String>()
                val dayNamesColIdx = it.getColumnIndex(COL_SESS_DAY_NAMES)
                if (dayNamesColIdx != -1) {
                    val daysJson = it.getString(dayNamesColIdx)
                    try {
                        val arr = JSONArray(daysJson)
                        for (i in 0 until arr.length()) {
                            days.add(arr.getString(i))
                        }
                    } catch (_: Exception) {}
                }

                val monthYear = it.getString(it.getColumnIndexOrThrow(COL_SESS_MONTH_YEAR))
                val storedSundayDate = it.getString(it.getColumnIndexOrThrow(COL_SESS_SUNDAY_DATE))
                val (resolvedDayNames, wasRepaired) = IndianTimeHelper.repairSessionDayNames(
                    dates = dates,
                    storedDayNames = days,
                    monthYear = monthYear,
                    sundayDate = storedSundayDate
                )
                val sessId = it.getLong(it.getColumnIndexOrThrow(COL_SESS_ID))
                val resolvedSundayDate = if (wasRepaired && resolvedDayNames.size == dates.size) {
                    val sunIdx = resolvedDayNames.indexOfFirst { d -> d.equals("SUN", ignoreCase = true) }
                    if (sunIdx in dates.indices) dates[sunIdx] else storedSundayDate
                } else storedSundayDate

                if (wasRepaired && resolvedDayNames.isNotEmpty()) {
                    try {
                        val fixCv = ContentValues().apply {
                            put(COL_SESS_DAY_NAMES, JSONArray(resolvedDayNames).toString())
                            put(COL_SESS_SUNDAY_DATE, resolvedSundayDate)
                        }
                        writableDatabase.update(TABLE_SESSIONS, fixCv, "$COL_SESS_ID = ?", arrayOf(sessId.toString()))
                    } catch (_: Exception) {}
                }

                val isPaidColIdx = it.getColumnIndex(COL_SESS_IS_PAID)
                val isPaid = if (isPaidColIdx != -1) it.getInt(isPaidColIdx) == 1 else false
                val paidDateColIdx = it.getColumnIndex(COL_SESS_PAID_DATE)
                val paidDate = if (paidDateColIdx != -1) it.getString(paidDateColIdx) ?: "" else ""
                val lockedColIdx = it.getColumnIndex(COL_SESS_LOCKED_STATE)
                val isLocked: Boolean? = if (lockedColIdx != -1) {
                    when (it.getInt(lockedColIdx)) {
                        1 -> true
                        0 -> false
                        else -> null
                    }
                } else null
                val rateColIdx = it.getColumnIndex(COL_SESS_DAILY_RATE)
                val dailyPayRate: Double? = if (rateColIdx != -1 && !it.isNull(rateColIdx)) {
                    it.getDouble(rateColIdx).takeIf { r -> r > 0.0 }
                } else null

                val holidayDates = mutableListOf<String>()
                val holidayColIdx = it.getColumnIndex(COL_SESS_HOLIDAY_DATES)
                if (holidayColIdx != -1) {
                    val holidayJson = it.getString(holidayColIdx) ?: "[]"
                    try {
                        val arr = JSONArray(holidayJson)
                        for (i in 0 until arr.length()) {
                            holidayDates.add(arr.getString(i))
                        }
                    } catch (_: Exception) {}
                }

                list.add(
                    AttendanceSession(
                        id = sessId,
                        title = it.getString(it.getColumnIndexOrThrow(COL_SESS_TITLE)),
                        monthYear = monthYear,
                        dateColumns = dates,
                        dayNames = resolvedDayNames,
                        sundayDate = resolvedSundayDate,
                        holidayDates = holidayDates,
                        createdAt = it.getLong(it.getColumnIndexOrThrow(COL_SESS_CREATED_AT)),
                        isPaid = isPaid,
                        paidDate = paidDate,
                        isLocked = isLocked,
                        dailyPayRate = dailyPayRate
                    )
                )
            }
        }
        // Always sort chronologically by actual calendar week date (newest calendar week first)
        return list.sortedWith(
            compareByDescending<AttendanceSession> { sess ->
                IndianTimeHelper.getSessionCalendarTimestamp(sess)
            }.thenByDescending { it.id }
        )
    }

    fun insertSession(session: AttendanceSession): Long {
        val db = writableDatabase
        val cv = ContentValues().apply {
            if (session.id > 0) {
                put(COL_SESS_ID, session.id)
            }
            put(COL_SESS_TITLE, session.title)
            put(COL_SESS_MONTH_YEAR, session.monthYear)
            put(COL_SESS_DATE_COLS, JSONArray(session.dateColumns).toString())
            put(COL_SESS_DAY_NAMES, JSONArray(session.dayNames).toString())
            put(COL_SESS_SUNDAY_DATE, session.sundayDate)
            put(COL_SESS_HOLIDAY_DATES, JSONArray(session.holidayDates).toString())
            put(COL_SESS_CREATED_AT, session.createdAt)
            put(COL_SESS_IS_PAID, if (session.isPaid) 1 else 0)
            put(COL_SESS_PAID_DATE, session.paidDate)
            put(COL_SESS_LOCKED_STATE, when (session.isLocked) { true -> 1; false -> 0; null -> -1 })
            val customRate = session.dailyPayRate?.takeIf { it > 0.0 }
            if (customRate != null) put(COL_SESS_DAILY_RATE, customRate) else putNull(COL_SESS_DAILY_RATE)
        }
        return db.insertWithOnConflict(TABLE_SESSIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertSessionAndAttendanceFromCloud(session: AttendanceSession, entries: List<StaffAttendanceEntry>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cv = ContentValues().apply {
                put(COL_SESS_ID, session.id)
                put(COL_SESS_TITLE, session.title)
                put(COL_SESS_MONTH_YEAR, session.monthYear)
                put(COL_SESS_DATE_COLS, JSONArray(session.dateColumns).toString())
                put(COL_SESS_DAY_NAMES, JSONArray(session.dayNames).toString())
                put(COL_SESS_SUNDAY_DATE, session.sundayDate)
                put(COL_SESS_HOLIDAY_DATES, JSONArray(session.holidayDates).toString())
                put(COL_SESS_CREATED_AT, session.createdAt)
                put(COL_SESS_IS_PAID, if (session.isPaid) 1 else 0)
                put(COL_SESS_PAID_DATE, session.paidDate)
                put(COL_SESS_LOCKED_STATE, when (session.isLocked) { true -> 1; false -> 0; null -> -1 })
                val customRate = session.dailyPayRate?.takeIf { it > 0.0 }
                if (customRate != null) put(COL_SESS_DAILY_RATE, customRate) else putNull(COL_SESS_DAILY_RATE)
            }
            db.insertWithOnConflict(TABLE_SESSIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)

            for (entry in entries) {
                val statusObj = JSONObject()
                for ((k, v) in entry.dailyStatus) {
                    statusObj.put(k, v)
                }
                val attCv = ContentValues().apply {
                    put(COL_ATT_SESS_ID, session.id)
                    put(COL_ATT_EMP_ID, entry.employee.id)
                    put(COL_ATT_DAYS, entry.daysAttended)
                    put(COL_ATT_DAILY_STATUS, statusObj.toString())
                }
                db.insertWithOnConflict(TABLE_ATTENDANCE, null, attCv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun createSessionWithCarriedEmployees(session: AttendanceSession, defaultDays: Int = 0): Long {
        val newSessId = insertSession(session)
        val employees = getAllEmployees().filter { it.isActive }
        val entries = employees.map { emp ->
            StaffAttendanceEntry(
                employee = emp,
                daysAttended = defaultDays,
                dailyStatus = emptyMap()
            )
        }
        saveStaffAttendance(newSessId, entries)
        return newSessId
    }

    fun updateSession(session: AttendanceSession): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_SESS_TITLE, session.title)
            put(COL_SESS_MONTH_YEAR, session.monthYear)
            put(COL_SESS_DATE_COLS, JSONArray(session.dateColumns).toString())
            put(COL_SESS_DAY_NAMES, JSONArray(session.dayNames).toString())
            put(COL_SESS_SUNDAY_DATE, session.sundayDate)
            put(COL_SESS_HOLIDAY_DATES, JSONArray(session.holidayDates).toString())
            put(COL_SESS_IS_PAID, if (session.isPaid) 1 else 0)
            put(COL_SESS_PAID_DATE, session.paidDate)
            put(COL_SESS_LOCKED_STATE, when (session.isLocked) { true -> 1; false -> 0; null -> -1 })
            val customRate = session.dailyPayRate?.takeIf { it > 0.0 }
            if (customRate != null) put(COL_SESS_DAILY_RATE, customRate) else putNull(COL_SESS_DAILY_RATE)
        }
        return db.update(TABLE_SESSIONS, cv, "$COL_SESS_ID = ?", arrayOf(session.id.toString()))
    }

    fun updateSessionPaidStatus(sessionId: Long, isPaid: Boolean, paidDate: String = ""): Int {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put(COL_SESS_IS_PAID, if (isPaid) 1 else 0)
            put(COL_SESS_PAID_DATE, paidDate)
            put(COL_SESS_LOCKED_STATE, if (isPaid) 1 else 0)
        }
        return db.update(TABLE_SESSIONS, cv, "$COL_SESS_ID = ?", arrayOf(sessionId.toString()))
    }

    /**
     * Updates session to match current Indian Time Zone (current month and week)
     */
    fun syncToCurrentIndianTime(sessionId: Long): AttendanceSession {
        val autoInfo = IndianTimeHelper.getCurrentWeekInfo()
        val updated = AttendanceSession(
            id = sessionId,
            title = autoInfo.title,
            monthYear = autoInfo.monthYear,
            dateColumns = autoInfo.dateColumns,
            dayNames = autoInfo.dayNames,
            sundayDate = autoInfo.sundayDate
        )
        updateSession(updated)
        return updated
    }

    fun deleteSession(sessionId: Long): Int {
        val db = writableDatabase
        db.delete(TABLE_ATTENDANCE, "$COL_ATT_SESS_ID = ?", arrayOf(sessionId.toString()))
        return db.delete(TABLE_SESSIONS, "$COL_SESS_ID = ?", arrayOf(sessionId.toString()))
    }

    fun getStaffAttendanceForSession(sessionId: Long): List<StaffAttendanceEntry> {
        val employees = getAllEmployees()
        val db = readableDatabase
        val recordsMap = mutableMapOf<Long, Pair<Int, Map<String, String>>>()

        var sessionHolidayDates = emptyList<String>()
        var sessionDateColumns = emptyList<String>()
        val sessCursor = db.query(
            TABLE_SESSIONS,
            arrayOf(COL_SESS_DATE_COLS, COL_SESS_HOLIDAY_DATES),
            "$COL_SESS_ID = ?",
            arrayOf(sessionId.toString()),
            null,
            null,
            null
        )
        sessCursor.use {
            if (it.moveToFirst()) {
                try {
                    val dArr = JSONArray(it.getString(it.getColumnIndexOrThrow(COL_SESS_DATE_COLS)))
                    sessionDateColumns = (0 until dArr.length()).map { idx -> dArr.getString(idx) }
                } catch (_: Exception) {}
                try {
                    val hIdx = it.getColumnIndex(COL_SESS_HOLIDAY_DATES)
                    if (hIdx != -1) {
                        val hArr = JSONArray(it.getString(hIdx) ?: "[]")
                        sessionHolidayDates = (0 until hArr.length()).map { idx -> hArr.getString(idx) }
                    }
                } catch (_: Exception) {}
            }
        }

        val cursor = db.query(
            TABLE_ATTENDANCE,
            null,
            "$COL_ATT_SESS_ID = ?",
            arrayOf(sessionId.toString()),
            null,
            null,
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                val empId = it.getLong(it.getColumnIndexOrThrow(COL_ATT_EMP_ID))
                val days = it.getInt(it.getColumnIndexOrThrow(COL_ATT_DAYS))
                val statusJson = it.getString(it.getColumnIndexOrThrow(COL_ATT_DAILY_STATUS))
                val map = mutableMapOf<String, String>()
                try {
                    val obj = JSONObject(statusJson)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k] = obj.getString(k)
                    }
                } catch (_: Exception) {}
                recordsMap[empId] = Pair(days, map)
            }
        }

        val targetEmployees = if (recordsMap.isEmpty()) {
            employees.filter { it.isActive }
        } else {
            employees.filter { recordsMap.containsKey(it.id) }
        }

        return targetEmployees.map { emp ->
            val rec = recordsMap[emp.id]
            val dailyMap = rec?.second ?: emptyMap()
            val savedDays = rec?.first ?: 0
            val dateKeysMap = dailyMap.filterKeys {
                !it.startsWith("__") &&
                    it != StaffAttendanceEntry.APPEAL_NOTE_KEY &&
                    it != StaffAttendanceEntry.APPEAL_RESOLVED_KEY
            }
            val finalDays = if (dateKeysMap.isNotEmpty()) {
                calculateAttendedDays(
                    dailyStatus = dailyMap,
                    dateColumns = sessionDateColumns.ifEmpty { null },
                    holidayDates = sessionHolidayDates
                )
            } else {
                savedDays.coerceIn(0, 7)
            }
            StaffAttendanceEntry(
                employee = emp,
                daysAttended = finalDays,
                dailyStatus = dailyMap
            )
        }
    }

    fun setSessionEmployees(sessionId: Long, selectedEmployees: List<Employee>) {
        val currentEntries = getStaffAttendanceForSession(sessionId).associateBy { it.employee.id }
        val selectedIds = selectedEmployees.map { it.id }.toSet()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val existingIds = currentEntries.keys
            for (empId in existingIds) {
                if (empId !in selectedIds) {
                    db.delete(
                        TABLE_ATTENDANCE,
                        "$COL_ATT_SESS_ID = ? AND $COL_ATT_EMP_ID = ?",
                        arrayOf(sessionId.toString(), empId.toString())
                    )
                }
            }
            for (emp in selectedEmployees) {
                if (emp.id !in existingIds) {
                    val cv = ContentValues().apply {
                        put(COL_ATT_SESS_ID, sessionId)
                        put(COL_ATT_EMP_ID, emp.id)
                        put(COL_ATT_DAYS, 0)
                        put(COL_ATT_DAILY_STATUS, "{}")
                    }
                    db.insertWithOnConflict(TABLE_ATTENDANCE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun saveStaffAttendance(sessionId: Long, entries: List<StaffAttendanceEntry>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (entry in entries) {
                val statusObj = JSONObject()
                for ((k, v) in entry.dailyStatus) {
                    statusObj.put(k, v)
                }
                val cv = ContentValues().apply {
                    put(COL_ATT_SESS_ID, sessionId)
                    put(COL_ATT_EMP_ID, entry.employee.id)
                    put(COL_ATT_DAYS, entry.daysAttended)
                    put(COL_ATT_DAILY_STATUS, statusObj.toString())
                }
                db.insertWithOnConflict(TABLE_ATTENDANCE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getAllPendingAppeals(): List<com.uom.vvdmc.ntsc.data.model.PaymentAppealItem> {
        val appeals = mutableListOf<com.uom.vvdmc.ntsc.data.model.PaymentAppealItem>()
        val employeesMap = getAllEmployees().associateBy { it.id }
        val sessionsMap = getAllSessions().associateBy { it.id }
        val db = readableDatabase

        try {
            val cursor = db.query(
                TABLE_ATTENDANCE,
                null,
                "$COL_ATT_DAILY_STATUS LIKE '%${StaffAttendanceEntry.APPEAL_NOTE_KEY}%' OR $COL_ATT_DAILY_STATUS LIKE '%__APPEAL_NOTE__%'",
                null,
                null,
                null,
                null
            )
            cursor.use {
                while (it.moveToNext()) {
                    val sessId = it.getLong(it.getColumnIndexOrThrow(COL_ATT_SESS_ID))
                    val empId = it.getLong(it.getColumnIndexOrThrow(COL_ATT_EMP_ID))
                    val days = it.getInt(it.getColumnIndexOrThrow(COL_ATT_DAYS))
                    val statusJson = it.getString(it.getColumnIndexOrThrow(COL_ATT_DAILY_STATUS))

                    val map = mutableMapOf<String, String>()
                    try {
                        val obj = JSONObject(statusJson)
                        val keys = obj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            map[k] = obj.getString(k)
                        }
                    } catch (_: Exception) {}

                    val note = map[StaffAttendanceEntry.APPEAL_NOTE_KEY] ?: map["__APPEAL_NOTE__"]
                    if (!note.isNullOrBlank()) {
                        val sess = sessionsMap[sessId] ?: AttendanceSession(id = sessId)
                        val emp = employeesMap[empId] ?: Employee(id = empId, name = "Staff #$empId", designation = "Staff")
                        val entry = StaffAttendanceEntry(
                            employee = emp,
                            daysAttended = days,
                            dailyStatus = map
                        )
                        appeals.add(
                            com.uom.vvdmc.ntsc.data.model.PaymentAppealItem(
                                session = sess,
                                entry = entry,
                                appealNote = note
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return appeals
    }

    fun clearAllData() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_ATTENDANCE, null, null)
            db.delete(TABLE_SESSIONS, null, null)
            db.delete(TABLE_EMPLOYEES, null, null)
            // Note: TABLE_LOGS is intentionally preserved across backup restores / resets
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- Audit Logs Operations ---

    fun insertLog(log: ActivityLog): Long {
        val db = writableDatabase
        ensureLogsTableExists(db)
        val cv = ContentValues().apply {
            put(COL_LOG_UID, log.uid)
            put(COL_LOG_TS, log.timestamp)
            put(COL_LOG_CATEGORY, log.category.name)
            put(COL_LOG_ACTOR_ROLE, log.actorRole)
            put(COL_LOG_ACTOR_ID, log.actorId)
            put(COL_LOG_ACTOR_NAME, log.actorName)
            if (log.targetEmployeeId != null) put(COL_LOG_TARGET_EMP_ID, log.targetEmployeeId)
            else putNull(COL_LOG_TARGET_EMP_ID)
            put(COL_LOG_TARGET_EMP_NAME, log.targetEmployeeName)
            if (log.sessionId != null) put(COL_LOG_SESSION_ID, log.sessionId)
            else putNull(COL_LOG_SESSION_ID)
            put(COL_LOG_SESSION_LABEL, log.sessionLabel)
            put(COL_LOG_ACTION, log.action)
            put(COL_LOG_DETAILS, log.details)
            put(COL_LOG_DEVICE_INFO, log.deviceInfo)
        }
        return db.insertWithOnConflict(TABLE_LOGS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun insertLogsBatch(logs: List<ActivityLog>): List<ActivityLog> {
        if (logs.isEmpty()) return emptyList()
        val inserted = mutableListOf<ActivityLog>()
        val db = writableDatabase
        ensureLogsTableExists(db)
        db.beginTransaction()
        try {
            for (log in logs) {
                val cv = ContentValues().apply {
                    put(COL_LOG_UID, log.uid)
                    put(COL_LOG_TS, log.timestamp)
                    put(COL_LOG_CATEGORY, log.category.name)
                    put(COL_LOG_ACTOR_ROLE, log.actorRole)
                    put(COL_LOG_ACTOR_ID, log.actorId)
                    put(COL_LOG_ACTOR_NAME, log.actorName)
                    if (log.targetEmployeeId != null) put(COL_LOG_TARGET_EMP_ID, log.targetEmployeeId)
                    else putNull(COL_LOG_TARGET_EMP_ID)
                    put(COL_LOG_TARGET_EMP_NAME, log.targetEmployeeName)
                    if (log.sessionId != null) put(COL_LOG_SESSION_ID, log.sessionId)
                    else putNull(COL_LOG_SESSION_ID)
                    put(COL_LOG_SESSION_LABEL, log.sessionLabel)
                    put(COL_LOG_ACTION, log.action)
                    put(COL_LOG_DETAILS, log.details)
                    put(COL_LOG_DEVICE_INFO, log.deviceInfo)
                }
                val rowId = db.insertWithOnConflict(TABLE_LOGS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                if (rowId != -1L) {
                    inserted.add(log.copy(id = rowId))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    fun getAllLogs(limit: Int = 5000): List<ActivityLog> {
        val list = mutableListOf<ActivityLog>()
        val db = readableDatabase
        ensureLogsTableExists(db)
        val cursor = db.query(
            TABLE_LOGS,
            null,
            null,
            null,
            null,
            null,
            "$COL_LOG_TS DESC, $COL_LOG_ID DESC",
            if (limit > 0) limit.toString() else null
        )
        cursor.use {
            while (it.moveToNext()) {
                val targetEmpIdx = it.getColumnIndexOrThrow(COL_LOG_TARGET_EMP_ID)
                val targetEmpId = if (it.isNull(targetEmpIdx)) null else it.getLong(targetEmpIdx)
                val sessIdx = it.getColumnIndexOrThrow(COL_LOG_SESSION_ID)
                val sessId = if (it.isNull(sessIdx)) null else it.getLong(sessIdx)
                list.add(
                    ActivityLog(
                        id = it.getLong(it.getColumnIndexOrThrow(COL_LOG_ID)),
                        uid = it.getString(it.getColumnIndexOrThrow(COL_LOG_UID)),
                        timestamp = it.getLong(it.getColumnIndexOrThrow(COL_LOG_TS)),
                        category = LogCategory.fromName(it.getString(it.getColumnIndexOrThrow(COL_LOG_CATEGORY))),
                        actorRole = it.getString(it.getColumnIndexOrThrow(COL_LOG_ACTOR_ROLE)),
                        actorId = it.getLong(it.getColumnIndexOrThrow(COL_LOG_ACTOR_ID)),
                        actorName = it.getString(it.getColumnIndexOrThrow(COL_LOG_ACTOR_NAME)),
                        targetEmployeeId = targetEmpId,
                        targetEmployeeName = it.getString(it.getColumnIndexOrThrow(COL_LOG_TARGET_EMP_NAME)),
                        sessionId = sessId,
                        sessionLabel = it.getString(it.getColumnIndexOrThrow(COL_LOG_SESSION_LABEL)),
                        action = it.getString(it.getColumnIndexOrThrow(COL_LOG_ACTION)),
                        details = it.getString(it.getColumnIndexOrThrow(COL_LOG_DETAILS)),
                        deviceInfo = it.getString(it.getColumnIndexOrThrow(COL_LOG_DEVICE_INFO))
                    )
                )
            }
        }
        return list
    }

    fun getLogsCount(): Int {
        val db = readableDatabase
        ensureLogsTableExists(db)
        val cursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_LOGS", null)
        cursor.use {
            if (it.moveToFirst()) return it.getInt(0)
        }
        return 0
    }
}
