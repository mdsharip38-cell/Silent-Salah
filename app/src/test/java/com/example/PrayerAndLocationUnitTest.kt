package com.example

import com.example.data.network.MosqueRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AsrJuristic
import com.example.domain.model.CalculationMethod
import com.example.domain.model.PrayerType
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.ui.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerAndLocationUnitTest {

    @Test
    fun prayerTimesForDhakaMatchDhakaClockRegardlessOfDeviceTimezone() {
        // Simulate device in PST (-08:00) while location is Dhaka (Asia/Dhaka)
        val pst = TimeZone.getTimeZone("America/Los_Angeles")
        val cal = Calendar.getInstance(pst).apply {
            set(2026, Calendar.DECEMBER, 7, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val settings = AppSettings()
        val schedules = PrayerTimeCalculator.buildDailySchedules(cal, settings)

        val fajr = schedules.first { it.prayerType == PrayerType.FAJR }
        val dhuhr = schedules.first { it.prayerType == PrayerType.DHUHR }
        val asr = schedules.first { it.prayerType == PrayerType.ASR }
        val maghrib = schedules.first { it.prayerType == PrayerType.MAGHRIB }
        val isha = schedules.first { it.prayerType == PrayerType.ISHA }

        val fajrStr = Formatters.formatTime(fajr.waqtStartMillis, false, "Asia/Dhaka")
        val dhuhrStr = Formatters.formatTime(dhuhr.waqtStartMillis, false, "Asia/Dhaka")
        val asrStr = Formatters.formatTime(asr.waqtStartMillis, false, "Asia/Dhaka")
        val maghribStr = Formatters.formatTime(maghrib.waqtStartMillis, false, "Asia/Dhaka")
        val ishaStr = Formatters.formatTime(isha.waqtStartMillis, false, "Asia/Dhaka")

        assertTrue("Expected Dhaka Fajr ~05:0x AM, got $fajrStr", fajrStr.startsWith("05:0") && fajrStr.endsWith("AM"))
        assertTrue("Expected Dhaka Dhuhr ~11:5x AM, got $dhuhrStr", dhuhrStr.startsWith("11:5") && dhuhrStr.endsWith("AM"))
        assertTrue("Expected Dhaka Asr ~03:3x PM, got $asrStr", asrStr.startsWith("03:3") && asrStr.endsWith("PM"))
        assertTrue("Expected Dhaka Maghrib ~05:1x PM, got $maghribStr", maghribStr.startsWith("05:1") && maghribStr.endsWith("PM"))
        assertTrue("Expected Dhaka Isha ~06:3x PM, got $ishaStr", ishaStr.startsWith("06:3") && ishaStr.endsWith("PM"))
    }

    @Test
    fun fridayScheduleAppliesJumuahDurationToDhuhr() {
        val tz = TimeZone.getTimeZone("Asia/Dhaka")
        val friday = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 11, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val settings = AppSettings(jumuahDurationMinutes = 50)
        val schedules = PrayerTimeCalculator.buildDailySchedules(friday, settings)
        val dhuhr = schedules.first { it.prayerType == PrayerType.DHUHR }

        assertTrue(dhuhr.isJumuah)
        assertEquals(50 * 60_000L, dhuhr.silentEndMillis - dhuhr.silentStartMillis)
    }

    @Test
    fun qiblaBearingAndHaversineDistanceFromDhakaAreValid() {
        val qibla = MosqueRepository.qiblaBearingDegrees(23.8103, 90.4125)
        assertTrue(qibla in 270.0..285.0)

        val dist = MosqueRepository.haversineMeters(23.8103, 90.4125, 23.8193, 90.4125)
        assertTrue(dist in 950.0..1050.0)
    }
}
