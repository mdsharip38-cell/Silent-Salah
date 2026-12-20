package com.example

import com.example.domain.model.AppSettings
import com.example.domain.model.PrayerType
import com.example.domain.model.PrayerWindow
import com.example.domain.prayer.PrayerWindowCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerWindowCalculatorUnitTest {

    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private fun cal(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Calendar =
        Calendar.getInstance(tz).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    @Test
    fun sameDayWindowDurationAndOccurrence() {
        val window = PrayerWindow(
            prayerType = PrayerType.FAJR,
            enabled = true,
            startHour = 5,
            startMinute = 15,
            endHour = 5,
            endMinute = 45
        )
        assertFalse(window.isOvernight)
        assertEquals(30, window.durationMinutes)

        // 2026-12-18 is a Friday
        val day = cal(2026, Calendar.DECEMBER, 18, 0, 0)
        val occ = PrayerWindowCalculator.buildOccurrenceForDay(window, day)
        assertEquals(cal(2026, Calendar.DECEMBER, 18, 5, 15).timeInMillis, occ.startMillis)
        assertEquals(cal(2026, Calendar.DECEMBER, 18, 5, 45).timeInMillis, occ.endMillis)
    }

    @Test
    fun overnightWindowEndsNextDayAndIsActiveAfterMidnight() {
        val isha = PrayerWindow(
            prayerType = PrayerType.ISHA,
            enabled = true,
            startHour = 23,
            startMinute = 45,
            endHour = 0,
            endMinute = 15
        )
        assertTrue(isha.isOvernight)
        assertEquals(30, isha.durationMinutes)

        val settings = AppSettings(
            windows = PrayerType.entries.associateWith {
                if (it == PrayerType.ISHA) isha else it.defaultWindow().copy(enabled = false)
            }
        )

        val startDay = cal(2026, Calendar.DECEMBER, 18, 12, 0)
        val occ = PrayerWindowCalculator.buildOccurrenceForDay(isha, startDay)
        assertEquals(cal(2026, Calendar.DECEMBER, 18, 23, 45).timeInMillis, occ.startMillis)
        assertEquals(cal(2026, Calendar.DECEMBER, 19, 0, 15).timeInMillis, occ.endMillis)

        val afterMidnight = cal(2026, Calendar.DECEMBER, 19, 0, 10).timeInMillis
        val active = PrayerWindowCalculator.findActiveOccurrence(afterMidnight, settings, tz)
        assertNotNull(active)
        assertEquals(PrayerType.ISHA, active?.prayerType)
        assertEquals(occ.endMillis, active?.endMillis)

        val atEnd = cal(2026, Calendar.DECEMBER, 19, 0, 15).timeInMillis
        assertNull(PrayerWindowCalculator.findActiveOccurrence(atEnd, settings, tz))
    }

    @Test
    fun jumuahReplacesDhuhrOnFridayWhenEnabled() {
        assertTrue(PrayerWindowCalculator.appliesOnDay(PrayerType.JUMUAH, Calendar.FRIDAY, true))
        assertFalse(PrayerWindowCalculator.appliesOnDay(PrayerType.DHUHR, Calendar.FRIDAY, true))
        assertTrue(PrayerWindowCalculator.appliesOnDay(PrayerType.DHUHR, Calendar.FRIDAY, false))
        assertFalse(PrayerWindowCalculator.appliesOnDay(PrayerType.JUMUAH, Calendar.SATURDAY, true))
        assertTrue(PrayerWindowCalculator.appliesOnDay(PrayerType.DHUHR, Calendar.SATURDAY, true))

        // On Friday at 13:20 (inside default Dhuhr 13:15-13:45 AND default Jumu'ah 13:00-14:00)
        val friday1320 = cal(2026, Calendar.DECEMBER, 18, 13, 20).timeInMillis
        val withJumuah = AppSettings()
        val activeJumuah = PrayerWindowCalculator.findActiveOccurrence(friday1320, withJumuah, tz)
        assertEquals(PrayerType.JUMUAH, activeJumuah?.prayerType)

        val withoutJumuah = AppSettings(
            windows = PrayerType.entries.associateWith {
                val def = it.defaultWindow()
                if (it == PrayerType.JUMUAH) def.copy(enabled = false) else def
            }
        )
        val activeDhuhr = PrayerWindowCalculator.findActiveOccurrence(friday1320, withoutJumuah, tz)
        assertEquals(PrayerType.DHUHR, activeDhuhr?.prayerType)
    }

    @Test
    fun nextUpcomingPicksEarliestFutureWindow() {
        val settings = AppSettings()
        // Saturday 2026-12-19 at 12:00 -> next should be Dhuhr (13:15), NOT Jumu'ah
        val satNoon = cal(2026, Calendar.DECEMBER, 19, 12, 0).timeInMillis
        val nextSat = PrayerWindowCalculator.findNextUpcomingOccurrence(satNoon, settings, tz)
        assertNotNull(nextSat)
        assertEquals(PrayerType.DHUHR, nextSat?.prayerType)
        assertEquals(cal(2026, Calendar.DECEMBER, 19, 13, 15).timeInMillis, nextSat?.startMillis)

        // Friday 2026-12-18 at 12:00 -> next should be Jumu'ah (13:00)
        val friNoon = cal(2026, Calendar.DECEMBER, 18, 12, 0).timeInMillis
        val nextFri = PrayerWindowCalculator.findNextUpcomingOccurrence(friNoon, settings, tz)
        assertNotNull(nextFri)
        assertEquals(PrayerType.JUMUAH, nextFri?.prayerType)
        assertEquals(cal(2026, Calendar.DECEMBER, 18, 13, 0).timeInMillis, nextFri?.startMillis)

        // Saturday 2026-12-19 -> next Jumu'ah should be Friday 2026-12-25
        val jumuahWindow = settings.windows.getValue(PrayerType.JUMUAH)
        val nextJumuah = PrayerWindowCalculator.findNextOccurrenceForWindow(
            window = jumuahWindow,
            nowMillis = satNoon,
            jumuahEnabled = true,
            timeZone = tz
        )
        assertEquals(cal(2026, Calendar.DECEMBER, 25, 13, 0).timeInMillis, nextJumuah?.startMillis)
    }

    @Test
    fun masterDisabledReturnsNoOccurrences() {
        val settings = AppSettings(masterEnabled = false)
        val friActiveTime = cal(2026, Calendar.DECEMBER, 18, 13, 20).timeInMillis
        assertNull(PrayerWindowCalculator.findActiveOccurrence(friActiveTime, settings, tz))
        assertNull(PrayerWindowCalculator.findNextUpcomingOccurrence(friActiveTime, settings, tz))
    }

    @Test
    fun prayerOrderMovesJumuahLastBeforeSleepAndSleepRunsOvernightDaily() {
        assertEquals(
            listOf(
                PrayerType.FAJR,
                PrayerType.DHUHR,
                PrayerType.ASR,
                PrayerType.MAGHRIB,
                PrayerType.ISHA,
                PrayerType.JUMUAH,
                PrayerType.SLEEP
            ),
            PrayerType.entries
        )

        val defaultSleep = PrayerType.SLEEP.defaultWindow()
        assertFalse(defaultSleep.enabled)
        assertTrue(defaultSleep.isOvernight)
        assertEquals(360, defaultSleep.durationMinutes)
        assertTrue(PrayerWindowCalculator.appliesOnDay(PrayerType.SLEEP, Calendar.FRIDAY, true))
        assertTrue(PrayerWindowCalculator.appliesOnDay(PrayerType.SLEEP, Calendar.SATURDAY, true))

        val settings = AppSettings(
            windows = PrayerType.entries.associateWith {
                if (it == PrayerType.SLEEP) defaultSleep.copy(enabled = true) else it.defaultWindow()
            }
        )
        val at2AM = cal(2026, Calendar.DECEMBER, 19, 2, 0).timeInMillis
        val active = PrayerWindowCalculator.findActiveOccurrence(at2AM, settings, tz)
        assertNotNull(active)
        assertEquals(PrayerType.SLEEP, active?.prayerType)
        assertEquals(cal(2026, Calendar.DECEMBER, 19, 5, 0).timeInMillis, active?.endMillis)
    }
}
