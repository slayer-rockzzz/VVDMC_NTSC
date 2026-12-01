package com.uom.vvdmc.ntsc.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min

data class HelpdeskMessage(
    val id: String = "",
    val senderRole: String = "EMPLOYEE", // "ADMIN" or "EMPLOYEE"
    val senderId: Long = 0L,             // 0L for Admin, employee.id for Employees
    val senderName: String = "",
    val text: String = "",
    val topic: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class HelpdeskThread(
    val threadId: String = "",
    val threadType: String = HelpdeskConfig.TYPE_ADMIN_STAFF, // "ADMIN_STAFF" or "PEER"
    val participantIds: List<Long> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantDesignations: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderRole: String = "",
    val lastSenderId: Long = 0L,
    val lastTopic: String = "",
    val lastTimestamp: Long = 0L,
    val unreadCounts: Map<String, Int> = emptyMap()
) {
    fun unreadFor(userId: Long): Int = unreadCounts[userId.toString()] ?: 0

    fun primaryEmployeeId(): Long {
        return participantIds.firstOrNull { it != HelpdeskConfig.ADMIN_USER_ID }
            ?: threadId.toLongOrNull()
            ?: 0L
    }
}

object HelpdeskConfig {
    const val ADMIN_USER_ID = 0L
    const val ROLE_ADMIN = "ADMIN"
    const val ROLE_EMPLOYEE = "EMPLOYEE"
    const val TYPE_ADMIN_STAFF = "ADMIN_STAFF"
    const val TYPE_PEER = "PEER"

    const val MAX_MESSAGE_LENGTH = 500
    const val DEFAULT_PAGE_LIMIT = 40L

    // Firebase Free Tier (Spark Plan) safety bounds:
    // 20,000 writes/day & 50,000 reads/day total.
    // Keep daily org chat pool default at 140 msgs/day (20/user for 7 users => ~420 writes/day = ~2.1% of Spark limit).
    const val DEFAULT_ORG_DAILY_POOL = 140
    const val MIN_ORG_DAILY_POOL = 35
    const val MAX_ORG_DAILY_POOL = 700
    const val MIN_PER_USER_LIMIT = 3

    val PRESET_ORG_POOLS = listOf(70, 105, 140, 210, 350)
    val TOPICS = listOf("General", "Attendance", "Salary / Payment", "Leave / Duty")

    fun adminThreadId(employeeId: Long): String = employeeId.toString()

    fun peerThreadId(empIdA: Long, empIdB: Long): String {
        val low = min(empIdA, empIdB)
        val high = max(empIdA, empIdB)
        return "peer_${low}_$high"
    }

    fun calculatePerUserDailyLimit(orgDailyPool: Int, totalUsersCount: Int): Int {
        val safePool = orgDailyPool.coerceIn(MIN_ORG_DAILY_POOL, MAX_ORG_DAILY_POOL)
        val safeUsers = totalUsersCount.coerceAtLeast(1)
        return (safePool / safeUsers).coerceAtLeast(MIN_PER_USER_LIMIT)
    }

    fun getIstDateKey(timeMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        sdf.timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        return sdf.format(Date(timeMillis))
    }
}
