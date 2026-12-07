package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.PrayerType
import com.example.ui.util.Formatters

class PrayerSilenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val settingsRepo = SettingsRepository(context.applicationContext)
        val settings = settingsRepo.getSettingsSnapshot()

        when (intent.action) {
            PrayerAlarmScheduler.ACTION_SILENCE_START -> {
                if (!settings.autoSilenceMasterEnabled) return
                val prayerId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                    ?: PrayerType.DHUHR.id
                val prayerType = PrayerType.entries.firstOrNull { it.id == prayerId }
                    ?: PrayerType.DHUHR
                val rule = settings.prayerRules[prayerType] ?: return
                if (!rule.enabled) {
                    PrayerAlarmScheduler.rescheduleAll(context, settingsRepo)
                    return
                }

                val defaultEnd = System.currentTimeMillis() + rule.durationMinutes * 60_000L
                val silentEndMillis = intent.getLongExtra(
                    PrayerAlarmScheduler.EXTRA_SILENT_END_MILLIS,
                    defaultEnd
                )

                RingerController.enterSilentMode(
                    context = context,
                    target = rule.modeTarget,
                    prayerId = prayerType.id,
                    silentEndMillis = silentEndMillis,
                    settingsRepo = settingsRepo
                )

                PrayerAlarmScheduler.scheduleSilenceEnd(context, prayerType.id, silentEndMillis)

                if (settings.notifyOnSilenceAndRestore) {
                    val endFormatted = Formatters.formatTime(
                        silentEndMillis,
                        settings.isBengali,
                        settings.location.timeZoneId
                    )
                    NotificationHelper.showSilencedNotification(
                        context = context,
                        prayerName = prayerType.displayName(settings.isBengali),
                        endTimeFormatted = endFormatted,
                        isBengali = settings.isBengali
                    )
                }

                PrayerAlarmScheduler.rescheduleAll(context, settingsRepo)
            }

            PrayerAlarmScheduler.ACTION_SILENCE_END -> {
                val prayerId = intent.getStringExtra(PrayerAlarmScheduler.EXTRA_PRAYER_ID)
                val prayerType = PrayerType.entries.firstOrNull { it.id == prayerId }
                RingerController.restoreRingerMode(context, settingsRepo)

                if (settings.notifyOnSilenceAndRestore) {
                    val name = prayerType?.displayName(settings.isBengali)
                        ?: if (settings.isBengali) "নামাজ" else "Prayer"
                    NotificationHelper.showRestoredNotification(
                        context = context,
                        prayerName = name,
                        isBengali = settings.isBengali
                    )
                }

                PrayerAlarmScheduler.rescheduleAll(context, settingsRepo)
            }

            PrayerAlarmScheduler.ACTION_TEST_RESTORE -> {
                RingerController.restoreRingerMode(context, settingsRepo)
                if (settings.notifyOnSilenceAndRestore) {
                    val label = if (settings.isBengali) "টেস্ট সাইলেন্ট" else "Test Silence"
                    NotificationHelper.showRestoredNotification(
                        context = context,
                        prayerName = label,
                        isBengali = settings.isBengali
                    )
                }
            }
        }
    }
}
