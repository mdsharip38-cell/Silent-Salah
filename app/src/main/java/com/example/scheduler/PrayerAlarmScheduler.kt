package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.prefs.SettingsRepository
import com.example.domain.prayer.PrayerTimeCalculator

object PrayerAlarmScheduler {

    const val ACTION_SILENCE_START = "com.example.ACTION_PRAYER_SILENCE_START"
    const val ACTION_SILENCE_END = "com.example.ACTION_PRAYER_SILENCE_END"
    const val ACTION_TEST_RESTORE = "com.example.ACTION_PRAYER_TEST_RESTORE"

    const val EXTRA_PRAYER_ID = "extra_prayer_id"
    const val EXTRA_SILENT_END_MILLIS = "extra_silent_end_millis"

    private const val REQ_SILENCE_START = 4001
    private const val REQ_SILENCE_END = 4002
    private const val REQ_TEST_RESTORE = 4003

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun rescheduleAll(context: Context, settingsRepo: SettingsRepository) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAlarm(context, alarmManager, REQ_SILENCE_START, ACTION_SILENCE_START)
        cancelAlarm(context, alarmManager, REQ_SILENCE_END, ACTION_SILENCE_END)

        val settings = settingsRepo.getSettingsSnapshot()
        if (!settings.autoSilenceMasterEnabled) {
            return
        }

        val now = System.currentTimeMillis()
        val schedules = PrayerTimeCalculator.buildUpcomingSchedules(now, settings)
            .filter { it.rule.enabled }

        // Check if we are currently inside an active silent window
        val activeSlot = schedules.firstOrNull { now in it.silentStartMillis until it.silentEndMillis }
        if (activeSlot != null) {
            // Ensure end alarm is scheduled
            val endIntent = Intent(context, PrayerSilenceReceiver::class.java).apply {
                action = ACTION_SILENCE_END
                putExtra(EXTRA_PRAYER_ID, activeSlot.prayerType.id)
            }
            scheduleExactOrFallback(
                context,
                alarmManager,
                activeSlot.silentEndMillis,
                REQ_SILENCE_END,
                endIntent
            )
        }

        // Schedule next upcoming silence start
        val nextSlot = schedules.firstOrNull { it.silentStartMillis > now }
        if (nextSlot != null) {
            val startIntent = Intent(context, PrayerSilenceReceiver::class.java).apply {
                action = ACTION_SILENCE_START
                putExtra(EXTRA_PRAYER_ID, nextSlot.prayerType.id)
                putExtra(EXTRA_SILENT_END_MILLIS, nextSlot.silentEndMillis)
            }
            scheduleExactOrFallback(
                context,
                alarmManager,
                nextSlot.silentStartMillis,
                REQ_SILENCE_START,
                startIntent
            )
        }
    }

    fun scheduleSilenceEnd(context: Context, prayerId: String, silentEndMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val endIntent = Intent(context, PrayerSilenceReceiver::class.java).apply {
            action = ACTION_SILENCE_END
            putExtra(EXTRA_PRAYER_ID, prayerId)
        }
        scheduleExactOrFallback(context, alarmManager, silentEndMillis, REQ_SILENCE_END, endIntent)
    }

    fun scheduleTestRestore(context: Context, delaySeconds: Int): Long {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        val intent = Intent(context, PrayerSilenceReceiver::class.java).apply {
            action = ACTION_TEST_RESTORE
        }
        scheduleExactOrFallback(context, alarmManager, triggerAt, REQ_TEST_RESTORE, intent)
        return triggerAt
    }

    fun cancelTestRestore(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAlarm(context, alarmManager, REQ_TEST_RESTORE, ACTION_TEST_RESTORE)
    }

    private fun scheduleExactOrFallback(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        requestCode: Int,
        intent: Intent
    ) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (canScheduleExactAlarms(context)) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun cancelAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        action: String
    ) {
        val intent = Intent(context, PrayerSilenceReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
}
