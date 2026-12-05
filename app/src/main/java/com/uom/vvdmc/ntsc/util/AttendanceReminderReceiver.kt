package com.uom.vvdmc.ntsc.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.uom.vvdmc.ntsc.BuildConfig
import com.uom.vvdmc.ntsc.MainActivity
import com.uom.vvdmc.ntsc.R
import com.uom.vvdmc.ntsc.data.db.StaffDatabase
import java.util.Calendar

class AttendanceReminderReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "attendance_reminder_channel"
        const val CHANNEL_PAYMENTS_ID = "payment_updates_channel"
        const val CHANNEL_HELPDESK_ID = "helpdesk_chat_channel"
        const val NOTIFICATION_ID = 1001
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("ntsc_app_settings", Context.MODE_PRIVATE)
        val roleStr = prefs.getString("user_role", UserRoleType.NONE.name) ?: UserRoleType.NONE.name
        val employeeId = prefs.getLong("employee_id", -1L)

        if (shouldShowDailyReminder(context, roleStr, employeeId)) {
            showNotification(context)
        }

        if (prefs.getBoolean("reminder_enabled", false)) {
            val hour = prefs.getInt("reminder_hour", 9)
            val minute = prefs.getInt("reminder_minute", 0)
            AttendanceReminderHelper.scheduleReminder(context, hour, minute, forceNextDay = true)
        }
    }

    private fun shouldShowDailyReminder(context: Context, roleStr: String, employeeId: Long): Boolean {
        // Only remind signed-in employees in the Employee app (skip logged out or Admin app)
        if (BuildConfig.IS_ADMIN_APP) return false
        if (roleStr != UserRoleType.EMPLOYEE.name || employeeId <= 0L) return false

        val nowIst = Calendar.getInstance(IndianTimeHelper.IST)
        if (nowIst.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) return false

        var db: StaffDatabase? = null
        return try {
            db = StaffDatabase(context)
            val sessions = db.getAllSessions()
            val todaySession = sessions.firstOrNull {
                IndianTimeHelper.getTodayDateStringInSession(it, nowIst) != null
            } ?: return true

            val todayStr = IndianTimeHelper.getTodayDateStringInSession(todaySession, nowIst) ?: return true
            if (todaySession.isPaid) return false
            if (todayStr == todaySession.sundayDate || todaySession.holidayDates.contains(todayStr)) return false

            val entries = db.getStaffAttendanceForSession(todaySession.id)
            val empEntry = entries.firstOrNull { it.employee.id == employeeId } ?: return true
            val currentStatus = empEntry.dailyStatus[todayStr]?.split(":")?.firstOrNull() ?: ""
            // Skip notification if attendance for today is already marked (P/A)
            currentStatus.isBlank()
        } catch (_: Exception) {
            true
        } finally {
            try {
                db?.close()
            } catch (_: Exception) {}
        }
    }

    private fun ensureChannel(
        notificationManager: NotificationManager,
        channelId: String,
        channelName: String,
        channelDesc: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = channelDesc
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun showNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(
            notificationManager,
            CHANNEL_ID,
            "Daily Attendance Reminders",
            "Daily notifications to remind employees to mark duty attendance"
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_duty)
            .setContentTitle("Duty Attendance Reminder")
            .setContentText("It's time to mark your duty attendance for today! Tap to update.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun sendPaymentNotification(context: Context, sessionTitle: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(
            notificationManager,
            CHANNEL_PAYMENTS_ID,
            "Payment & Appeal Updates",
            "Notifications when weekly remuneration is marked Paid or payment appeals are raised"
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            102,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PAYMENTS_ID)
            .setSmallIcon(R.drawable.ic_notification_duty)
            .setContentTitle("Weekly Payment Released")
            .setContentText("Admin has marked $sessionTitle as PAID! Tap to check salary tracker.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(1002, notification)
    }

    fun sendAppealNotification(context: Context, employeeName: String, sessionTitle: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(
            notificationManager,
            CHANNEL_PAYMENTS_ID,
            "Payment & Appeal Updates",
            "Notifications when weekly remuneration is marked Paid or payment appeals are raised"
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            103,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PAYMENTS_ID)
            .setSmallIcon(R.drawable.ic_notification_duty)
            .setContentTitle("Appeal: Payment Not Received")
            .setContentText("$employeeName raised a payment appeal for $sessionTitle. Tap to review.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(1003, notification)
    }

    fun sendHelpdeskNotification(
        context: Context,
        senderName: String,
        messagePreview: String,
        threadId: String,
        isToAdmin: Boolean
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(
            notificationManager,
            CHANNEL_HELPDESK_ID,
            "Work Helpdesk Messages",
            "Notifications for in-app work helpdesk and staff chat messages"
        )

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val notifId = 2000 + (kotlin.math.abs(threadId.hashCode()) % 900)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isToAdmin) "Helpdesk • $senderName" else "Chat • $senderName"
        val notification = NotificationCompat.Builder(context, CHANNEL_HELPDESK_ID)
            .setSmallIcon(R.drawable.ic_notification_duty)
            .setContentTitle(title)
            .setContentText(messagePreview.take(120))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(notifId, notification)
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val shouldReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)
        if (shouldReschedule) {
            val prefs = context.getSharedPreferences("ntsc_app_settings", Context.MODE_PRIVATE)
            if (prefs.getBoolean("reminder_enabled", false)) {
                val hour = prefs.getInt("reminder_hour", 9)
                val minute = prefs.getInt("reminder_minute", 0)
                AttendanceReminderHelper.scheduleReminder(context, hour, minute)
            }
        }
    }
}
