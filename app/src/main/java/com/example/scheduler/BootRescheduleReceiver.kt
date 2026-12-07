package com.example.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.prefs.SettingsRepository

class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val settingsRepo = SettingsRepository(context.applicationContext)
                PrayerAlarmScheduler.rescheduleAll(context, settingsRepo)
            }
        }
    }
}
