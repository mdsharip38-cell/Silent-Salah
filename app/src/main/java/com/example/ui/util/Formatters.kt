package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    fun formatHourMinute(hour24: Int, minute: Int, isBengali: Boolean): String {
        val h24 = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val isPm = h24 >= 12
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val raw = String.format(Locale.US, "%02d:%02d", h12, m)
        return if (isBengali) {
            val suffix = if (isPm) "PM" else "AM"
            "${localizeDigits(raw, true)} $suffix"
        } else {
            val suffix = if (isPm) "PM" else "AM"
            "$raw $suffix"
        }
    }

    fun formatTimeMillis(millis: Long, isBengali: Boolean): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.US)
        val raw = sdf.format(Date(millis))
        return localizeDigits(raw, isBengali)
    }

    fun formatCountdown(diffMillis: Long, isBengali: Boolean): String {
        val totalSec = (diffMillis.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        val raw = String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        return localizeDigits(raw, isBengali)
    }

    fun formatDuration(totalMinutes: Int, isBengali: Boolean): String {
        val safe = totalMinutes.coerceAtLeast(1)
        val h = safe / 60
        val m = safe % 60
        return if (isBengali) {
            when {
                h == 0 -> "${localizeDigits(m.toString(), true)} মি"
                m == 0 -> "${localizeDigits(h.toString(), true)} ঘ"
                else -> "${localizeDigits(h.toString(), true)} ঘ ${localizeDigits(m.toString(), true)} মি"
            }
        } else {
            when {
                h == 0 -> "${m}m"
                m == 0 -> "${h}h"
                else -> "${h}h ${m}m"
            }
        }
    }
}
