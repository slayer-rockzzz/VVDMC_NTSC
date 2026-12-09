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

    fun extractYearFromMonthYear(monthYear: String): Int? {
        return Regex("""\b(\d{4})\b""").find(monthYear.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    fun getSessionYear(session: AttendanceSession): Int {
        extractYearFromMonthYear(session.monthYear)?.let { return it }
        val monday = parseMondayFromSession(session)
        if (monday != null) {
            return (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }.get(Calendar.YEAR)
        }
        return Calendar.getInstance(IST).get(Calendar.YEAR)
    }

    fun getAvailableYears(sessions: List<AttendanceSession>): List<String> {
        return sessions.map { getSessionYear(it) }.distinct().sortedDescending().map { it.toString() }
    }

    sealed class SessionTimelineItem {
        data class Existing(
            val session: AttendanceSession,
            val mondayKey: String,
            val year: Int
        ) : SessionTimelineItem()

        data class MissingGap(
            val weekInfo: AutoWeekInfo,
            val mondayKey: String,
            val year: Int,
            val suggestedDailyPayRate: Double?
        ) : SessionTimelineItem()
    }

    /**
     * Parses the exact starting Monday date from an existing session (normalized to 00:00:00 IST)
     */
    fun parseMondayFromSession(session: AttendanceSession): Calendar? {
        val baseFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }
        return try {
            val baseDate = baseFmt.parse(session.monthYear) ?: return null
            val firstDateNum = session.dateColumns.firstOrNull()?.trim()?.toIntOrNull() ?: 1

            fun makeCal(monthOffset: Int): Calendar? {
                val c = Calendar.getInstance(IST).apply {
                    time = baseDate
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MONTH, monthOffset)
                    set(Calendar.DAY_OF_MONTH, firstDateNum)
                }
                return if (c.get(Calendar.DAY_OF_MONTH) == firstDateNum) c else null
            }

            // Prefer exact Monday match; for cross-month weeks check baseMonth-1 first when dates wrap around
            val hasRollover = hasMonthRollover(session.dateColumns)
            val offsetsToTry = if (hasRollover) listOf(-1, 0, 1) else listOf(0, -1, 1)

            for (offset in offsetsToTry) {
                val cand = makeCal(offset) ?: continue
                if (cand.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY) {
                    return cand
                }
            }

            // Fallback: align to Monday of base month
            val cal = Calendar.getInstance(IST).apply {
                time = baseDate
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_MONTH, firstDateNum)
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            }
            cal
        } catch (_: Exception) {
            null
        }
    }

    private fun hasMonthRollover(dates: List<String>): Boolean {
        var prev = -1
        for (d in dates) {
            val num = d.trim().toIntOrNull() ?: continue
            if (prev != -1 && num < prev) return true
            prev = num
        }
        return false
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
     * Finds all weeks touching a specified month index (0..11) and year (e.g. 2014..2035)
     */
    fun getWeeksForMonthAndYear(monthIndex: Int, year: Int): List<AutoWeekInfo> {
        val list = mutableListOf<AutoWeekInfo>()
        val cal = Calendar.getInstance(IST).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthIndex)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            firstDayOfWeek = Calendar.MONDAY
        }
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }

        for (w in 0 until 6) {
            val dayCheck = cal.clone() as Calendar
            var hasDayInMonth = false
            for (d in 0 until 7) {
                if (dayCheck.get(Calendar.MONTH) == monthIndex && dayCheck.get(Calendar.YEAR) == year) {
                    hasDayInMonth = true
                    break
                }
                dayCheck.add(Calendar.DAY_OF_MONTH, 1)
            }
            if (hasDayInMonth) {
                list.add(getWeekInfoFromCalendar(cal))
            }
            cal.add(Calendar.DAY_OF_MONTH, 7)
            if (cal.get(Calendar.YEAR) > year || (cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) > monthIndex)) {
                break
            }
        }
        return list
    }

    /**
     * Derives day names for any date list given a month/year (e.g. "JANUARY 2025" or "OCTOBER 2026").
     * Correctly handles cross-month/cross-year weeks whether [monthYear] represents the end month
     * (standard format like "JANUARY 2025" for 30 Dec - 05 Jan) or the start month.
     */
    fun deriveDayNames(dates: List<String>, monthYear: String): List<String> {
        if (dates.isEmpty()) return emptyList()
        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH).apply { timeZone = IST }
        val baseFmt = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply { timeZone = IST }
        val baseDate = try {
            baseFmt.parse(monthYear.trim())
        } catch (_: Exception) {
            null
        }

        fun resolveWithStartOffset(startMonthOffset: Int): Pair<List<String>, Int>? {
            if (baseDate == null) return null
            var monthOffset = startMonthOffset
            var prevDateNum = -1
            var prevCal: Calendar? = null
            val result = mutableListOf<String>()
            var consecutiveValid = true

            for (d in dates) {
                val num = d.trim().toIntOrNull() ?: return null
                if (prevDateNum != -1 && num < prevDateNum) {
                    monthOffset++
                }
                prevDateNum = num

                val cal = Calendar.getInstance(IST).apply {
                    time = baseDate
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MONTH, monthOffset)
                    set(Calendar.DAY_OF_MONTH, num)
                }
                if (cal.get(Calendar.DAY_OF_MONTH) != num) {
                    consecutiveValid = false
                }
                val expectedPrev = prevCal
                if (expectedPrev != null) {
                    val nextDay = (expectedPrev.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
                    if (nextDay.get(Calendar.YEAR) != cal.get(Calendar.YEAR) ||
                        nextDay.get(Calendar.DAY_OF_YEAR) != cal.get(Calendar.DAY_OF_YEAR)
                    ) {
                        consecutiveValid = false
                    }
                }
                prevCal = cal
                result.add(dayFmt.format(cal.time).uppercase())
            }

            if (!consecutiveValid) return null
            var score = 0
            if (result.size == 7 && result.first() == "MON" && result.last() == "SUN") score += 10
            if (result.lastOrNull() == "SUN") score += 2
            if (startMonthOffset == -1) score += 1
            return result to score
        }

        if (baseDate != null) {
            val rollover = hasMonthRollover(dates)
            val candidates = if (rollover) listOf(-1, 0) else listOf(0)
            val best = candidates.mapNotNull { resolveWithStartOffset(it) }
                .maxByOrNull { it.second }
            if (best != null) {
                return best.first
            }
        }

        val fallback = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
        return dates.indices.map { idx -> fallback.getOrElse(idx) { "" } }
    }

    /**
     * Repairs stale or misaligned dayNames (for example from legacy cross-year weeks where two SUNs appeared).
     * Returns Pair(repairedDayNames, wasRepaired).
     */
    fun repairSessionDayNames(
        dates: List<String>,
        storedDayNames: List<String>,
        monthYear: String,
        sundayDate: String
    ): Pair<List<String>, Boolean> {
        if (dates.isEmpty()) return storedDayNames to false
        val derived = deriveDayNames(dates, monthYear)
        if (storedDayNames.size != dates.size || storedDayNames.isEmpty()) {
            return derived to true
        }
        val sunCount = storedDayNames.count { it.equals("SUN", ignoreCase = true) }
        val sundayIdx = dates.indexOf(sundayDate)
        val storedSundayMatches = sundayIdx == -1 || storedDayNames.getOrNull(sundayIdx).equals("SUN", ignoreCase = true)
        val derivedMatchesMonToSun = derived.size == 7 && derived.first() == "MON" && derived.last() == "SUN"

        if (sunCount != 1 || !storedSundayMatches || (derivedMatchesMonToSun && storedDayNames != derived)) {
            return derived to true
        }
        return storedDayNames to false
    }

    /**
     * Builds a chronological (newest-first) timeline of saved weeks, inserting [SessionTimelineItem.MissingGap]
     * entries wherever calendar weeks are missing between saved records.
     */
    fun buildSessionTimelineWithGaps(sessions: List<AttendanceSession>): List<SessionTimelineItem> {
        if (sessions.isEmpty()) return emptyList()

        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = IST }
        val parsedEntries = sessions.map { sess ->
            val monday = parseMondayFromSession(sess)
            val key = if (monday != null) keyFmt.format(monday.time) else "id_${sess.id}"
            val year = monday?.let {
                (it.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }.get(Calendar.YEAR)
            }
                ?: Regex("""(\d{4})""").find(sess.monthYear)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: Calendar.getInstance(IST).get(Calendar.YEAR)
            Triple(sess, monday, key to year)
        }.sortedWith(
            compareByDescending<Triple<AttendanceSession, Calendar?, Pair<String, Int>>> { (sess, mon, _) ->
                mon?.timeInMillis ?: getSessionCalendarTimestamp(sess)
            }.thenByDescending { it.first.id }
        )

        val existingMondayKeys = parsedEntries.mapNotNull { (_, mon, keyYear) ->
            if (mon != null) keyYear.first else null
        }.toSet()

        val timeline = mutableListOf<SessionTimelineItem>()
        val maxGapWeeksToExpand = 156 // Up to 3 years safety cap

        for (idx in parsedEntries.indices) {
            val (sess, mondayCal, keyYear) = parsedEntries[idx]
            val (mondayKey, year) = keyYear
            timeline.add(
                SessionTimelineItem.Existing(
                    session = sess,
                    mondayKey = mondayKey,
                    year = year
                )
            )

            // Look ahead to next (older) saved session and insert any missing Mondays between them
            if (idx + 1 < parsedEntries.size && mondayCal != null) {
                val (olderSess, olderMondayCal, _) = parsedEntries[idx + 1]
                if (olderMondayCal != null && olderMondayCal.timeInMillis < mondayCal.timeInMillis) {
                    val cursor = (mondayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -7) }
                    var safety = 0
                    val suggestedRate = olderSess.dailyPayRate ?: sess.dailyPayRate
                    while (cursor.timeInMillis > olderMondayCal.timeInMillis && safety < maxGapWeeksToExpand) {
                        val gapKey = keyFmt.format(cursor.time)
                        if (gapKey !in existingMondayKeys) {
                            val gapInfo = getWeekInfoFromCalendar(cursor)
                            val sundayYear = (cursor.clone() as Calendar).apply {
                                add(Calendar.DAY_OF_MONTH, 6)
                            }.get(Calendar.YEAR)
                            timeline.add(
                                SessionTimelineItem.MissingGap(
                                    weekInfo = gapInfo,
                                    mondayKey = gapKey,
                                    year = sundayYear,
                                    suggestedDailyPayRate = suggestedRate
                                )
                            )
                        }
                        cursor.add(Calendar.DAY_OF_MONTH, -7)
                        safety++
                    }
                }
            }
        }
        return timeline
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
