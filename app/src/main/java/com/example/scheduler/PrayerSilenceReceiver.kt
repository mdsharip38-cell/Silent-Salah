package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.PrayerType
import com.example.ui.util.Formatters

class PrayerSilenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        val settingsRepo = SettingsRepository(appCtx)
        val settings = settingsRepo.getSettingsSnapshot()
        val now = System.currentTimeMillis()

        when (intent.action) {
            PrayerAlarmScheduler.ACTION_SILENCE_START -> {
                if (!settings.masterEnabled) {
                    PrayerAlarmScheduler.rescheduleAllPrayers(appCtx, settingsRepo)
                    return
                }
                val prayerId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                val prayerType = PrayerType.entries.firstOrNull { it.id == prayerId } ?: return
                val window = settings.windows[prayerType] ?: return
                if (!window.enabled) {
                    PrayerAlarmScheduler.rescheduleAllPrayers(appCtx, settingsRepo)
                    return
                }

                val defaultEnd = now + window.durationMinutes * 60_000L
                val silentEndMillis = intent.getLongExtra(
                    PrayerAlarmScheduler.EXTRA_SILENT_END_MILLIS,
                    defaultEnd
                )

                // Guard against late/stale alarms firing after the prayer window already ended
                if (now >= silentEndMillis - 5_000L) {
                    PrayerAlarmScheduler.rescheduleAllPrayers(appCtx, settingsRepo)
                    return
                }

                // 1. Arm the dedicated safety END alarm BEFORE silencing so restore is guaranteed
                PrayerAlarmScheduler.scheduleActiveEndSafety(appCtx, prayerType.id, silentEndMillis)

                // 2. Switch phone audio mode
                RingerController.enterSilentMode(
                    context = appCtx,
                    target = window.modeTarget,
                    prayerId = prayerType.id,
                    silentEndMillis = silentEndMillis,
                    settingsRepo = settingsRepo
                )

                // 3. Notify user
                if (settings.notifyOnChange) {
                    val endFormatted = Formatters.formatTimeMillis(silentEndMillis, settings.isBengali)
                    NotificationHelper.showSilencedNotification(
                        context = appCtx,
                        prayerName = prayerType.displayName(settings.isBengali),
                        endTimeFormatted = endFormatted,
                        isBengali = settings.isBengali
                    )
                }

                // 4. Schedule next day's prayer windows (does NOT cancel ACTIVE_END_SAFETY)
                PrayerAlarmScheduler.rescheduleAllPrayers(appCtx, settingsRepo)
            }

            PrayerAlarmScheduler.ACTION_SILENCE_END,
            PrayerAlarmScheduler.ACTION_ACTIVE_END_SAFETY -> {
                val activeState = settingsRepo.getActiveSilentState()
                // If this is a pre-scheduled prayer end alarm, don't cut short a newer overlapping silent window
                if (intent.action == PrayerAlarmScheduler.ACTION_SILENCE_END &&
                    activeState.isSilencedByApp &&
                    now < activeState.activeSilentEndMillis - 30_000L
                ) {
                    PrayerAlarmScheduler.rescheduleAllPrayers(appCtx, settingsRepo)
                    return
                }

                val prayerId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                    ?: activeState.activePrayerId
                val prayerType = PrayerType.entries.firstOrNull { it.id == prayerId }

                PrayerAlarmScheduler.cancelActiveEndSafety(appCtx)
                RingerController.restoreRingerMode(appCtx, settingsRepo)
                NotificationHelper.cancelSilencedNotification(appCtx)

                if (settings.notifyOnChange) {
                    val name = prayerType?.displayName(settings.isBengali)
                        ?: if (settings.isBengali) "নামাজ" else "Prayer"
                    NotificationHelper.showRestoredNotification(
                        context = appCtx,
                        prayerName = name,
                        isBengali = settings.isBengali
                    )
                }

                PrayerAlarmScheduler.rescheduleAllPrayers(appCtx, settingsRepo)
            }

            PrayerAlarmScheduler.ACTION_TEST_RESTORE -> {
                PrayerAlarmScheduler.cancelActiveEndSafety(appCtx)
                RingerController.restoreRingerMode(appCtx, settingsRepo, forceNormal = true)
                NotificationHelper.cancelSilencedNotification(appCtx)
                if (settings.notifyOnChange) {
                    val label = if (settings.isBengali) "টেস্ট সাইলেন্ট" else "Test Silence"
                    NotificationHelper.showRestoredNotification(
                        context = appCtx,
                        prayerName = label,
                        isBengali = settings.isBengali
                    )
                }
            }
        }
    }
}
