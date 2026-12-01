package com.uom.vvdmc.ntsc.data.model

import org.json.JSONObject
import java.util.UUID

enum class LogCategory(val label: String, val fileName: String) {
    ATTENDANCE("Attendance", "attendance_logs.jsonl"),
    STAFF("Staff", "staff_logs.jsonl"),
    SESSION("Sessions & Bills", "session_logs.jsonl"),
    APPEAL_HELPDESK("Appeals & Chat", "appeals_helpdesk_logs.jsonl"),
    AUTH_SECURITY("Security & Login", "security_logs.jsonl"),
    SETTINGS_EXPORT("Exports & Settings", "settings_export_logs.jsonl");

    companion object {
        fun fromName(raw: String?): LogCategory {
            if (raw.isNullOrBlank()) return ATTENDANCE
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ATTENDANCE
        }
    }
}

object LogActorRole {
    const val ADMIN = "ADMIN"
    const val EMPLOYEE = "EMPLOYEE"
    const val SYSTEM = "SYSTEM"
}

data class ActivityLog(
    val id: Long = 0L,
    val uid: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val category: LogCategory = LogCategory.ATTENDANCE,
    val actorRole: String = LogActorRole.ADMIN,
    val actorId: Long = -1L,
    val actorName: String = "Admin",
    val targetEmployeeId: Long? = null,
    val targetEmployeeName: String = "",
    val sessionId: Long? = null,
    val sessionLabel: String = "",
    val action: String = "",
    val details: String = "",
    val deviceInfo: String = ""
) {
    fun relatesToEmployee(empId: Long): Boolean {
        return actorId == empId || targetEmployeeId == empId
    }

    fun toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("uid", uid)
            put("timestamp", timestamp)
            put("category", category.name)
            put("actorRole", actorRole)
            put("actorId", actorId)
            put("actorName", actorName)
            put("targetEmployeeId", targetEmployeeId ?: -1L)
            put("targetEmployeeName", targetEmployeeName)
            put("sessionId", sessionId ?: -1L)
            put("sessionLabel", sessionLabel)
            put("action", action)
            put("details", details)
            put("deviceInfo", deviceInfo)
        }
    }

    fun toJsonLine(): String = toJsonObject().toString()

    companion object {
        fun fromJsonObject(obj: JSONObject): ActivityLog? {
            return try {
                val uid = obj.optString("uid", "").ifBlank { return null }
                val targetEmpRaw = obj.optLong("targetEmployeeId", -1L)
                val sessRaw = obj.optLong("sessionId", -1L)
                ActivityLog(
                    id = obj.optLong("id", 0L),
                    uid = uid,
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    category = LogCategory.fromName(obj.optString("category")),
                    actorRole = obj.optString("actorRole", LogActorRole.SYSTEM),
                    actorId = obj.optLong("actorId", -1L),
                    actorName = obj.optString("actorName", ""),
                    targetEmployeeId = if (targetEmpRaw > 0L) targetEmpRaw else null,
                    targetEmployeeName = obj.optString("targetEmployeeName", ""),
                    sessionId = if (sessRaw > 0L) sessRaw else null,
                    sessionLabel = obj.optString("sessionLabel", ""),
                    action = obj.optString("action", ""),
                    details = obj.optString("details", ""),
                    deviceInfo = obj.optString("deviceInfo", "")
                )
            } catch (_: Exception) {
                null
            }
        }

        fun fromJsonLine(line: String): ActivityLog? {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return null
            return try {
                fromJsonObject(JSONObject(trimmed))
            } catch (_: Exception) {
                null
            }
        }
    }
}
