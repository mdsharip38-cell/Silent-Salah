package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.PrayerType
import com.example.domain.prayer.PrayerWindowCalculator

/**
 * Bulletproof exact alarm scheduler:
 * - Uses setAlarmClock() when exact alarms are permitted (100% exempt from Doze & App Standby).
 * - Gives EVERY prayer its own unique START & END requestCode so alarms never overwrite each other.
 * - Keeps a dedicated ACTIVE_END_SAFETY alarm whenever the phone is silenced so it ALWAYS restores.
 */
object PrayerAlarmScheduler {

    const val ACTION_SILENCE_START = "com.example.ACTION_SILENT_SALAH_START"
    const val ACTION_SILENCE_END = "com.example.ACTION_SILENT_SALAH_END"
    const val ACTION_ACTIVE_END_SAFETY = "com.example.ACTION_SILENT_SALAH_ACTIVE_END_SAFETY"
    const val ACTION_TEST_RESTORE = "com.example.ACTION_SILENT_SALAH_TEST_RESTORE"

    const val EXTRA_PRAYER_ID = "extra_prayer_id"
    const val EXTRA_SILENT_END_MILLIS = "extra_silent_end_millis"

    private const val BASE_PRAYER_REQ_CODE = 2100
    private const val REQ_TEST_RESTORE = 2200
    private const val REQ_ACTIVE_END_SAFETY = 2201

    private fun startReqCode(type: PrayerType): Int = BASE_PRAYER_REQ_CODE + type.ordinal * 2
    private fun endReqCode(type: PrayerType): Int = BASE_PRAYER_REQ_CODE + type.ordinal * 2 + 1

    fun canScheduleExactAlarms(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * Self-healing reconciliation called on app open, resume, reboot, time/tz change, and package update.
     * Immediately restores ringer if an active silent window has already passed!
     */
    fun reconcileAndReschedule(context: Context, settingsRepo: SettingsRepository) {
        val appCtx = context.applicationContext
        val now = System.currentTimeMillis()
        val activeState = settingsRepo.getActiveSilentState()
        val settings = settingsRepo.getSettingsSnapshot()

        if (activeState.isSilencedByApp && activeState.activeSilentEndMillis > 0L) {
            if (now >= activeState.activeSilentEndMillis) {
                // Window already expired while app/device slept — restore immediately!
                RingerController.restoreRingerMode(appCtx, settingsRepo)
                NotificationHelper.cancelSilencedNotification(appCtx)
                cancelActiveEndSafety(appCtx)
                if (settings.notifyOnChange) {
                    val pName = PrayerType.entries.firstOrNull { it.id == activeState.activePrayerId }
                        ?.displayName(settings.isBengali)
                        ?: if (settings.isBengali) "নামাজ" else "Prayer"
                    NotificationHelper.showRestoredNotification(appCtx, pName, settings.isBengali)
                }
            } else {
                // Still inside active window — guarantee the safety end alarm is armed
                scheduleActiveEndSafety(
                    appCtx,
                    activeState.activePrayerId ?: PrayerType.FAJR.id,
                    activeState.activeSilentEndMillis
                )
            }
        }

        rescheduleAllPrayers(appCtx, settingsRepo)
    }

    /**
     * Schedules independent START and END alarms for EVERY enabled prayer window.
     * Never cancels the dedicated ACTIVE_END_SAFETY alarm while a prayer is actively silenced.
     */
    fun rescheduleAllPrayers(context: Context, settingsRepo: SettingsRepository) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val settings = settingsRepo.getSettingsSnapshot()
        val now = System.currentTimeMillis()

        // Cancel existing per-prayer alarms first
        for (type in PrayerType.entries) {
            cancelAlarm(appCtx, alarmManager, startReqCode(type), ACTION_SILENCE_START)
            cancelAlarm(appCtx, alarmManager, endReqCode(type), ACTION_SILENCE_END)
        }

        if (!settings.masterEnabled) {
            return
        }

        val jumuahEnabled = settings.windows[PrayerType.JUMUAH]?.enabled == true

        for (type in PrayerType.entries) {
            val window = settings.windows[type] ?: continue
            if (!window.enabled) continue

            val nextOcc = PrayerWindowCalculator.findNextOccurrenceForWindow(
                window = window,
                nowMillis = now,
                jumuahEnabled = jumuahEnabled
            ) ?: continue

            // Schedule START alarm for this prayer
            val startIntent = Intent(appCtx, PrayerSilenceReceiver::class.java).apply {
                action = ACTION_SILENCE_START
                putExtra(EXTRA_PRAYER_ID, type.id)
                putExtra(EXTRA_SILENT_END_MILLIS, nextOcc.endMillis)
            }
            scheduleExactAlarmClock(
                context = appCtx,
                alarmManager = alarmManager,
                triggerAtMillis = nextOcc.startMillis,
                requestCode = startReqCode(type),
                intent = startIntent
            )

            // Also pre-schedule END alarm for that occurrence as a backup
            val endIntent = Intent(appCtx, PrayerSilenceReceiver::class.java).apply {
                action = ACTION_SILENCE_END
                putExtra(EXTRA_PRAYER_ID, type.id)
            }
            scheduleExactAlarmClock(
                context = appCtx,
                alarmManager = alarmManager,
                triggerAtMillis = nextOcc.endMillis,
                requestCode = endReqCode(type),
                intent = endIntent
            )
        }
    }

    fun scheduleActiveEndSafety(context: Context, prayerId: String, silentEndMillis: Long) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(appCtx, PrayerSilenceReceiver::class.java).apply {
            action = ACTION_ACTIVE_END_SAFETY
            putExtra(EXTRA_PRAYER_ID, prayerId)
        }
        scheduleExactAlarmClock(
            context = appCtx,
            alarmManager = alarmManager,
            triggerAtMillis = silentEndMillis,
            requestCode = REQ_ACTIVE_END_SAFETY,
            intent = intent
        )
    }

    fun cancelActiveEndSafety(context: Context) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAlarm(appCtx, alarmManager, REQ_ACTIVE_END_SAFETY, ACTION_ACTIVE_END_SAFETY)
    }

    fun scheduleTestRestore(context: Context, delaySeconds: Int): Long {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + delaySeconds * 1000L
        val intent = Intent(appCtx, PrayerSilenceReceiver::class.java).apply {
            action = ACTION_TEST_RESTORE
        }
        scheduleExactAlarmClock(appCtx, alarmManager, triggerAt, REQ_TEST_RESTORE, intent)
        return triggerAt
    }

    fun cancelTestRestore(context: Context) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAlarm(appCtx, alarmManager, REQ_TEST_RESTORE, ACTION_TEST_RESTORE)
    }

    private fun scheduleExactAlarmClock(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        requestCode: Int,
        intent: Intent
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showIntent = PendingIntent.getActivity(
            context,
            requestCode + 1000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (canScheduleExactAlarms(context)) {
            try {
                // setAlarmClock is exempt from Doze and OEM battery deferral
                val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                alarmManager.setAlarmClock(info, pendingIntent)
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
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
