package com.uom.vvdmc.ntsc.data.model

data class AttendanceSession(
    val id: Long = 0,
    val title: String = "DAILY ATTENDANCE FOR THE MONTH OF OCTOBER 2026",
    val monthYear: String = "OCTOBER 2026",
    val dateColumns: List<String> = listOf("26", "27", "28", "29", "30", "31", "01"),
    val dayNames: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
    val sundayDate: String = "01",
    val holidayDates: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val isPaid: Boolean = false,
    val paidDate: String = "",
    val isLocked: Boolean? = null,
    val dailyPayRate: Double? = null
) {
    val isAttendanceLocked: Boolean
        get() = isLocked ?: isPaid

    fun effectiveRateFor(employee: Employee): Double {
        return dailyPayRate?.takeIf { it > 0.0 } ?: employee.perDayRate
    }
}

data class StaffAttendanceEntry(
    val employee: Employee,
    var daysAttended: Int = 0,
    var dailyStatus: Map<String, String> = emptyMap() // date -> "P", "A"
) {
    companion object {
        // Note: Firestore forbids field names that both start and end with "__"
        const val APPEAL_NOTE_KEY = "appeal_note"
        const val APPEAL_RESOLVED_KEY = "appeal_resolved"
    }
}

data class PaymentAppealItem(
    val session: AttendanceSession,
    val entry: StaffAttendanceEntry,
    val appealNote: String
)
