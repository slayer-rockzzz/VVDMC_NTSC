package com.uom.vvdmc.ntsc

import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import com.uom.vvdmc.ntsc.data.model.Employee
import com.uom.vvdmc.ntsc.data.model.StaffAttendanceEntry
import com.uom.vvdmc.ntsc.util.IndianTimeHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffModelTest {

    @Test
    fun testEmployeeDefaultRate() {
        val emp = Employee(
            name = "Mr. Prasad R. Dhure",
            designation = "Jr. Ty. Clerk",
            bankAccountNo = "10234567890",
            ifscCode = "SBIN0000300"
        )
        assertEquals(600.0, emp.perDayRate, 0.001)
    }

    @Test
    fun testAttendanceSessionDefaults() {
        val session = AttendanceSession()
        assertEquals("DAILY ATTENDANCE FOR THE MONTH OF OCTOBER 2026", session.title)
        assertEquals(7, session.dateColumns.size)
        assertEquals(7, session.dayNames.size)
        assertEquals("01", session.sundayDate)
        assertTrue(session.holidayDates.isEmpty())

        val withHoliday = session.copy(holidayDates = listOf("28", "30"))
        assertEquals(listOf("28", "30"), withHoliday.holidayDates)
    }

    @Test
    fun testIndianTimeHelperCurrentWeek() {
        val week = IndianTimeHelper.getCurrentWeekInfo()
        assertEquals(7, week.dateColumns.size)
        assertEquals(7, week.dayNames.size)
        assertTrue(week.dayNames.contains("SUN"))
        assertTrue(week.title.startsWith("DAILY ATTENDANCE FOR THE MONTH OF"))
    }

    @Test
    fun testDeriveDayNames() {
        val dates = listOf("26", "27", "28", "29", "30", "31", "01")
        val days = IndianTimeHelper.deriveDayNames(dates, "OCTOBER 2026")
        assertEquals(7, days.size)
        assertEquals("MON", days[0])
        assertEquals("SUN", days[6])
    }

    @Test
    fun testRemunerationCalculation() {
        val emp1 = Employee(name = "Emp 1", designation = "Clerk", bankAccountNo = "111", ifscCode = "IFSC1", perDayRate = 600.0)
        val emp2 = Employee(name = "Emp 2", designation = "Peon", bankAccountNo = "222", ifscCode = "IFSC2", perDayRate = 600.0)

        val entries = listOf(
            StaffAttendanceEntry(employee = emp1, daysAttended = 5),
            StaffAttendanceEntry(employee = emp2, daysAttended = 6)
        )

        val totalDays = entries.sumOf { it.daysAttended }
        val totalAmount = entries.sumOf { it.daysAttended * it.employee.perDayRate }

        assertEquals(11, totalDays)
        assertEquals(6600.0, totalAmount, 0.001)
    }

    @Test
    fun testUniqueWeekProgression() {
        val initialWeek = IndianTimeHelper.getCurrentWeekInfo()
        val session1 = AttendanceSession(
            id = 1,
            title = initialWeek.title,
            dateColumns = initialWeek.dateColumns,
            dayNames = initialWeek.dayNames,
            monthYear = initialWeek.monthYear,
            sundayDate = initialWeek.sundayDate
        )

        val sessions = mutableListOf(session1)

        // Previous week should be different from initial week
        val prevWeek = IndianTimeHelper.getPreviousUniqueWeekInfo(sessions)
        assertTrue(prevWeek.dateColumns != initialWeek.dateColumns || prevWeek.monthYear != initialWeek.monthYear)
        assertEquals(7, prevWeek.dateColumns.size)
        assertEquals(7, prevWeek.dayNames.size)

        // Add prevWeek to sessions
        val session0 = AttendanceSession(
            id = 2,
            title = prevWeek.title,
            dateColumns = prevWeek.dateColumns,
            dayNames = prevWeek.dayNames,
            monthYear = prevWeek.monthYear,
            sundayDate = prevWeek.sundayDate
        )
        sessions.add(session0)

        // Previous week again should be different from both initialWeek and prevWeek
        val prevWeek2 = IndianTimeHelper.getPreviousUniqueWeekInfo(sessions)
        assertTrue(sessions.none { it.dateColumns == prevWeek2.dateColumns && it.monthYear == prevWeek2.monthYear })

        // Next week should be different as well
        val nextWeek = IndianTimeHelper.getNextUniqueWeekInfo(sessions)
        assertTrue(sessions.none { it.dateColumns == nextWeek.dateColumns && it.monthYear == nextWeek.monthYear })
    }

    @Test
    fun testWeeksForMonthAndYearBackTo2014() {
        // Test year 2014, January (month index 0)
        val weeks2014 = IndianTimeHelper.getWeeksForMonthAndYear(0, 2014)
        assertTrue(weeks2014.isNotEmpty())
        for (w in weeks2014) {
            assertEquals(7, w.dateColumns.size)
            assertEquals(7, w.dayNames.size)
            assertTrue(w.monthYear.contains("2014"))
        }

        // Test month dropdown and year dropdown lists
        assertEquals(12, IndianTimeHelper.MONTHS.size)
        assertTrue(IndianTimeHelper.YEARS.contains("2014"))
        assertTrue(IndianTimeHelper.YEARS.contains("2026"))
        assertTrue(IndianTimeHelper.YEARS.contains("2035"))
    }

    @Test
    fun testChronologicalSessionSorting() {
        val sessInit = AttendanceSession(
            id = 1,
            title = "WEEK 1",
            dateColumns = listOf("26", "27", "28", "29", "30", "31", "01"),
            monthYear = "OCTOBER 2026",
            createdAt = 1000L
        )

        // Generated later in time (higher createdAt), but older calendar dates
        val sessPrev1 = AttendanceSession(
            id = 2,
            title = "WEEK PREV 1",
            dateColumns = listOf("19", "20", "21", "22", "23", "24", "25"),
            monthYear = "OCTOBER 2026",
            createdAt = 2000L
        )
        val sessPrev2 = AttendanceSession(
            id = 3,
            title = "WEEK PREV 2",
            dateColumns = listOf("12", "13", "14", "15", "16", "17", "18"),
            monthYear = "OCTOBER 2026",
            createdAt = 3000L
        )

        // Generated even later, but is a newer calendar date
        val sessNew = AttendanceSession(
            id = 4,
            title = "WEEK NEW",
            dateColumns = listOf("02", "03", "04", "05", "06", "07", "08"),
            monthYear = "NOVEMBER 2026",
            createdAt = 4000L
        )

        val sessions = listOf(sessInit, sessPrev1, sessPrev2, sessNew)

        val sorted = sessions.sortedWith(
            compareByDescending<AttendanceSession> {
                IndianTimeHelper.getSessionCalendarTimestamp(it)
            }.thenByDescending { it.id }
        )

        // Strictly chronological: Nov 02 > Oct 26 > Oct 19 > Oct 12
        assertEquals(4, sorted.size)
        assertEquals(4L, sorted[0].id) // Nov 02 - Nov 08 (newest date)
        assertEquals(1L, sorted[1].id) // Oct 26 - Nov 01
        assertEquals(2L, sorted[2].id) // Oct 19 - Oct 25
        assertEquals(3L, sorted[3].id) // Oct 12 - Oct 18 (oldest date)
    }

    @Test
    fun testGenderResolutionAndCleanName() {
        val empMale = Employee(name = "Mr. Prasad Ramesh Dhure", designation = "Jr. Ty. Clerk")
        assertEquals("Male", empMale.resolvedGender)
        assertEquals("Prasad Ramesh Dhure", empMale.cleanName)

        val empFemale = Employee(name = "Mrs. Nimisha Nitin Tambe", designation = "Jr. Ty. Clerk")
        assertEquals("Female", empFemale.resolvedGender)
        assertEquals("Nimisha Nitin Tambe", empFemale.cleanName)

        val empExplicit = Employee(name = "Alex Johnson", designation = "Peon", gender = "Female")
        assertEquals("Female", empExplicit.resolvedGender)
        assertEquals("Alex Johnson", empExplicit.cleanName)
    }

    @Test
    fun testFormatSessionDateRangeSlash() {
        val session = AttendanceSession(
            dateColumns = listOf("26", "27", "28", "29", "30", "31", "01"),
            monthYear = "OCTOBER 2026"
        )
        val (start, end) = IndianTimeHelper.formatSessionDateRangeSlash(session)
        assertEquals("26/10/2026", start)
        assertEquals("01/11/2026", end)
    }

    @Test
    fun testMarathiDateAndNumbers() {
        val session = AttendanceSession(
            dateColumns = listOf("26", "27", "28", "29", "30", "31", "01"),
            monthYear = "OCTOBER 2026"
        )
        val marathiWords = IndianTimeHelper.formatSessionDateRangeMarathiWords(session)
        assertEquals("२६ ऑक्टोबर ते १ नोव्हेंबर", marathiWords)

        val sessionSameMonth = AttendanceSession(
            dateColumns = listOf("12", "13", "14", "15", "16", "17", "18"),
            monthYear = "OCTOBER 2026"
        )
        val sameMonthWords = IndianTimeHelper.formatSessionDateRangeMarathiWords(sessionSameMonth)
        assertEquals("१२ ऑक्टोबर ते १८ ऑक्टोबर", sameMonthWords)

        val (startSlash, endSlash) = IndianTimeHelper.formatSessionDateRangeSlashMarathi(session)
        assertEquals("२६/१०/२०२६", startSlash)
        assertEquals("०१/११/२०२६", endSlash)

        val amountWords = IndianTimeHelper.convertAmountToMarathiWords(23400)
        assertEquals("तेवीस हजार चारशे रुपये", amountWords)

        val amountWords3000 = IndianTimeHelper.convertAmountToMarathiWords(3000)
        assertEquals("तीन हजार रुपये", amountWords3000)

        val amountWords3600 = IndianTimeHelper.convertAmountToMarathiWords(3600)
        assertEquals("तीन हजार सहाशे रुपये", amountWords3600)
    }

    @Test
    fun testEmployeeMarathiMapping() {
        val prasad = Employee(name = "Mr. Prasad R. Dhure", designation = "Jr. Ty. Clerk")
        assertEquals("श्री.प्रसाद रमेश धुरे", prasad.marathiName)
        assertEquals("टंकलिपिक", prasad.marathiDesignation)

        // Custom Marathi name override
        val customStaff = Employee(name = "Mr. Prasad R. Dhure", designation = "Jr. Ty. Clerk", customMarathiName = "श्री. प्रसाद आर. धुरे (सुधारित)")
        assertEquals("श्री. प्रसाद आर. धुरे (सुधारित)", customStaff.marathiName)

        val pujari = Employee(name = "Mr. Jeevan G. Pujari", designation = "IT Lab - Assistant")
        assertEquals("श्री.जीवन गंगाराम पुजारी", pujari.marathiName)
        assertEquals("संगणक प्रयोगशाळा सहाय्यक", pujari.marathiDesignation)

        val chindarkar = Employee(name = "Mr. Ganesh S. Chindarkar", designation = "Shipai-Cum- Hamal")
        assertEquals("श्री.गणेश सत्यविजय चिंदरकर", chindarkar.marathiName)
        assertEquals("शिपाई -कम -हमाल", chindarkar.marathiDesignation)
    }

    @Test
    fun testFirestoreAppealKeySanitization() {
        assertFalse(
            StaffAttendanceEntry.APPEAL_NOTE_KEY.startsWith("__") &&
                StaffAttendanceEntry.APPEAL_NOTE_KEY.endsWith("__")
        )
        assertFalse(
            StaffAttendanceEntry.APPEAL_RESOLVED_KEY.startsWith("__") &&
                StaffAttendanceEntry.APPEAL_RESOLVED_KEY.endsWith("__")
        )
        val raw = mapOf(
            "26" to "P:F",
            "__APPEAL_NOTE__" to "Bank delay",
            StaffAttendanceEntry.APPEAL_RESOLVED_KEY to "true",
            "__CUSTOM__" to "val"
        )
        val sanitized = com.uom.vvdmc.ntsc.util.FirebaseSyncManager.sanitizeDailyStatusForFirestore(raw)
        assertEquals("P:F", sanitized["26"])
        assertEquals("Bank delay", sanitized[StaffAttendanceEntry.APPEAL_NOTE_KEY])
        assertEquals("true", sanitized[StaffAttendanceEntry.APPEAL_RESOLVED_KEY])
        assertEquals("val", sanitized["CUSTOM"])
        assertFalse(sanitized.containsKey("__APPEAL_NOTE__"))
    }

    @Test
    fun testHelpdeskMessageNormalization() {
        val longText = "  " + "a".repeat(650) + "   "
        val normalized = com.uom.vvdmc.ntsc.util.FirebaseSyncManager.normalizeHelpdeskMessageText(longText)
        assertEquals(com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.MAX_MESSAGE_LENGTH, normalized.length)
        assertEquals("", com.uom.vvdmc.ntsc.util.FirebaseSyncManager.normalizeHelpdeskMessageText("   "))
    }

    @Test
    fun testHelpdeskQuotaAndPeerThreadId() {
        // 140 org daily pool divided across 7 users (including admin) = 20 msgs/user
        assertEquals(20, com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.calculatePerUserDailyLimit(140, 7))
        // When a 8th employee is added, limit redistributes evenly to 140 / 8 = 17 msgs/user
        assertEquals(17, com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.calculatePerUserDailyLimit(140, 8))
        // Minimum per-user safety floor enforced
        assertEquals(
            com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.MIN_PER_USER_LIMIT,
            com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.calculatePerUserDailyLimit(35, 20)
        )
        // Peer thread IDs are canonical regardless of participant order
        assertEquals("peer_3_5", com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.peerThreadId(3L, 5L))
        assertEquals("peer_3_5", com.uom.vvdmc.ntsc.data.model.HelpdeskConfig.peerThreadId(5L, 3L))
    }

    @Test
    fun testCalculateAttendedDaysExcludesHolidaysAndMetadata() {
        val dateCols = listOf("26", "27", "28", "29", "30", "31", "01")
        val dailyStatus = mapOf(
            "26" to "P:F",
            "27" to "P:H",
            "28" to "P:F",
            "29" to "A:F",
            "30" to "P",
            "31" to "L:F",
            "01" to "P:F",
            StaffAttendanceEntry.APPEAL_NOTE_KEY to "Please verify",
            StaffAttendanceEntry.APPEAL_RESOLVED_KEY to "false",
            "__APPEAL_NOTE__" to "Legacy"
        )

        // With no holidays: 26, 27, 28, 30, 01 => 5 attended days
        assertEquals(
            5,
            com.uom.vvdmc.ntsc.data.db.StaffDatabase.calculateAttendedDays(
                dailyStatus = dailyStatus,
                dateColumns = dateCols,
                holidayDates = emptyList()
            )
        )

        // Marking 28 and 01 as Holidays excludes them without modifying dailyStatus
        assertEquals(
            3,
            com.uom.vvdmc.ntsc.data.db.StaffDatabase.calculateAttendedDays(
                dailyStatus = dailyStatus,
                dateColumns = dateCols,
                holidayDates = listOf("28", "01")
            )
        )

        // Removing holiday restores original count (5) because underlying marks stay intact
        assertEquals(
            5,
            com.uom.vvdmc.ntsc.data.db.StaffDatabase.calculateAttendedDays(
                dailyStatus = dailyStatus,
                dateColumns = dateCols,
                holidayDates = emptyList()
            )
        )

        // Fallback without dateColumns also ignores holidays & metadata
        assertEquals(
            4,
            com.uom.vvdmc.ntsc.data.db.StaffDatabase.calculateAttendedDays(
                dailyStatus = dailyStatus,
                dateColumns = null,
                holidayDates = listOf("28")
            )
        )
    }

    @Test
    fun testActivityLogCategoryAndEmployeeFiltering() {
        assertEquals(
            com.uom.vvdmc.ntsc.data.model.LogCategory.ATTENDANCE,
            com.uom.vvdmc.ntsc.data.model.LogCategory.fromName(null)
        )
        assertEquals(
            com.uom.vvdmc.ntsc.data.model.LogCategory.ATTENDANCE,
            com.uom.vvdmc.ntsc.data.model.LogCategory.fromName("UNKNOWN_CATEGORY")
        )
        assertEquals(
            com.uom.vvdmc.ntsc.data.model.LogCategory.AUTH_SECURITY,
            com.uom.vvdmc.ntsc.data.model.LogCategory.fromName("auth_security")
        )
        assertEquals(
            com.uom.vvdmc.ntsc.data.model.LogCategory.APPEAL_HELPDESK,
            com.uom.vvdmc.ntsc.data.model.LogCategory.fromName("APPEAL_HELPDESK")
        )

        val employeeSubmittedLog = com.uom.vvdmc.ntsc.data.model.ActivityLog(
            category = com.uom.vvdmc.ntsc.data.model.LogCategory.ATTENDANCE,
            actorRole = com.uom.vvdmc.ntsc.data.model.LogActorRole.EMPLOYEE,
            actorId = 5L,
            actorName = "Mr. Jeevan G. Pujari",
            targetEmployeeId = 5L,
            targetEmployeeName = "Mr. Jeevan G. Pujari",
            action = "Employee Submitted Duty",
            details = "Date 26: Unmarked -> P:F"
        )
        assertTrue(employeeSubmittedLog.relatesToEmployee(5L))
        assertFalse(employeeSubmittedLog.relatesToEmployee(2L))

        val adminEditedStaffLog = com.uom.vvdmc.ntsc.data.model.ActivityLog(
            category = com.uom.vvdmc.ntsc.data.model.LogCategory.STAFF,
            actorRole = com.uom.vvdmc.ntsc.data.model.LogActorRole.ADMIN,
            actorId = -1L,
            actorName = "Admin",
            targetEmployeeId = 3L,
            targetEmployeeName = "Mrs. Prachi P. Mungekar",
            action = "Staff Details Updated",
            details = "Rate: Rs.600 -> Rs.650"
        )
        assertTrue(adminEditedStaffLog.relatesToEmployee(3L))
        assertFalse(adminEditedStaffLog.relatesToEmployee(5L))
    }

    @Test
    fun testPinSecurityHashingAndBankValidation() {
        val hashed = com.uom.vvdmc.ntsc.util.PinSecurityHelper.sha256Pin("4321")
        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isHashed(hashed))
        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.verifyPin("4321", hashed))
        assertFalse(com.uom.vvdmc.ntsc.util.PinSecurityHelper.verifyPin("1234", hashed))

        // Hashing an already-hashed value is idempotent
        assertEquals(hashed, com.uom.vvdmc.ntsc.util.PinSecurityHelper.sha256Pin(hashed))

        // Blank stored password defaults to "1234"
        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.verifyPin("1234", ""))
        assertFalse(com.uom.vvdmc.ntsc.util.PinSecurityHelper.verifyPin("9999", ""))

        // Legacy plaintext migration compatibility
        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.verifyPin("5678", "5678"))
        assertFalse(com.uom.vvdmc.ntsc.util.PinSecurityHelper.verifyPin("1234", "5678"))

        // IFSC & Bank Account validation
        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isValidIfsc("SBIN0000300"))
        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isValidIfsc(""))
        assertFalse(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isValidIfsc("INVALID123"))

        assertTrue(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isValidBankAccount("10234567890"))
        assertFalse(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isValidBankAccount("12345"))
        assertFalse(com.uom.vvdmc.ntsc.util.PinSecurityHelper.isValidBankAccount("123456789A"))
    }

    @Test
    fun testFutureDateDetectionAndTodayResolution() {
        val session = AttendanceSession(
            dateColumns = listOf("26", "27", "28", "29", "30", "31", "01"),
            monthYear = "OCTOBER 2026"
        )
        val oct28Ist = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata")).apply {
            set(2026, java.util.Calendar.OCTOBER, 28, 14, 0, 0)
        }
        assertFalse(IndianTimeHelper.isSessionDateInFuture(session, "26", oct28Ist))
        assertFalse(IndianTimeHelper.isSessionDateInFuture(session, "28", oct28Ist))
        assertTrue(IndianTimeHelper.isSessionDateInFuture(session, "29", oct28Ist))
        assertTrue(IndianTimeHelper.isSessionDateInFuture(session, "01", oct28Ist))
        assertEquals("28", IndianTimeHelper.getTodayDateStringInSession(session, oct28Ist))

        val nov15Ist = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata")).apply {
            set(2026, java.util.Calendar.NOVEMBER, 15, 10, 0, 0)
        }
        assertEquals(null, IndianTimeHelper.getTodayDateStringInSession(session, nov15Ist))
    }

    @Test
    fun testCsvImportDuplicateAnalysis() {
        val existing = listOf(
            Employee(id = 1L, name = "Mr. Prasad R. Dhure", designation = "Clerk", bankAccountNo = "10234567890"),
            Employee(id = 2L, name = "Mr. Jeevan G. Pujari", designation = "Lab Asst", bankAccountNo = "98765432100")
        )
        val imported = listOf(
            Employee(name = "mr. prasad r. dhure", designation = "Senior Clerk", bankAccountNo = "10234567890"),
            Employee(name = "Mr. Another Name", designation = "Peon", bankAccountNo = "98765432100"), // duplicate by bank account
            Employee(name = "Mrs. New Staff", designation = "Clerk", bankAccountNo = "555566667777")
        )
        val analysis = com.uom.vvdmc.ntsc.util.CsvAndBackupHelper.analyzeStaffCsvImport(imported, existing)
        assertEquals(3, analysis.totalRows)
        assertEquals(1, analysis.newEmployees.size)
        assertEquals("Mrs. New Staff", analysis.newEmployees[0].name)
        assertEquals(2, analysis.duplicates.size)
    }

    @Test
    fun testSessionRevokeTokenMatching() {
        // Pre-update legacy session (seenToken == null) should adopt baseline without false logout
        assertFalse(
            com.uom.vvdmc.ntsc.util.FirebaseSyncManager.shouldForceLogoutForRevokeToken(
                seenToken = null,
                cloudToken = "token-abc"
            )
        )
        // Fresh login when no revoke had occurred (seenToken == ""), then another device revokes -> force logout
        assertTrue(
            com.uom.vvdmc.ntsc.util.FirebaseSyncManager.shouldForceLogoutForRevokeToken(
                seenToken = "",
                cloudToken = "token-abc"
            )
        )
        // Matching token -> stays logged in
        assertFalse(
            com.uom.vvdmc.ntsc.util.FirebaseSyncManager.shouldForceLogoutForRevokeToken(
                seenToken = "token-abc",
                cloudToken = "token-abc"
            )
        )
        // New token pushed after password change / logout-all -> force logout
        assertTrue(
            com.uom.vvdmc.ntsc.util.FirebaseSyncManager.shouldForceLogoutForRevokeToken(
                seenToken = "token-abc",
                cloudToken = "token-xyz"
            )
        )
        // Blank cloud token never triggers logout
        assertFalse(
            com.uom.vvdmc.ntsc.util.FirebaseSyncManager.shouldForceLogoutForRevokeToken(
                seenToken = "token-abc",
                cloudToken = ""
            )
        )
    }

    @Test
    fun testFirebaseQuotaHelpersAndStorageBreakdown() {
        assertEquals("0 B", com.uom.vvdmc.ntsc.util.FirebaseSyncManager.formatByteSize(0L))
        assertEquals("512 B", com.uom.vvdmc.ntsc.util.FirebaseSyncManager.formatByteSize(512L))
        assertEquals("2.0 KB", com.uom.vvdmc.ntsc.util.FirebaseSyncManager.formatByteSize(2048L))
        assertEquals("1.50 MB", com.uom.vvdmc.ntsc.util.FirebaseSyncManager.formatByteSize(1536L * 1024L))
        assertEquals("1.00 GB", com.uom.vvdmc.ntsc.util.FirebaseSyncManager.formatByteSize(1024L * 1024L * 1024L))

        // 2026-10-28 06:00:00 UTC is 2026-10-27 23:00:00 PDT (UTC-7) in America/Los_Angeles
        val utcMorningCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.OCTOBER, 28, 6, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "2026-10-27",
            com.uom.vvdmc.ntsc.util.FirebaseSyncManager.getPacificDateKey(utcMorningCal.timeInMillis)
        )

        val breakdown = com.uom.vvdmc.ntsc.util.FirebaseSyncManager.FirebaseStorageBreakdown(
            employeesBytes = 1000L,
            employeeCount = 6,
            photosBytes = 600L,
            sessionsBytes = 2500L,
            sessionCount = 4,
            auditLogsBytes = 1200L,
            auditLogCount = 15,
            helpdeskBytes = 300L,
            helpdeskThreadCount = 2,
            configBytes = 500L,
            localSqliteBytes = 40960L
        )
        // Cloud total sums cloud categories only (excludes localSqliteBytes; photosBytes is already inside employeesBytes)
        assertEquals(5500L, breakdown.totalEstimatedCloudBytes)
    }

    @Test
    fun testPinLockoutRemainingCalculation() {
        assertEquals(5, com.uom.vvdmc.ntsc.util.PinSecurityHelper.MAX_FAILED_PIN_ATTEMPTS)
        assertEquals(30_000L, com.uom.vvdmc.ntsc.util.PinSecurityHelper.PIN_LOCKOUT_DURATION_MS)
        assertEquals(0L, com.uom.vvdmc.ntsc.util.PinSecurityHelper.getLockoutRemainingMs(0L, 1000L))
        assertEquals(0L, com.uom.vvdmc.ntsc.util.PinSecurityHelper.getLockoutRemainingMs(1000L, 2000L))
        assertEquals(15_000L, com.uom.vvdmc.ntsc.util.PinSecurityHelper.getLockoutRemainingMs(25_000L, 10_000L))
    }

    @Test
    fun testAppUpdateConfigValidationAndVersionCheck() {
        val update = com.uom.vvdmc.ntsc.data.model.AppUpdateConfig(
            versionCode = 3L,
            versionName = "1.2",
            downloadUrl = "https://github.com/user/repo/releases/download/v1.2/app-release.apk",
            releaseNotes = "Added in-app updates",
            sha256 = "  ${"a".repeat(64)}  ",
            isMandatory = false
        )
        assertTrue(update.isNewerThan(2L))
        assertFalse(update.isNewerThan(3L))
        assertFalse(update.isNewerThan(4L))

        assertEquals(null, com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.validateApkUrl(update.downloadUrl))
        assertTrue(
            com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.validateApkUrl("http://example.com/app.apk") != null
        )
        assertTrue(
            com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.validateApkUrl(
                "https://drive.google.com/file/d/12345/view?usp=sharing"
            ) != null
        )
        assertTrue(
            com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.validateApkUrl(
                "https://github.com/user/repo/releases/tag/v1.2"
            ) != null
        )
        assertTrue(com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.isValidSha256OrBlank(""))
        assertTrue(com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.isValidSha256OrBlank("A".repeat(64)))
        assertFalse(com.uom.vvdmc.ntsc.data.model.AppUpdateConfig.isValidSha256OrBlank("not-hex"))
    }

    @Test
    fun testSessionLockAndEffectiveDailyPayRate() {
        val emp = Employee(
            name = "Mr. Historical Staff",
            designation = "Peon",
            bankAccountNo = "111222333",
            ifscCode = "SBIN0000300",
            perDayRate = 600.0,
            isActive = false
        )
        assertFalse(emp.isActive)

        val defaultUnpaid = AttendanceSession(isPaid = false, isLocked = null, dailyPayRate = null)
        assertFalse(defaultUnpaid.isAttendanceLocked)
        assertEquals(600.0, defaultUnpaid.effectiveRateFor(emp), 0.001)

        val manuallyLockedUnpaid = AttendanceSession(isPaid = false, isLocked = true, dailyPayRate = 400.0)
        assertTrue(manuallyLockedUnpaid.isAttendanceLocked)
        assertEquals(400.0, manuallyLockedUnpaid.effectiveRateFor(emp), 0.001)

        val defaultPaid = AttendanceSession(isPaid = true, isLocked = null)
        assertTrue(defaultPaid.isAttendanceLocked)

        val manuallyUnlockedPaid = AttendanceSession(isPaid = true, isLocked = false, dailyPayRate = 0.0)
        assertFalse(manuallyUnlockedPaid.isAttendanceLocked)
        assertEquals(600.0, manuallyUnlockedPaid.effectiveRateFor(emp), 0.001)
    }

    @Test
    fun testBuildGitHubReleaseInfoParsing() {
        val sampleBody = """
            Automated signed release build from GitHub Actions.

            - **Version Name:** `1.2.0`
            - **Version Code:** `10200`
            - **APK SHA-256:** `f19bd959c7c8fbf1e47b0cad47dde927834e3ec108c59dc4591c43011a883591`
        """.trimIndent()
        val parsed = com.uom.vvdmc.ntsc.util.AppUpdateManager.buildGitHubReleaseInfo(
            tagName = "v1.2.0",
            releaseName = "NTSC v1.2.0 (build 10200)",
            body = sampleBody,
            assetName = "app-release.apk",
            assetSizeBytes = 18_621_107L,
            downloadUrl = "https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.2.0/app-release.apk",
            assetDigest = "sha256:F19BD959C7C8FBF1E47B0CAD47DDE927834E3EC108C59DC4591C43011A883591"
        )
        assertEquals("1.2.0", parsed.versionName)
        assertEquals(10200L, parsed.versionCode)
        assertEquals(
            "f19bd959c7c8fbf1e47b0cad47dde927834e3ec108c59dc4591c43011a883591",
            parsed.sha256
        )
        assertEquals(
            "https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.2.0/app-release.apk",
            parsed.downloadUrl
        )
        assertTrue(parsed.releaseNotes.contains("1.2.0"))

        val fallbackParsed = com.uom.vvdmc.ntsc.util.AppUpdateManager.buildGitHubReleaseInfo(
            tagName = "v1.3.4",
            releaseName = "Release 1.3.4",
            body = "Added dark mode polish",
            assetName = "app-release.apk",
            assetSizeBytes = 10_000_000L,
            downloadUrl = "https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.3.4/app-release.apk"
        )
        assertEquals("1.3.4", fallbackParsed.versionName)
        assertEquals(10304L, fallbackParsed.versionCode)
        assertEquals("Added dark mode polish", fallbackParsed.releaseNotes)
    }

    @Test
    fun testCrossYearWeekDayNamesAndTwoSundayFix() {
        val crossYearDates = listOf("30", "31", "01", "02", "03", "04", "05")
        val expectedDays = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

        // 30 Dec 2024 - 05 Jan 2025 has monthYear = "JANUARY 2025"
        val derived = IndianTimeHelper.deriveDayNames(crossYearDates, "JANUARY 2025")
        assertEquals(expectedDays, derived)
        assertEquals(1, derived.count { it == "SUN" })

        // January 2025 week picker should include "30 Dec - 05 Jan 2025"
        val jan2025Weeks = IndianTimeHelper.getWeeksForMonthAndYear(0, 2025)
        assertTrue(jan2025Weeks.any { it.dateColumns == crossYearDates && it.dayNames == expectedDays })

        // Auto-repair legacy corrupted dayNames where Jan 30..Feb 05 shifted day names so 02 became SUN
        val legacyCorrupted = listOf("THU", "FRI", "SAT", "SUN", "MON", "TUE", "WED")
        val (repaired, wasRepaired) = IndianTimeHelper.repairSessionDayNames(
            dates = crossYearDates,
            storedDayNames = legacyCorrupted,
            monthYear = "JANUARY 2025",
            sundayDate = "05"
        )
        assertTrue(wasRepaired)
        assertEquals(expectedDays, repaired)

        // Already valid dayNames need no repair
        val (unchanged, notRepaired) = IndianTimeHelper.repairSessionDayNames(
            dates = crossYearDates,
            storedDayNames = expectedDays,
            monthYear = "JANUARY 2025",
            sundayDate = "05"
        )
        assertFalse(notRepaired)
        assertEquals(expectedDays, unchanged)
    }

    @Test
    fun testSessionTimelineGapDetection() {
        // Week A: 30 Dec - 05 Jan 2025 (Mon 2024-12-30)
        val weekA = AttendanceSession(
            id = 1L,
            dateColumns = listOf("30", "31", "01", "02", "03", "04", "05"),
            monthYear = "JANUARY 2025",
            sundayDate = "05",
            dailyPayRate = 500.0
        )
        // Skip 06-12 Jan and 13-19 Jan (2 missing in-between weeks)
        // Week D: 20 Jan - 26 Jan 2025 (Mon 2025-01-20)
        val weekD = AttendanceSession(
            id = 2L,
            dateColumns = listOf("20", "21", "22", "23", "24", "25", "26"),
            monthYear = "JANUARY 2025",
            sundayDate = "26",
            dailyPayRate = 600.0
        )

        val timeline = IndianTimeHelper.buildSessionTimelineWithGaps(listOf(weekA, weekD))
        // Newest-first: Week D -> Missing(13-19 Jan) -> Missing(06-12 Jan) -> Week A
        assertEquals(4, timeline.size)

        val first = timeline[0] as IndianTimeHelper.SessionTimelineItem.Existing
        assertEquals(2L, first.session.id)
        assertEquals(2025, first.year)

        val gapNewer = timeline[1] as IndianTimeHelper.SessionTimelineItem.MissingGap
        assertEquals(listOf("13", "14", "15", "16", "17", "18", "19"), gapNewer.weekInfo.dateColumns)
        assertEquals(500.0, gapNewer.suggestedDailyPayRate ?: 0.0, 0.001)

        val gapOlder = timeline[2] as IndianTimeHelper.SessionTimelineItem.MissingGap
        assertEquals(listOf("06", "07", "08", "09", "10", "11", "12"), gapOlder.weekInfo.dateColumns)

        val last = timeline[3] as IndianTimeHelper.SessionTimelineItem.Existing
        assertEquals(1L, last.session.id)
        assertEquals(2025, last.year)
    }

    @Test
    fun testDualApkGitHubReleaseParsingAndTargets() {
        assertEquals("app_update_config", com.uom.vvdmc.ntsc.data.model.AppUpdateTarget.EMPLOYEE.firestoreDocId)
        assertEquals("app_update_config_admin", com.uom.vvdmc.ntsc.data.model.AppUpdateTarget.ADMIN.firestoreDocId)

        val empSha = "1".repeat(64)
        val adminSha = "2".repeat(64)
        val dualBody = """
            Automated signed release builds from GitHub Actions.

            - **Version Name:** `1.4.0`
            - **Version Code:** `10400`
            - **Employee APK SHA-256:** `$empSha`
            - **Admin APK SHA-256:** `$adminSha`

            Split Admin and Employee apps.
        """.trimIndent()

        val parsedDual = com.uom.vvdmc.ntsc.util.AppUpdateManager.buildGitHubDualReleaseInfo(
            tagName = "v1.4.0",
            releaseName = "NTSC v1.4.0 (build 10400)",
            body = dualBody,
            apkAssets = listOf(
                com.uom.vvdmc.ntsc.util.AppUpdateManager.ReleaseApkAsset(
                    name = "ntsc-employee-release.apk",
                    downloadUrl = "https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.4.0/ntsc-employee-release.apk",
                    sizeBytes = 17_000_000L
                ),
                com.uom.vvdmc.ntsc.util.AppUpdateManager.ReleaseApkAsset(
                    name = "ntsc-admin-release.apk",
                    downloadUrl = "https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.4.0/ntsc-admin-release.apk",
                    sizeBytes = 17_500_000L
                )
            )
        ).getOrThrow()

        assertEquals("1.4.0", parsedDual.versionName)
        assertEquals(10400L, parsedDual.versionCode)
        assertEquals("Split Admin and Employee apps.", parsedDual.releaseNotes)

        val emp = parsedDual.releaseFor(com.uom.vvdmc.ntsc.data.model.AppUpdateTarget.EMPLOYEE)!!
        assertEquals("ntsc-employee-release.apk", emp.assetName)
        assertEquals(empSha, emp.sha256)
        assertEquals(17_000_000L, emp.assetSizeBytes)

        val admin = parsedDual.releaseFor(com.uom.vvdmc.ntsc.data.model.AppUpdateTarget.ADMIN)!!
        assertEquals("ntsc-admin-release.apk", admin.assetName)
        assertEquals(adminSha, admin.sha256)
        assertEquals(17_500_000L, admin.assetSizeBytes)

        // Legacy single-APK release backward compatibility
        val legacyBody = """
            Automated signed release build from GitHub Actions.

            - **Version Name:** `1.3.2`
            - **Version Code:** `10302`
            - **APK SHA-256:** `${"a".repeat(64)}`
        """.trimIndent()
        val legacyDual = com.uom.vvdmc.ntsc.util.AppUpdateManager.buildGitHubDualReleaseInfo(
            tagName = "v1.3.2",
            releaseName = "NTSC v1.3.2 (build 10302)",
            body = legacyBody,
            apkAssets = listOf(
                com.uom.vvdmc.ntsc.util.AppUpdateManager.ReleaseApkAsset(
                    name = "app-release.apk",
                    downloadUrl = "https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.3.2/app-release.apk",
                    sizeBytes = 18_000_000L
                )
            )
        ).getOrThrow()

        val legacyEmp = legacyDual.releaseFor(com.uom.vvdmc.ntsc.data.model.AppUpdateTarget.EMPLOYEE)!!
        assertEquals("1.3.2", legacyEmp.versionName)
        assertEquals(10302L, legacyEmp.versionCode)
        assertEquals("a".repeat(64), legacyEmp.sha256)
        assertEquals("app-release.apk", legacyEmp.assetName)
        assertEquals(null, legacyDual.releaseFor(com.uom.vvdmc.ntsc.data.model.AppUpdateTarget.ADMIN))
    }

    @Test
    fun testSessionYearAndAvailableYearsExtraction() {
        val crossYear2025 = AttendanceSession(
            id = 1L,
            dateColumns = listOf("30", "31", "01", "02", "03", "04", "05"),
            monthYear = "JANUARY 2025",
            sundayDate = "05"
        )
        val oct2026 = AttendanceSession(
            id = 2L,
            dateColumns = listOf("12", "13", "14", "15", "16", "17", "18"),
            monthYear = "OCTOBER 2026",
            sundayDate = "18"
        )
        val nov2026 = AttendanceSession(
            id = 3L,
            dateColumns = listOf("02", "03", "04", "05", "06", "07", "08"),
            monthYear = "NOVEMBER 2026",
            sundayDate = "08"
        )

        assertEquals(2025, IndianTimeHelper.extractYearFromMonthYear("JANUARY 2025"))
        assertEquals(2025, IndianTimeHelper.getSessionYear(crossYear2025))
        assertEquals(2026, IndianTimeHelper.getSessionYear(oct2026))
        assertEquals(listOf("2026", "2025"), IndianTimeHelper.getAvailableYears(listOf(crossYear2025, oct2026, nov2026)))
    }
}


