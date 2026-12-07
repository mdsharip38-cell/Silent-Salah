package com.example.domain.prayer

import com.example.domain.model.AppSettings
import com.example.domain.model.AsrJuristic
import com.example.domain.model.CalculationMethod
import com.example.domain.model.DailyPrayerSchedule
import com.example.domain.model.PrayerRule
import com.example.domain.model.PrayerType
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class RawPrayerTimes(
    val fajrHours: Double,
    val sunriseHours: Double,
    val dhuhrHours: Double,
    val asrHours: Double,
    val maghribHours: Double,
    val ishaHours: Double
)

object PrayerTimeCalculator {

    fun calculateForDate(
        calendar: Calendar,
        latitude: Double,
        longitude: Double,
        method: CalculationMethod,
        asrJuristic: AsrJuristic
    ): RawPrayerTimes {
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val tzOffsetHours = calendar.timeZone.getOffset(calendar.timeInMillis) / 3_600_000.0

        val jd = julianDate(year, month, day) - longitude / (15.0 * 24.0)

        var fajr = 5.0
        var sunrise = 6.0
        var dhuhr = 12.0
        var asr = 15.5
        var maghrib = 18.0
        var isha = 19.5

        // Two-pass refinement for accurate solar declination & equation of time at each prayer hour
        repeat(2) {
            fajr = sunAngleTime(jd + fajr / 24.0, latitude, method.fajrAngle, ccw = true)
            sunrise = sunAngleTime(jd + sunrise / 24.0, latitude, 0.833, ccw = true)
            dhuhr = midDay(jd + dhuhr / 24.0)
            asr = asrTime(jd + asr / 24.0, latitude, asrJuristic.shadowFactor.toDouble())
            maghrib = sunAngleTime(jd + maghrib / 24.0, latitude, 0.833, ccw = false)
            isha = if (method.ishaMinutesAfterMaghrib != null) {
                maghrib + method.ishaMinutesAfterMaghrib / 60.0
            } else {
                sunAngleTime(jd + isha / 24.0, latitude, method.ishaAngle, ccw = false)
            }
        }

        val adjust = tzOffsetHours - longitude / 15.0
        return RawPrayerTimes(
            fajrHours = fixHour(fajr + adjust),
            sunriseHours = fixHour(sunrise + adjust),
            dhuhrHours = fixHour(dhuhr + adjust + method.dhuhrOffsetMin / 60.0),
            asrHours = fixHour(asr + adjust),
            maghribHours = fixHour(maghrib + adjust + method.maghribOffsetMin / 60.0),
            ishaHours = fixHour(isha + adjust)
        )
    }

    fun buildDailySchedules(
        baseCalendar: Calendar,
        settings: AppSettings
    ): List<DailyPrayerSchedule> {
        val locationTz = TimeZone.getTimeZone(settings.location.timeZoneId)
        val dayStart = Calendar.getInstance(locationTz).apply {
            timeInMillis = baseCalendar.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nextDay = (dayStart.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val todayTimes = calculateForDate(
            dayStart,
            settings.location.latitude,
            settings.location.longitude,
            settings.calculationMethod,
            settings.asrJuristic
        )
        val tomorrowTimes = calculateForDate(
            nextDay,
            settings.location.latitude,
            settings.location.longitude,
            settings.calculationMethod,
            settings.asrJuristic
        )

        val isFriday = dayStart.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY
        val fajrStart = hoursToMillis(dayStart, todayTimes.fajrHours)
        val sunriseMillis = hoursToMillis(dayStart, todayTimes.sunriseHours)
        val dhuhrStart = hoursToMillis(dayStart, todayTimes.dhuhrHours)
        val asrStart = hoursToMillis(dayStart, todayTimes.asrHours)
        val maghribStart = hoursToMillis(dayStart, todayTimes.maghribHours)
        val ishaStart = hoursToMillis(dayStart, todayTimes.ishaHours)
        val tomorrowFajrStart = hoursToMillis(nextDay, tomorrowTimes.fajrHours)

        val slots = listOf(
            Triple(PrayerType.FAJR, fajrStart, sunriseMillis),
            Triple(PrayerType.DHUHR, dhuhrStart, asrStart),
            Triple(PrayerType.ASR, asrStart, maghribStart),
            Triple(PrayerType.MAGHRIB, maghribStart, ishaStart),
            Triple(PrayerType.ISHA, ishaStart, tomorrowFajrStart)
        )

        return slots.map { (type, waqtStart, waqtEnd) ->
            val rule = settings.prayerRules[type] ?: PrayerRule(
                enabled = true,
                delayAfterWaqtMinutes = type.defaultDelayMin,
                durationMinutes = type.defaultDurationMin
            )
            val effectiveDuration = if (type == PrayerType.DHUHR && isFriday) {
                settings.jumuahDurationMinutes
            } else {
                rule.durationMinutes
            }
            val silentStart = waqtStart + rule.delayAfterWaqtMinutes * 60_000L
            val silentEnd = silentStart + effectiveDuration * 60_000L
            DailyPrayerSchedule(
                prayerType = type,
                waqtStartMillis = waqtStart,
                waqtEndMillis = waqtEnd,
                silentStartMillis = silentStart,
                silentEndMillis = silentEnd,
                rule = rule,
                isJumuah = (type == PrayerType.DHUHR && isFriday)
            )
        }
    }

    fun buildUpcomingSchedules(
        nowMillis: Long,
        settings: AppSettings
    ): List<DailyPrayerSchedule> {
        val locationTz = TimeZone.getTimeZone(settings.location.timeZoneId)
        val today = Calendar.getInstance(locationTz).apply { timeInMillis = nowMillis }
        val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
        return buildDailySchedules(today, settings) + buildDailySchedules(tomorrow, settings)
    }

    private fun hoursToMillis(dayStart: Calendar, hours: Double): Long {
        val totalMinutes = kotlin.math.round(hours * 60.0).toInt()
        return dayStart.timeInMillis + totalMinutes * 60_000L
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0
        val decl = darcsin(dsin(e) * dsin(l))
        val eqt = q / 15.0 - fixHour(ra)
        return decl to eqt
    }

    private fun midDay(jd: Double): Double {
        val (_, eqt) = sunPosition(jd)
        return fixHour(12.0 - eqt)
    }

    private fun sunAngleTime(jd: Double, latitude: Double, angle: Double, ccw: Boolean): Double {
        val (decl, _) = sunPosition(jd)
        val noon = midDay(jd)
        val numerator = -dsin(angle) - dsin(decl) * dsin(latitude)
        val denominator = dcos(decl) * dcos(latitude)
        val cosVal = (numerator / denominator).coerceIn(-1.0, 1.0)
        val t = (1.0 / 15.0) * darccos(cosVal)
        return noon + if (ccw) -t else t
    }

    private fun asrTime(jd: Double, latitude: Double, factor: Double): Double {
        val (decl, _) = sunPosition(jd)
        val angle = -darccot(factor + dtan(kotlin.math.abs(latitude - decl)))
        return sunAngleTime(jd, latitude, angle, ccw = false)
    }

    private fun dsin(d: Double) = sin(d * PI / 180.0)
    private fun dcos(d: Double) = cos(d * PI / 180.0)
    private fun dtan(d: Double) = tan(d * PI / 180.0)
    private fun darcsin(x: Double) = asin(x) * 180.0 / PI
    private fun darccos(x: Double) = acos(x) * 180.0 / PI
    private fun darctan2(y: Double, x: Double) = atan2(y, x) * 180.0 / PI
    private fun darccot(x: Double) = atan(1.0 / x) * 180.0 / PI

    private fun fixAngle(a: Double): Double {
        val res = a - 360.0 * floor(a / 360.0)
        return if (res < 0) res + 360.0 else res
    }

    private fun fixHour(a: Double): Double {
        val res = a - 24.0 * floor(a / 24.0)
        return if (res < 0) res + 24.0 else res
    }
}
