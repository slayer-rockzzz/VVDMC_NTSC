package com.uom.vvdmc.ntsc.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.uom.vvdmc.ntsc.BuildConfig
import com.uom.vvdmc.ntsc.data.model.LogCategory

enum class AppThemeMode {
    SYSTEM, DARK, LIGHT
}

enum class UserRoleType {
    NONE, ADMIN, EMPLOYEE
}

object AppSettingsManager {
    private const val PREFS_NAME = "ntsc_app_settings"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_USER_ROLE = "user_role"
    private const val KEY_EMPLOYEE_ID = "employee_id"
    private const val KEY_REMINDER_ENABLED = "reminder_enabled"
    private const val KEY_REMINDER_HOUR = "reminder_hour"
    private const val KEY_REMINDER_MINUTE = "reminder_minute"
    private const val KEY_SEEN_ADMIN_REVOKE_TOKEN = "seen_admin_revoke_token"
    private const val KEY_SEEN_EMP_REVOKE_TOKEN = "seen_emp_revoke_token"

    var currentThemeMode by mutableStateOf(AppThemeMode.SYSTEM)
        private set

    var currentUserRole by mutableStateOf(UserRoleType.NONE)
        private set

    var currentEmployeeId by mutableStateOf<Long?>(null)
        private set

    var isReminderEnabled by mutableStateOf(false)
        private set

    var reminderHour by mutableStateOf(9)
        private set

    var reminderMinute by mutableStateOf(0)
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val themeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
        currentThemeMode = try { AppThemeMode.valueOf(themeName) } catch (_: Exception) { AppThemeMode.SYSTEM }

        val roleName = prefs.getString(KEY_USER_ROLE, UserRoleType.NONE.name) ?: UserRoleType.NONE.name
        val parsedRole = try { UserRoleType.valueOf(roleName) } catch (_: Exception) { UserRoleType.NONE }
        val allowedRole = when {
            BuildConfig.IS_ADMIN_APP && parsedRole == UserRoleType.ADMIN -> UserRoleType.ADMIN
            !BuildConfig.IS_ADMIN_APP && parsedRole == UserRoleType.EMPLOYEE -> UserRoleType.EMPLOYEE
            else -> UserRoleType.NONE
        }
        currentUserRole = allowedRole

        val empId = prefs.getLong(KEY_EMPLOYEE_ID, -1L)
        currentEmployeeId = if (allowedRole == UserRoleType.EMPLOYEE && empId != -1L) empId else null

        if (parsedRole != allowedRole) {
            prefs.edit()
                .putString(KEY_USER_ROLE, UserRoleType.NONE.name)
                .putLong(KEY_EMPLOYEE_ID, -1L)
                .remove(KEY_SEEN_ADMIN_REVOKE_TOKEN)
                .remove(KEY_SEEN_EMP_REVOKE_TOKEN)
                .apply()
        }

        isReminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 9)
        reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 0)
    }

    fun setThemeMode(context: Context, mode: AppThemeMode) {
        val prev = currentThemeMode
        currentThemeMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.name)
            .apply()
        if (prev != mode) {
            ActivityLogger.log(
                context = context,
                category = LogCategory.SETTINGS_EXPORT,
                action = "Theme Mode Changed",
                details = "Theme switched: ${prev.name} -> ${mode.name}"
            )
        }
    }

    fun setUserRole(
        context: Context,
        role: UserRoleType,
        employeeId: Long? = null,
        seenRevokeToken: String = ""
    ) {
        val guardedRole = when {
            role == UserRoleType.ADMIN && !BuildConfig.IS_ADMIN_APP -> UserRoleType.NONE
            role == UserRoleType.EMPLOYEE && BuildConfig.IS_ADMIN_APP -> UserRoleType.NONE
            else -> role
        }
        val guardedEmpId = if (guardedRole == UserRoleType.EMPLOYEE) employeeId else null
        currentUserRole = guardedRole
        currentEmployeeId = guardedEmpId
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USER_ROLE, guardedRole.name)
            .putLong(KEY_EMPLOYEE_ID, guardedEmpId ?: -1L)
            .apply {
                when (guardedRole) {
                    UserRoleType.ADMIN -> putString(KEY_SEEN_ADMIN_REVOKE_TOKEN, seenRevokeToken)
                    UserRoleType.EMPLOYEE -> putString(KEY_SEEN_EMP_REVOKE_TOKEN, seenRevokeToken)
                    UserRoleType.NONE -> {
                        remove(KEY_SEEN_ADMIN_REVOKE_TOKEN)
                        remove(KEY_SEEN_EMP_REVOKE_TOKEN)
                    }
                }
            }
            .apply()
    }

    fun getSeenAdminRevokeToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SEEN_ADMIN_REVOKE_TOKEN, null)
    }

    fun setSeenAdminRevokeToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEEN_ADMIN_REVOKE_TOKEN, token)
            .apply()
    }

    fun getSeenEmployeeRevokeToken(context: Context): String? {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SEEN_EMP_REVOKE_TOKEN, null)
    }

    fun setSeenEmployeeRevokeToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SEEN_EMP_REVOKE_TOKEN, token)
            .apply()
    }

    fun logout(context: Context) {
        currentUserRole = UserRoleType.NONE
        currentEmployeeId = null
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USER_ROLE, UserRoleType.NONE.name)
            .putLong(KEY_EMPLOYEE_ID, -1L)
            .remove(KEY_SEEN_ADMIN_REVOKE_TOKEN)
            .remove(KEY_SEEN_EMP_REVOKE_TOKEN)
            .apply()
    }

    fun setReminderSettings(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        isReminderEnabled = enabled
        reminderHour = hour
        reminderMinute = minute
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REMINDER_ENABLED, enabled)
            .putInt(KEY_REMINDER_HOUR, hour)
            .putInt(KEY_REMINDER_MINUTE, minute)
            .apply()

        if (enabled) {
            AttendanceReminderHelper.scheduleReminder(context, hour, minute)
        } else {
            AttendanceReminderHelper.cancelReminder(context)
        }
        val timeFormatted = String.format(java.util.Locale.ENGLISH, "%02d:%02d", hour, minute)
        ActivityLogger.log(
            context = context,
            category = LogCategory.SETTINGS_EXPORT,
            action = if (enabled) "Attendance Reminder Enabled" else "Attendance Reminder Disabled",
            details = if (enabled) "Daily reminder scheduled for $timeFormatted" else "Daily reminder turned off"
        )
    }
}
