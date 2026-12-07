package com.example.domain.model

enum class PrayerType(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val defaultDurationMin: Int,
    val defaultDelayMin: Int
) {
    FAJR("fajr", "ফজর", "Fajr", defaultDurationMin = 25, defaultDelayMin = 0),
    DHUHR("dhuhr", "যোহর", "Dhuhr", defaultDurationMin = 25, defaultDelayMin = 0),
    ASR("asr", "আসর", "Asr", defaultDurationMin = 20, defaultDelayMin = 0),
    MAGHRIB("maghrib", "মাগরিব", "Maghrib", defaultDurationMin = 20, defaultDelayMin = 0),
    ISHA("isha", "এশা", "Isha", defaultDurationMin = 25, defaultDelayMin = 0);

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

enum class CalculationMethod(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutesAfterMaghrib: Int? = null,
    val dhuhrOffsetMin: Int = 0,
    val maghribOffsetMin: Int = 0
) {
    ISLAMIC_FOUNDATION_BD(
        id = "ifb",
        titleBn = "ইসলামিক ফাউন্ডেশন বাংলাদেশ",
        titleEn = "Islamic Foundation Bangladesh",
        fajrAngle = 18.0,
        ishaAngle = 18.0,
        dhuhrOffsetMin = 4,
        maghribOffsetMin = 2
    ),
    KARACHI(
        id = "karachi",
        titleBn = "করাচি বিশ্ববিদ্যালয়",
        titleEn = "University of Islamic Sciences, Karachi",
        fajrAngle = 18.0,
        ishaAngle = 18.0
    ),
    MWL(
        id = "mwl",
        titleBn = "মুসলিম ওয়ার্ল্ড লিগ",
        titleEn = "Muslim World League",
        fajrAngle = 18.0,
        ishaAngle = 17.0
    ),
    UMM_AL_QURA(
        id = "makkah",
        titleBn = "উম্মুল কুরা (মক্কা)",
        titleEn = "Umm al-Qura University, Makkah",
        fajrAngle = 18.5,
        ishaAngle = 0.0,
        ishaMinutesAfterMaghrib = 90
    ),
    ISNA(
        id = "isna",
        titleBn = "ইসনা (উত্তর আমেরিকা)",
        titleEn = "ISNA (North America)",
        fajrAngle = 15.0,
        ishaAngle = 15.0
    ),
    EGYPT(
        id = "egypt",
        titleBn = "মিশরীয় জরিপ কর্তৃপক্ষ",
        titleEn = "Egyptian General Authority",
        fajrAngle = 19.5,
        ishaAngle = 17.5
    );

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

enum class AsrJuristic(val id: String, val titleBn: String, val titleEn: String, val shadowFactor: Int) {
    HANAFI("hanafi", "হানাফি (বাংলাদেশ)", "Hanafi", 2),
    SHAFI("shafi", "শাফেয়ি / মানক", "Shafi'i / Standard", 1);

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

enum class SilentModeTarget(val id: String, val titleBn: String, val titleEn: String) {
    SILENT("silent", "সম্পূর্ণ সাইলেন্ট", "Silent Mode"),
    VIBRATE("vibrate", "ভাইব্রেট মোড", "Vibrate Only");

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

enum class AppThemeMode(val id: String, val titleBn: String, val titleEn: String) {
    SYSTEM("system", "সিস্টেম", "System"),
    LIGHT("light", "লাইট", "Light"),
    DARK("dark", "ডার্ক", "Dark");

    fun displayName(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

data class PrayerRule(
    val enabled: Boolean = true,
    val delayAfterWaqtMinutes: Int = 0,
    val durationMinutes: Int = 25,
    val modeTarget: SilentModeTarget = SilentModeTarget.SILENT
)

data class UserLocation(
    val latitude: Double = 23.8103,
    val longitude: Double = 90.4125,
    val cityNameBn: String = "ঢাকা, বাংলাদেশ",
    val cityNameEn: String = "Dhaka, Bangladesh",
    val timeZoneId: String = "Asia/Dhaka",
    val isGps: Boolean = false
) {
    fun displayName(isBengali: Boolean): String = if (isBengali) cityNameBn else cityNameEn
}

data class AppSettings(
    val isBengali: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val autoSilenceMasterEnabled: Boolean = true,
    val calculationMethod: CalculationMethod = CalculationMethod.ISLAMIC_FOUNDATION_BD,
    val asrJuristic: AsrJuristic = AsrJuristic.HANAFI,
    val jumuahDurationMinutes: Int = 45,
    val notifyOnSilenceAndRestore: Boolean = true,
    val location: UserLocation = UserLocation(),
    val prayerRules: Map<PrayerType, PrayerRule> = PrayerType.entries.associateWith {
        PrayerRule(
            enabled = true,
            delayAfterWaqtMinutes = it.defaultDelayMin,
            durationMinutes = it.defaultDurationMin,
            modeTarget = SilentModeTarget.SILENT
        )
    }
)

data class DailyPrayerSchedule(
    val prayerType: PrayerType,
    val waqtStartMillis: Long,
    val waqtEndMillis: Long,
    val silentStartMillis: Long,
    val silentEndMillis: Long,
    val rule: PrayerRule,
    val isJumuah: Boolean = false
)

data class MosquePlace(
    val id: Long,
    val name: String,
    val distanceMeters: Double,
    val bearingDegrees: Double,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null
)

data class PresetCity(
    val nameBn: String,
    val nameEn: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String
) {
    companion object {
        val CITIES = listOf(
            PresetCity("ঢাকা, বাংলাদেশ", "Dhaka, Bangladesh", 23.8103, 90.4125, "Asia/Dhaka"),
            PresetCity("চট্টগ্রাম, বাংলাদেশ", "Chattogram, Bangladesh", 22.3569, 91.7832, "Asia/Dhaka"),
            PresetCity("সিলেট, বাংলাদেশ", "Sylhet, Bangladesh", 24.8949, 91.8687, "Asia/Dhaka"),
            PresetCity("রাজশাহী, বাংলাদেশ", "Rajshahi, Bangladesh", 24.3745, 88.6042, "Asia/Dhaka"),
            PresetCity("খুলনা, বাংলাদেশ", "Khulna, Bangladesh", 22.8456, 89.5403, "Asia/Dhaka"),
            PresetCity("বরিশাল, বাংলাদেশ", "Barishal, Bangladesh", 22.7010, 90.3535, "Asia/Dhaka"),
            PresetCity("রংপুর, বাংলাদেশ", "Rangpur, Bangladesh", 25.7439, 89.2752, "Asia/Dhaka"),
            PresetCity("ময়মনসিংহ, বাংলাদেশ", "Mymensingh, Bangladesh", 24.7471, 90.4203, "Asia/Dhaka"),
            PresetCity("মক্কা, সৌদি আরব", "Makkah, Saudi Arabia", 21.4225, 39.8262, "Asia/Riyadh"),
            PresetCity("মদিনা, সৌদি আরব", "Madinah, Saudi Arabia", 24.4672, 39.6112, "Asia/Riyadh"),
            PresetCity("লন্ডন, যুক্তরাজ্য", "London, UK", 51.5072, -0.1276, "Europe/London")
        )
    }
}
