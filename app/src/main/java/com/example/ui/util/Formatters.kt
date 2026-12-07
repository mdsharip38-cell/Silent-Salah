package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

object Formatters {

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun localizeDigits(input: String, isBengali: Boolean): String {
        if (!isBengali) return input
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatTime(
        millis: Long,
        isBengali: Boolean,
        timeZoneId: String = "Asia/Dhaka"
    ): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timeZoneId)
        }
        val raw = sdf.format(Date(millis))
        return if (isBengali) {
            val replaced = raw
                .replace("AM", "পূর্বাহ্ণ")
                .replace("PM", "অপরাহ্ণ")
            localizeDigits(replaced, true)
        } else {
            raw
        }
    }

    fun formatShortTime(
        millis: Long,
        isBengali: Boolean,
        timeZoneId: String = "Asia/Dhaka"
    ): String {
        val sdf = SimpleDateFormat("hh:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(timeZoneId)
        }
        val raw = sdf.format(Date(millis))
        return localizeDigits(raw, isBengali)
    }

    fun formatCountdown(diffMillis: Long, isBengali: Boolean): String {
        val totalSec = (diffMillis.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        val raw = if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
        return localizeDigits(raw, isBengali)
    }

    fun formatDurationHoursMinutes(totalMinutes: Int, isBengali: Boolean): String {
        val safeMins = totalMinutes.coerceAtLeast(0)
        val h = safeMins / 60
        val m = safeMins % 60
        return if (isBengali) {
            val hStr = localizeDigits(h.toString(), true)
            val mStr = localizeDigits(m.toString().padStart(2, '0'), true)
            "$hStr ঘ $mStr মি"
        } else {
            val mStr = m.toString().padStart(2, '0')
            "${h}h ${mStr}m"
        }
    }

    fun formatDistance(meters: Double, isBengali: Boolean): String {
        return if (meters < 1000.0) {
            val m = meters.roundToInt()
            if (isBengali) "${localizeDigits(m.toString(), true)} মিটার" else "$m m"
        } else {
            val km = String.format(Locale.US, "%.1f", meters / 1000.0)
            if (isBengali) "${localizeDigits(km, true)} কিমি" else "$km km"
        }
    }

    fun formatWalkingMinutes(meters: Double, isBengali: Boolean): String {
        val mins = (meters / 75.0).roundToInt().coerceAtLeast(1)
        return if (isBengali) {
            "~${localizeDigits(mins.toString(), true)} মিনিট হাঁটা"
        } else {
            "~$mins min walk"
        }
    }

    fun formatCardinalDirection(bearingDeg: Double, isBengali: Boolean): String {
        val dirsBn = listOf("উত্তর", "উত্তর-পূর্ব", "পূর্ব", "দক্ষিণ-পূর্ব", "দক্ষিণ", "দক্ষিণ-পশ্চিম", "পশ্চিম", "উত্তর-পশ্চিম")
        val dirsEn = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((bearingDeg + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
        return if (isBengali) dirsBn[idx] else dirsEn[idx]
    }
}
