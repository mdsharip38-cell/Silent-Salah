package com.example.domain.prayer

import com.example.domain.model.AppSettings
import com.example.domain.model.PrayerType
import com.example.domain.model.PrayerWindow
import com.example.domain.model.WindowOccurrence
import java.util.Calendar
import java.util.TimeZone

object PrayerWindowCalculator {

    /**
     * Checks whether a given window applies to the calendar day (DAY_OF_WEEK) of [dayCalendar].
     * Jumu'ah only runs on Friday. When Jumu'ah is enabled, Dhuhr skips Friday.
     */
    fun appliesOnDay(
        type: PrayerType,
        dayOfWeek: Int,
        jumuahEnabled: Boolean
    ): Boolean {
        val isFriday = dayOfWeek == Calendar.FRIDAY
        return when (type) {
            PrayerType.JUMUAH -> isFriday
            PrayerType.DHUHR -> !(isFriday && jumuahEnabled)
            else -> true
        }
    }

    /**
     * Computes the exact start/end epoch millis for [window] starting on the date of [dayCalendar].
     * Handles overnight ranges where end <= start by placing the end time on the next day.
     */
    fun buildOccurrenceForDay(
        window: PrayerWindow,
        dayCalendar: Calendar
    ): WindowOccurrence {
        val startCal = (dayCalendar.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, window.startHour)
            set(Calendar.MINUTE, window.startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, window.endHour)
            set(Calendar.MINUTE, window.endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= startCal.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return WindowOccurrence(
            prayerType = window.prayerType,
            startMillis = startCal.timeInMillis,
            endMillis = endCal.timeInMillis,
            modeTarget = window.modeTarget
        )
    }

    /**
     * Returns the currently active enabled window at [nowMillis], if any.
     * Checks both yesterday (for overnight ranges) and today.
     */
    fun findActiveOccurrence(
        nowMillis: Long,
        settings: AppSettings,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WindowOccurrence? {
        if (!settings.masterEnabled) return null
        val jumuahEnabled = settings.windows[PrayerType.JUMUAH]?.enabled == true
        val today = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

        val candidates = mutableListOf<WindowOccurrence>()
        for (day in listOf(yesterday, today)) {
            val dow = day.get(Calendar.DAY_OF_WEEK)
            for (window in settings.windows.values) {
                if (!window.enabled) continue
                if (!appliesOnDay(window.prayerType, dow, jumuahEnabled)) continue
                val occ = buildOccurrenceForDay(window, day)
                if (nowMillis in occ.startMillis until occ.endMillis) {
                    candidates.add(occ)
                }
            }
        }
        // Prefer the one that ends latest if overlapping
        return candidates.maxByOrNull { it.endMillis }
    }

    /**
     * Returns the next upcoming occurrence strictly after [nowMillis] for a specific [window].
     */
    fun findNextOccurrenceForWindow(
        window: PrayerWindow,
        nowMillis: Long,
        jumuahEnabled: Boolean,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WindowOccurrence? {
        if (!window.enabled) return null
        val day = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        // Scan up to 8 days ahead so Friday-only Jumu'ah is always found
        repeat(8) {
            val dow = day.get(Calendar.DAY_OF_WEEK)
            if (appliesOnDay(window.prayerType, dow, jumuahEnabled)) {
                val occ = buildOccurrenceForDay(window, day)
                if (occ.startMillis > nowMillis) {
                    return occ
                }
            }
            day.add(Calendar.DAY_OF_YEAR, 1)
        }
        return null
    }

    /**
     * Returns the next upcoming occurrence across all enabled windows.
     */
    fun findNextUpcomingOccurrence(
        nowMillis: Long,
        settings: AppSettings,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WindowOccurrence? {
        if (!settings.masterEnabled) return null
        val jumuahEnabled = settings.windows[PrayerType.JUMUAH]?.enabled == true
        return settings.windows.values
            .filter { it.enabled }
            .mapNotNull { findNextOccurrenceForWindow(it, nowMillis, jumuahEnabled, timeZone) }
            .minByOrNull { it.startMillis }
    }
}
