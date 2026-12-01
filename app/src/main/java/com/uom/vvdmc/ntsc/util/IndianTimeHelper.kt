package com.uom.vvdmc.ntsc.util

import com.uom.vvdmc.ntsc.data.model.AttendanceSession
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object IndianTimeHelper {

    val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    val MONTHS = listOf(
        "JANUARY", "FEBRUARY", "MARCH", "APRIL", "MAY", "JUNE",
        "JULY", "AUGUST", "SEPTEMBER", "OCTOBER", "NOVEMBER", "DECEMBER"
    )

    // Supported year range starting from 2014
    val YEARS = (2014..2035).map { it.toString() }

    fun getCurrentMonthYear(): String {
        val cal = Calendar.getInstance(IST)
        val fmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }
        return fmt.format(cal.time).uppercase()
    }

    fun getCurrentSessionTitle(): String {
        return "DAILY ATTENDANCE FOR THE MONTH OF ${getCurrentMonthYear()}"
    }

    data class AutoWeekInfo(
        val monthYear: String,
        val title: String,
        val dateColumns: List<String>,
        val dayNames: List<String>,
        val sundayDate: String,
        val weekRangeLabel: String = ""
    )

    /**
     * Builds full week details (Monday to Sunday) given a Calendar set to Monday
     */
    fun getWeekInfoFromCalendar(mondayCal: Calendar): AutoWeekInfo {
        val cal = mondayCal.clone() as Calendar
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)

        val dates = mutableListOf<String>()
        val days = mutableListOf<String>()
        var sunday = ""

        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH).apply { timeZone = IST }
        val dateFmt = SimpleDateFormat("dd", Locale.ENGLISH).apply { timeZone = IST }
        val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }
        val shortMonthFmt = SimpleDateFormat("MMM", Locale.ENGLISH).apply { timeZone = IST }

        val startCal = cal.clone() as Calendar
        val firstMonth = shortMonthFmt.format(startCal.time)
        var lastMonth = firstMonth
        var finalMonthYear = ""

        for (i in 0 until 7) {
            val dStr = dateFmt.format(cal.time)
            val dayStr = dayFmt.format(cal.time).uppercase()
            dates.add(dStr)
            days.add(dayStr)
            if (i == 6) {
                sunday = dStr
                lastMonth = shortMonthFmt.format(cal.time)
                finalMonthYear = monthFmt.format(cal.time).uppercase()
            }
            if (i < 6) {
                cal.add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        val rangeLabel = if (firstMonth.equals(lastMonth, ignoreCase = true)) {
            "${dates.first()} - ${dates.last()} $lastMonth ${cal.get(Calendar.YEAR)}"
        } else {
            "${dates.first()} $firstMonth - ${dates.last()} $lastMonth ${cal.get(Calendar.YEAR)}"
        }

        val title = "DAILY ATTENDANCE FOR THE MONTH OF $finalMonthYear"

        return AutoWeekInfo(
            monthYear = finalMonthYear,
            title = title,
            dateColumns = dates,
            dayNames = days,
            sundayDate = sunday,
            weekRangeLabel = rangeLabel
        )
    }

    /**
     * Automatically computes the current week (Monday to Sunday) as per Indian Time Zone (GMT+5:30)
     */
    fun getCurrentWeekInfo(): AutoWeekInfo {
        val cal = Calendar.getInstance(IST)
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        return getWeekInfoFromCalendar(cal)
    }

    /**
     * Parses the exact starting Monday date from an existing session
     */
    fun parseMondayFromSession(session: AttendanceSession): Calendar? {
        val baseFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }
        return try {
            val baseDate = baseFmt.parse(session.monthYear) ?: return null
            val cal = Calendar.getInstance(IST)
            cal.time = baseDate
            val firstDateNum = session.dateColumns.firstOrNull()?.toIntOrNull() ?: 1

            // 1. Check if firstDateNum in this monthYear is a Monday
            cal.set(Calendar.DAY_OF_MONTH, firstDateNum)
            if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY) {
                return cal
            }

            // 2. Check if firstDateNum belongs to previous month (crossover week e.g. 26..31 Oct in Nov)
            val prevCal = cal.clone() as Calendar
            prevCal.add(Calendar.MONTH, -1)
            prevCal.set(Calendar.DAY_OF_MONTH, firstDateNum)
            if (prevCal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY) {
                return prevCal
            }

            // 3. Check if firstDateNum belongs to next month
            val nextCal = cal.clone() as Calendar
            nextCal.add(Calendar.MONTH, 1)
            nextCal.set(Calendar.DAY_OF_MONTH, firstDateNum)
            if (nextCal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY) {
                return nextCal
            }

            cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            cal
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Gets the exact calendar week start timestamp for sorting sessions chronologically
     */
    fun getSessionCalendarTimestamp(session: AttendanceSession): Long {
        val cal = parseMondayFromSession(session)
        if (cal != null) {
            return cal.timeInMillis
        }
        return try {
            val baseFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }
            val baseDate = baseFmt.parse(session.monthYear) ?: return session.createdAt
            val c = Calendar.getInstance(IST).apply {
                time = baseDate
                val d = session.dateColumns.firstOrNull()?.toIntOrNull() ?: 1
                set(Calendar.DAY_OF_MONTH, d)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            c.timeInMillis
        } catch (_: Exception) {
            session.createdAt
        }
    }

    /**
     * Computes the Next Unique Week cycle that does NOT already exist in the sessions list
     */
    fun getNextUniqueWeekInfo(existingSessions: List<AttendanceSession>): AutoWeekInfo {
        val sorted = existingSessions.mapNotNull { sess ->
            parseMondayFromSession(sess)?.let { it to sess }
        }.sortedByDescending { it.first.timeInMillis }

        val candidateCal = if (sorted.isNotEmpty()) {
            val c = sorted.first().first.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, 7)
            c
        } else {
            val c = Calendar.getInstance(IST)
            c.firstDayOfWeek = Calendar.MONDAY
            c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            c.add(Calendar.DAY_OF_MONTH, 7)
            c
        }

        var attempts = 0
        while (attempts < 104) {
            val info = getWeekInfoFromCalendar(candidateCal)
            val alreadyExists = existingSessions.any { it.dateColumns == info.dateColumns && it.monthYear == info.monthYear }
            if (!alreadyExists) {
                return info
            }
            candidateCal.add(Calendar.DAY_OF_MONTH, 7)
            attempts++
        }
        return getWeekInfoFromCalendar(candidateCal)
    }

    /**
     * Computes the Previous Unique Week cycle that does NOT already exist in the sessions list
     */
    fun getPreviousUniqueWeekInfo(existingSessions: List<AttendanceSession>): AutoWeekInfo {
        val sorted = existingSessions.mapNotNull { sess ->
            parseMondayFromSession(sess)?.let { it to sess }
        }.sortedBy { it.first.timeInMillis }

        val candidateCal = if (sorted.isNotEmpty()) {
            val c = sorted.first().first.clone() as Calendar
            c.add(Calendar.DAY_OF_MONTH, -7)
            c
        } else {
            val c = Calendar.getInstance(IST)
            c.firstDayOfWeek = Calendar.MONDAY
            c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            c.add(Calendar.DAY_OF_MONTH, -7)
            c
        }

        var attempts = 0
        while (attempts < 104) {
            val info = getWeekInfoFromCalendar(candidateCal)
            val alreadyExists = existingSessions.any { it.dateColumns == info.dateColumns && it.monthYear == info.monthYear }
            if (!alreadyExists) {
                return info
            }
            candidateCal.add(Calendar.DAY_OF_MONTH, -7)
            attempts++
        }
        return getWeekInfoFromCalendar(candidateCal)
    }

    /**
     * Formats a session's week into a clear, human-readable range like "26 Oct - 01 Nov 2026"
     */
    fun formatSessionWeekRange(session: AttendanceSession): String {
        if (session.dateColumns.isEmpty()) return session.monthYear
        val firstDate = session.dateColumns.firstOrNull() ?: ""
        val lastDate = session.dateColumns.lastOrNull() ?: ""
        val mondayCal = parseMondayFromSession(session)
        if (mondayCal != null) {
            val shortMonthFmt = SimpleDateFormat("MMM", Locale.ENGLISH).apply { timeZone = IST }
            val firstMonth = shortMonthFmt.format(mondayCal.time)
            val sundayCal = mondayCal.clone() as Calendar
            sundayCal.add(Calendar.DAY_OF_MONTH, 6)
            val lastMonth = shortMonthFmt.format(sundayCal.time)
            val year = sundayCal.get(Calendar.YEAR)
            return if (firstMonth.equals(lastMonth, ignoreCase = true)) {
                "$firstDate - $lastDate $lastMonth $year"
            } else {
                "$firstDate $firstMonth - $lastDate $lastMonth $year"
            }
        }
        return "$firstDate - $lastDate (${session.monthYear})"
    }

    /**
     * Formats a session's week into slash date range e.g. ("26/10/2026", "01/11/2026") matching p2.pdf
     */
    fun formatSessionDateRangeSlash(session: AttendanceSession): Pair<String, String> {
        val mondayCal = parseMondayFromSession(session)
        val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH).apply { timeZone = IST }
        if (mondayCal != null) {
            val startStr = fmt.format(mondayCal.time)
            val sundayCal = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
            val endStr = fmt.format(sundayCal.time)
            return Pair(startStr, endStr)
        }
        val firstDate = session.dateColumns.firstOrNull() ?: "01"
        val lastDate = session.dateColumns.lastOrNull() ?: "07"
        return Pair("$firstDate/${session.monthYear}", "$lastDate/${session.monthYear}")
    }

    /**
     * Finds all weeks falling within a specified month index (0..11) and year (e.g. 2014..2035)
     */
    fun getWeeksForMonthAndYear(monthIndex: Int, year: Int): List<AutoWeekInfo> {
        val list = mutableListOf<AutoWeekInfo>()
        val cal = Calendar.getInstance(IST)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthIndex)
        cal.set(Calendar.DAY_OF_MONTH, 1)

        cal.firstDayOfWeek = Calendar.MONDAY
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }

        for (w in 0 until 6) {
            val weekInfo = getWeekInfoFromCalendar(cal)
            val hasDayInMonth = weekInfo.dateColumns.any { _ ->
                cal.get(Calendar.MONTH) == monthIndex && cal.get(Calendar.YEAR) == year
            }
            if (hasDayInMonth) {
                list.add(weekInfo)
            }
            cal.add(Calendar.DAY_OF_MONTH, 7)
            if (cal.get(Calendar.YEAR) > year || (cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) > monthIndex)) {
                break
            }
        }
        return list
    }

    /**
     * Derives day names for any date list given a month/year (e.g. "OCTOBER 2026" or "NOVEMBER 2026")
     */
    fun deriveDayNames(dates: List<String>, monthYear: String): List<String> {
        val list = mutableListOf<String>()
        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH).apply { timeZone = IST }
        val baseFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }

        var monthOffset = 0
        var prevDateNum = -1

        for (d in dates) {
            val num = d.trim().toIntOrNull()
            if (num != null) {
                if (prevDateNum != -1 && num < prevDateNum) {
                    monthOffset++
                }
                prevDateNum = num

                try {
                    val baseDate = baseFmt.parse(monthYear)
                    if (baseDate != null) {
                        val cal = Calendar.getInstance(IST)
                        cal.time = baseDate
                        cal.add(Calendar.MONTH, monthOffset)
                        cal.set(Calendar.DAY_OF_MONTH, num)
                        list.add(dayFmt.format(cal.time).uppercase())
                        continue
                    }
                } catch (_: Exception) {}
            }

            val fallback = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
            list.add(if (list.size < fallback.size) fallback[list.size] else "")
        }
        return list
    }

    /**
     * Converts ASCII digits 0-9 into Devanagari / Marathi digits ०-९
     */
    fun toMarathiDigits(input: String): String {
        val devanagariDigits = arrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')
        val sb = java.lang.StringBuilder()
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(devanagariDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Returns Marathi name for month index (0..11)
     */
    fun getMarathiMonthName(monthIndex: Int): String = when (monthIndex) {
        0 -> "जानेवारी"
        1 -> "फेब्रुवारी"
        2 -> "मार्च"
        3 -> "एप्रिल"
        4 -> "मे"
        5 -> "जून"
        6 -> "जुलै"
        7 -> "ऑगस्ट"
        8 -> "सप्टेंबर"
        9 -> "ऑक्टोबर"
        10 -> "नोव्हेंबर"
        11 -> "डिसेंबर"
        else -> ""
    }

    /**
     * Formats session date range in Marathi words where both dates contain their month e.g. "२६ ऑक्टोबर ते १ नोव्हेंबर"
     */
    fun formatSessionDateRangeMarathiWords(session: AttendanceSession): String {
        val mondayCal = parseMondayFromSession(session)
        if (mondayCal != null) {
            val startDay = mondayCal.get(Calendar.DAY_OF_MONTH)
            val startMonth = mondayCal.get(Calendar.MONTH)
            val sundayCal = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
            val endDay = sundayCal.get(Calendar.DAY_OF_MONTH)
            val endMonth = sundayCal.get(Calendar.MONTH)

            val startDayStr = toMarathiDigits(startDay.toString())
            val endDayStr = toMarathiDigits(endDay.toString())
            val startMonthStr = getMarathiMonthName(startMonth)
            val endMonthStr = getMarathiMonthName(endMonth)

            return "$startDayStr $startMonthStr ते $endDayStr $endMonthStr"
        }
        val firstDate = session.dateColumns.firstOrNull() ?: "२६"
        val lastDate = session.dateColumns.lastOrNull() ?: "०१"
        val mStr = session.monthYear.split(" ").firstOrNull() ?: ""
        val mIdx = MONTHS.indexOfFirst { it.equals(mStr, ignoreCase = true) }
        val mName = if (mIdx >= 0) getMarathiMonthName(mIdx) else ""
        return "${toMarathiDigits(firstDate)} $mName ते ${toMarathiDigits(lastDate)} $mName".trim()
    }

    /**
     * Formats session date range in Marathi slash dates e.g. ("२६/१०/२०२६", "०१/११/२०२६")
     */
    fun formatSessionDateRangeSlashMarathi(session: AttendanceSession): Pair<String, String> {
        val (startEn, endEn) = formatSessionDateRangeSlash(session)
        return Pair(toMarathiDigits(startEn), toMarathiDigits(endEn))
    }

    /**
     * Converts a numeric amount into Marathi words e.g. 23400 -> "तेवीस हजार चारशे रुपये"
     */
    fun convertAmountToMarathiWords(amount: Long): String {
        if (amount <= 0) return "शून्य रुपये"
        val units = arrayOf(
            "", "एक", "दोन", "तीन", "चार", "पाच", "सहा", "सात", "आठ", "नऊ", "दहा",
            "अकरा", "बारा", "तेरा", "चौदा", "पंधरा", "सोळा", "सतरा", "अठरा", "एकोणीस"
        )
        val tens = arrayOf(
            "", "", "वीस", "तीस", "चाळीस", "पन्नास", "साठ", "सत्तर", "ऐंशी", "नव्वद"
        )
        val numbers20to99 = mapOf(
            20 to "वीस", 21 to "एकवीस", 22 to "बावीस", 23 to "तेवीस", 24 to "चोवीस", 25 to "पंचवीस", 26 to "सव्वीस", 27 to "सत्तावीस", 28 to "अठ्ठावीस", 29 to "एकोणतीस",
            30 to "तीस", 31 to "एकतीस", 32 to "बत्तीस", 33 to "तेहतीस", 34 to "चौतीस", 35 to "पस्तीस", 36 to "छत्तीस", 37 to "सदतीस", 38 to "अडतीस", 39 to "एकेचाळीस",
            40 to "चाळीस", 41 to "एक्केचाळीस", 42 to "बेचाळीस", 43 to "त्रेचाळीस", 44 to "चव्वेचाळीस", 45 to "पंचेचाळीस", 46 to "शेचाळीस", 47 to "सत्तेचाळीस", 48 to "अठ्ठेचाळीस", 49 to "एकोणपन्नास",
            50 to "पन्नास", 51 to "एक्कावन्न", 52 to "बावन्न", 53 to "त्रेपन्न", 54 to "चौपन्न", 55 to "पंचावन्न", 56 to "छप्पन्न", 57 to "सत्तावन्न", 58 to "अठ्ठावन्न", 59 to "एकोणसाठ",
            60 to "साठ", 61 to "एकसष्ठ", 62 to "बासष्ठ", 63 to "त्रेसष्ठ", 64 to "चौसष्ठ", 65 to "पासष्ठ", 66 to "सहासष्ठ", 67 to "सदुसष्ठ", 68 to "अडुसष्ठ", 69 to "एकोणसत्तर",
            70 to "सत्तर", 71 to "एकाहत्तर", 72 to "बाहत्तर", 73 to "त्र्याहत्तर", 74 to "चौऱ्याहत्तर", 75 to "पंच्याहत्तर", 76 to "शहात्तर", 77 to "सत्याहत्तर", 78 to "अठ्ठ्याहत्तर", 79 to "एकोणऐंशी",
            80 to "ऐंशी", 81 to "एक्यांशी", 82 to "ब्यांशी", 83 to "त्र्यांशी", 84 to "चौऱ्यांशी", 85 to "पंच्यांशी", 86 to "शहांशी", 87 to "सत्यांशी", 88 to "अठ्ठ्यांशी", 89 to "एकोणनव्वद",
            90 to "नव्वद", 91 to "एक्याण्णव", 92 to "ब्याण्णव", 93 to "त्र्याण्णव", 94 to "चौऱ्याण्णव", 95 to "पंच्याण्णव", 96 to "शहाण्णव", 97 to "सत्त्याण्णव", 98 to "अठ्ठ्याण्णव", 99 to "नव्व्याण्णव"
        )

        fun twoDigits(n: Int): String {
            return when {
                n <= 0 -> ""
                n < 20 -> units[n]
                numbers20to99.containsKey(n) -> numbers20to99[n] ?: ""
                else -> tens[n / 10] + if (n % 10 != 0) " " + units[n % 10] else ""
            }
        }

        var rem = amount
        val parts = mutableListOf<String>()

        val lakh = rem / 100000
        if (lakh > 0) {
            parts.add("${twoDigits(lakh.toInt())} लाख")
            rem %= 100000
        }

        val thousand = rem / 1000
        if (thousand > 0) {
            parts.add("${twoDigits(thousand.toInt())} हजार")
            rem %= 1000
        }

        val hundred = rem / 100
        if (hundred > 0) {
            parts.add("${twoDigits(hundred.toInt())}शे")
            rem %= 100
        }

        if (rem > 0) {
            parts.add(twoDigits(rem.toInt()))
        }

        return parts.joinToString(" ") + " रुपये"
    }

    /**
     * Resolves the calendar date in IST for a given [dateStr] column inside [session].
     */
    fun resolveSessionDateCalendar(session: AttendanceSession, dateStr: String): Calendar? {
        val mondayCal = parseMondayFromSession(session)
        val idx = session.dateColumns.indexOf(dateStr)
        if (mondayCal != null && idx >= 0) {
            return (mondayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, idx)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        return null
    }

    /**
     * Returns true if [dateStr] inside [session] falls strictly after today's IST date.
     */
    fun isSessionDateInFuture(
        session: AttendanceSession,
        dateStr: String,
        todayIst: Calendar = Calendar.getInstance(IST)
    ): Boolean {
        val targetCal = resolveSessionDateCalendar(session, dateStr) ?: return false
        val targetYear = targetCal.get(Calendar.YEAR)
        val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)
        val todayYear = todayIst.get(Calendar.YEAR)
        val todayDay = todayIst.get(Calendar.DAY_OF_YEAR)
        return targetYear > todayYear || (targetYear == todayYear && targetDay > todayDay)
    }

    /**
     * If today's IST date belongs to [session], returns that column's date string; otherwise null.
     */
    fun getTodayDateStringInSession(
        session: AttendanceSession,
        todayIst: Calendar = Calendar.getInstance(IST)
    ): String? {
        val todayYear = todayIst.get(Calendar.YEAR)
        val todayDay = todayIst.get(Calendar.DAY_OF_YEAR)
        for (d in session.dateColumns) {
            val cal = resolveSessionDateCalendar(session, d) ?: continue
            if (cal.get(Calendar.YEAR) == todayYear && cal.get(Calendar.DAY_OF_YEAR) == todayDay) {
                return d
            }
        }
        return null
    }
}
