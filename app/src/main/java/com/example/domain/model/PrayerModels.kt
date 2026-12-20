package com.example.domain.model

enum class PrayerType(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val defaultStartHour: Int,
    val defaultStartMinute: Int,
    val defaultEndHour: Int,
    val defaultEndMinute: Int,
    val isFridayOnly: Boolean = false,
    val isSleep: Boolean = false,
    val defaultEnabled: Boolean = true
) {
    FAJR("fajr", "ফজর", "Fajr", 5, 15, 5, 45),
    DHUHR("dhuhr", "যোহর", "Dhuhr", 13, 15, 13, 45),
    ASR("asr", "আসর", "Asr", 16, 0, 16, 25),
    MAGHRIB("maghrib", "মাগরিব", "Maghrib", 17, 25, 17, 50),
    ISHA("isha", "এশা", "Isha", 19, 30, 20, 0),
    JUMUAH("jumuah", "জুমুআ", "Jumu'ah", 13, 0, 14, 0, isFridayOnly = true),
    SLEEP("sleep", "ঘুমানোর সময়", "Sleep Time", 23, 0, 5, 0, isSleep = true, defaultEnabled = false);

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn

    fun defaultWindow(): PrayerWindow = PrayerWindow(
        prayerType = this,
        enabled = defaultEnabled,
        startHour = defaultStartHour,
        startMinute = defaultStartMinute,
        endHour = defaultEndHour,
        endMinute = defaultEndMinute,
        modeTarget = SilentModeTarget.SILENT
    )
}

enum class SilentModeTarget(val id: String, val titleBn: String, val titleEn: String) {
    SILENT("silent", "সাইলেন্ট", "Silent"),
    VIBRATE("vibrate", "ভাইব্রেট", "Vibrate");

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

enum class AppThemeMode(val id: String, val titleBn: String, val titleEn: String) {
    SYSTEM("system", "সিস্টেম", "System"),
    LIGHT("light", "লাইট", "Light"),
    DARK("dark", "ডার্ক", "Dark");

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

data class PrayerWindow(
    val prayerType: PrayerType,
    val enabled: Boolean = true,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val modeTarget: SilentModeTarget = SilentModeTarget.SILENT
) {
    val startMinutesOfDay: Int get() = startHour * 60 + startMinute
    val endMinutesOfDay: Int get() = endHour * 60 + endMinute

    val durationMinutes: Int
        get() {
            val diff = endMinutesOfDay - startMinutesOfDay
            return if (diff > 0) diff else diff + 24 * 60
        }

    val isOvernight: Boolean
        get() = endMinutesOfDay <= startMinutesOfDay
}

data class WindowOccurrence(
    val prayerType: PrayerType,
    val startMillis: Long,
    val endMillis: Long,
    val modeTarget: SilentModeTarget
)

data class AppSettings(
    val isBengali: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val masterEnabled: Boolean = true,
    val notifyOnChange: Boolean = true,
    val windows: Map<PrayerType, PrayerWindow> = PrayerType.entries.associateWith { it.defaultWindow() }
)
