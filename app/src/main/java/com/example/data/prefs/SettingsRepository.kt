package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrJuristic
import com.example.domain.model.CalculationMethod
import com.example.domain.model.PrayerRule
import com.example.domain.model.PrayerType
import com.example.domain.model.SilentModeTarget
import com.example.domain.model.UserLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nirob_namaz_settings")

class SettingsRepository(private val context: Context) {

    private val syncPrefs = context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        parseFromPreferences(prefs)
    }

    private fun parseFromPreferences(prefs: Preferences): AppSettings {
        val isBengali = prefs[KEY_IS_BENGALI] ?: true
        val themeId = prefs[KEY_THEME_MODE] ?: AppThemeMode.SYSTEM.id
        val masterEnabled = prefs[KEY_MASTER_ENABLED] ?: true
        val methodId = prefs[KEY_CALC_METHOD] ?: CalculationMethod.ISLAMIC_FOUNDATION_BD.id
        val asrId = prefs[KEY_ASR_JURISTIC] ?: AsrJuristic.HANAFI.id
        val jumuahDuration = prefs[KEY_JUMUAH_DURATION] ?: 45
        val notifyChanges = prefs[KEY_NOTIFY_CHANGES] ?: true
        val lat = prefs[KEY_LAT] ?: 23.8103
        val lon = prefs[KEY_LON] ?: 90.4125
        val cityBn = prefs[KEY_CITY_BN] ?: "ঢাকা, বাংলাদেশ"
        val cityEn = prefs[KEY_CITY_EN] ?: "Dhaka, Bangladesh"
        val tzId = prefs[KEY_TZ_ID] ?: "Asia/Dhaka"
        val isGps = prefs[KEY_IS_GPS] ?: false

        val rules = PrayerType.entries.associateWith { type ->
            val enabled = prefs[booleanPreferencesKey("rule_${type.id}_enabled")] ?: true
            val delay = prefs[intPreferencesKey("rule_${type.id}_delay")] ?: type.defaultDelayMin
            val duration = prefs[intPreferencesKey("rule_${type.id}_duration")] ?: type.defaultDurationMin
            val targetId = prefs[stringPreferencesKey("rule_${type.id}_target")] ?: SilentModeTarget.SILENT.id
            PrayerRule(
                enabled = enabled,
                delayAfterWaqtMinutes = delay,
                durationMinutes = duration,
                modeTarget = SilentModeTarget.entries.firstOrNull { it.id == targetId }
                    ?: SilentModeTarget.SILENT
            )
        }

        return AppSettings(
            isBengali = isBengali,
            themeMode = AppThemeMode.entries.firstOrNull { it.id == themeId } ?: AppThemeMode.SYSTEM,
            autoSilenceMasterEnabled = masterEnabled,
            calculationMethod = CalculationMethod.entries.firstOrNull { it.id == methodId }
                ?: CalculationMethod.ISLAMIC_FOUNDATION_BD,
            asrJuristic = AsrJuristic.entries.firstOrNull { it.id == asrId } ?: AsrJuristic.HANAFI,
            jumuahDurationMinutes = jumuahDuration,
            notifyOnSilenceAndRestore = notifyChanges,
            location = UserLocation(lat, lon, cityBn, cityEn, tzId, isGps),
            prayerRules = rules
        )
    }

    fun getSettingsSnapshot(): AppSettings {
        val isBengali = syncPrefs.getBoolean("is_bengali", true)
        val themeId = syncPrefs.getString("theme_mode", AppThemeMode.SYSTEM.id)
        val masterEnabled = syncPrefs.getBoolean("master_enabled", true)
        val methodId = syncPrefs.getString("calc_method", CalculationMethod.ISLAMIC_FOUNDATION_BD.id)
        val asrId = syncPrefs.getString("asr_juristic", AsrJuristic.HANAFI.id)
        val jumuahDuration = syncPrefs.getInt("jumuah_duration", 45)
        val notifyChanges = syncPrefs.getBoolean("notify_changes", true)
        val lat = java.lang.Double.longBitsToDouble(
            syncPrefs.getLong("lat_bits", java.lang.Double.doubleToRawLongBits(23.8103))
        )
        val lon = java.lang.Double.longBitsToDouble(
            syncPrefs.getLong("lon_bits", java.lang.Double.doubleToRawLongBits(90.4125))
        )
        val cityBn = syncPrefs.getString("city_bn", "ঢাকা, বাংলাদেশ") ?: "ঢাকা, বাংলাদেশ"
        val cityEn = syncPrefs.getString("city_en", "Dhaka, Bangladesh") ?: "Dhaka, Bangladesh"
        val tzId = syncPrefs.getString("tz_id", "Asia/Dhaka") ?: "Asia/Dhaka"
        val isGps = syncPrefs.getBoolean("is_gps", false)

        val rules = PrayerType.entries.associateWith { type ->
            val enabled = syncPrefs.getBoolean("rule_${type.id}_enabled", true)
            val delay = syncPrefs.getInt("rule_${type.id}_delay", type.defaultDelayMin)
            val duration = syncPrefs.getInt("rule_${type.id}_duration", type.defaultDurationMin)
            val targetId = syncPrefs.getString("rule_${type.id}_target", SilentModeTarget.SILENT.id)
            PrayerRule(
                enabled = enabled,
                delayAfterWaqtMinutes = delay,
                durationMinutes = duration,
                modeTarget = SilentModeTarget.entries.firstOrNull { it.id == targetId }
                    ?: SilentModeTarget.SILENT
            )
        }

        return AppSettings(
            isBengali = isBengali,
            themeMode = AppThemeMode.entries.firstOrNull { it.id == themeId } ?: AppThemeMode.SYSTEM,
            autoSilenceMasterEnabled = masterEnabled,
            calculationMethod = CalculationMethod.entries.firstOrNull { it.id == methodId }
                ?: CalculationMethod.ISLAMIC_FOUNDATION_BD,
            asrJuristic = AsrJuristic.entries.firstOrNull { it.id == asrId } ?: AsrJuristic.HANAFI,
            jumuahDurationMinutes = jumuahDuration,
            notifyOnSilenceAndRestore = notifyChanges,
            location = UserLocation(lat, lon, cityBn, cityEn, tzId, isGps),
            prayerRules = rules
        )
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        var updated = getSettingsSnapshot()
        context.dataStore.edit { prefs ->
            val current = parseFromPreferences(prefs)
            updated = transform(current)
            prefs[KEY_IS_BENGALI] = updated.isBengali
            prefs[KEY_THEME_MODE] = updated.themeMode.id
            prefs[KEY_MASTER_ENABLED] = updated.autoSilenceMasterEnabled
            prefs[KEY_CALC_METHOD] = updated.calculationMethod.id
            prefs[KEY_ASR_JURISTIC] = updated.asrJuristic.id
            prefs[KEY_JUMUAH_DURATION] = updated.jumuahDurationMinutes
            prefs[KEY_NOTIFY_CHANGES] = updated.notifyOnSilenceAndRestore
            prefs[KEY_LAT] = updated.location.latitude
            prefs[KEY_LON] = updated.location.longitude
            prefs[KEY_CITY_BN] = updated.location.cityNameBn
            prefs[KEY_CITY_EN] = updated.location.cityNameEn
            prefs[KEY_TZ_ID] = updated.location.timeZoneId
            prefs[KEY_IS_GPS] = updated.location.isGps

            updated.prayerRules.forEach { (type, rule) ->
                prefs[booleanPreferencesKey("rule_${type.id}_enabled")] = rule.enabled
                prefs[intPreferencesKey("rule_${type.id}_delay")] = rule.delayAfterWaqtMinutes
                prefs[intPreferencesKey("rule_${type.id}_duration")] = rule.durationMinutes
                prefs[stringPreferencesKey("rule_${type.id}_target")] = rule.modeTarget.id
            }
        }
        saveSnapshotSync(updated)
    }

    private fun saveSnapshotSync(settings: AppSettings) {
        syncPrefs.edit().apply {
            putBoolean("is_bengali", settings.isBengali)
            putString("theme_mode", settings.themeMode.id)
            putBoolean("master_enabled", settings.autoSilenceMasterEnabled)
            putString("calc_method", settings.calculationMethod.id)
            putString("asr_juristic", settings.asrJuristic.id)
            putInt("jumuah_duration", settings.jumuahDurationMinutes)
            putBoolean("notify_changes", settings.notifyOnSilenceAndRestore)
            putLong("lat_bits", java.lang.Double.doubleToRawLongBits(settings.location.latitude))
            putLong("lon_bits", java.lang.Double.doubleToRawLongBits(settings.location.longitude))
            putString("city_bn", settings.location.cityNameBn)
            putString("city_en", settings.location.cityNameEn)
            putString("tz_id", settings.location.timeZoneId)
            putBoolean("is_gps", settings.location.isGps)
            settings.prayerRules.forEach { (type, rule) ->
                putBoolean("rule_${type.id}_enabled", rule.enabled)
                putInt("rule_${type.id}_delay", rule.delayAfterWaqtMinutes)
                putInt("rule_${type.id}_duration", rule.durationMinutes)
                putString("rule_${type.id}_target", rule.modeTarget.id)
            }
            apply()
        }
    }

    fun savePreSilenceState(
        ringerMode: Int,
        interruptionFilter: Int,
        ringVolume: Int,
        activePrayerId: String,
        silentEndMillis: Long
    ) {
        syncPrefs.edit().apply {
            putBoolean("is_silenced_by_app", true)
            putInt("prev_ringer_mode", ringerMode)
            putInt("prev_interruption_filter", interruptionFilter)
            putInt("prev_ring_volume", ringVolume)
            putString("active_prayer_id", activePrayerId)
            putLong("active_silent_end_millis", silentEndMillis)
            commit()
        }
    }

    fun getActiveSilentState(): ActiveSilentState {
        return ActiveSilentState(
            isSilencedByApp = syncPrefs.getBoolean("is_silenced_by_app", false),
            prevRingerMode = syncPrefs.getInt("prev_ringer_mode", 2),
            prevInterruptionFilter = syncPrefs.getInt("prev_interruption_filter", 1),
            prevRingVolume = syncPrefs.getInt("prev_ring_volume", -1),
            activePrayerId = syncPrefs.getString("active_prayer_id", null),
            activeSilentEndMillis = syncPrefs.getLong("active_silent_end_millis", 0L)
        )
    }

    fun markRestored() {
        syncPrefs.edit().apply {
            putBoolean("is_silenced_by_app", false)
            putString("active_prayer_id", null)
            putLong("active_silent_end_millis", 0L)
            commit()
        }
    }

    data class ActiveSilentState(
        val isSilencedByApp: Boolean,
        val prevRingerMode: Int,
        val prevInterruptionFilter: Int,
        val prevRingVolume: Int,
        val activePrayerId: String?,
        val activeSilentEndMillis: Long
    )

    companion object {
        private const val SYNC_PREFS_NAME = "prayer_scheduler_sync"
        private val KEY_IS_BENGALI = booleanPreferencesKey("is_bengali")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        private val KEY_CALC_METHOD = stringPreferencesKey("calc_method")
        private val KEY_ASR_JURISTIC = stringPreferencesKey("asr_juristic")
        private val KEY_JUMUAH_DURATION = intPreferencesKey("jumuah_duration")
        private val KEY_NOTIFY_CHANGES = booleanPreferencesKey("notify_changes")
        private val KEY_LAT = doublePreferencesKey("lat")
        private val KEY_LON = doublePreferencesKey("lon")
        private val KEY_CITY_BN = stringPreferencesKey("city_bn")
        private val KEY_CITY_EN = stringPreferencesKey("city_en")
        private val KEY_TZ_ID = stringPreferencesKey("tz_id")
        private val KEY_IS_GPS = booleanPreferencesKey("is_gps")
    }
}
