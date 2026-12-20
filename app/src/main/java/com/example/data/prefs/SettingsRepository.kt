package com.example.data.prefs

import android.content.Context
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.PrayerType
import com.example.domain.model.PrayerWindow
import com.example.domain.model.SilentModeTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth backed directly by SharedPreferences with synchronous reads/writes
 * so BroadcastReceivers and UI always see identical state with zero DataStore drift.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(getSettingsSnapshot())
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    fun getSettingsSnapshot(): AppSettings {
        val isBengali = prefs.getBoolean(KEY_IS_BENGALI, true)
        val themeId = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.id)
        val masterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, true)
        val notifyOnChange = prefs.getBoolean(KEY_NOTIFY_ON_CHANGE, true)

        val windows = PrayerType.entries.associateWith { type ->
            val enabled = prefs.getBoolean(keyEnabled(type), type.defaultEnabled)
            val startH = prefs.getInt(keyStartHour(type), type.defaultStartHour).coerceIn(0, 23)
            val startM = prefs.getInt(keyStartMin(type), type.defaultStartMinute).coerceIn(0, 59)
            val endH = prefs.getInt(keyEndHour(type), type.defaultEndHour).coerceIn(0, 23)
            val endM = prefs.getInt(keyEndMin(type), type.defaultEndMinute).coerceIn(0, 59)
            val modeId = prefs.getString(keyMode(type), SilentModeTarget.SILENT.id)
            PrayerWindow(
                prayerType = type,
                enabled = enabled,
                startHour = startH,
                startMinute = startM,
                endHour = endH,
                endMinute = endM,
                modeTarget = SilentModeTarget.entries.firstOrNull { it.id == modeId }
                    ?: SilentModeTarget.SILENT
            )
        }

        return AppSettings(
            isBengali = isBengali,
            themeMode = AppThemeMode.entries.firstOrNull { it.id == themeId } ?: AppThemeMode.SYSTEM,
            masterEnabled = masterEnabled,
            notifyOnChange = notifyOnChange,
            windows = windows
        )
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = transform(getSettingsSnapshot())
        prefs.edit().apply {
            putBoolean(KEY_IS_BENGALI, updated.isBengali)
            putString(KEY_THEME_MODE, updated.themeMode.id)
            putBoolean(KEY_MASTER_ENABLED, updated.masterEnabled)
            putBoolean(KEY_NOTIFY_ON_CHANGE, updated.notifyOnChange)
            updated.windows.forEach { (type, w) ->
                putBoolean(keyEnabled(type), w.enabled)
                putInt(keyStartHour(type), w.startHour.coerceIn(0, 23))
                putInt(keyStartMin(type), w.startMinute.coerceIn(0, 59))
                putInt(keyEndHour(type), w.endHour.coerceIn(0, 23))
                putInt(keyEndMin(type), w.endMinute.coerceIn(0, 59))
                putString(keyMode(type), w.modeTarget.id)
            }
            commit()
        }
        _settingsFlow.value = updated
        return updated
    }

    fun savePreSilenceState(
        ringerMode: Int,
        interruptionFilter: Int,
        ringVolume: Int,
        activePrayerId: String,
        silentEndMillis: Long
    ) {
        prefs.edit().apply {
            putBoolean(KEY_IS_SILENCED_BY_APP, true)
            putInt(KEY_PREV_RINGER_MODE, ringerMode)
            putInt(KEY_PREV_INTERRUPTION_FILTER, interruptionFilter)
            putInt(KEY_PREV_RING_VOLUME, ringVolume)
            putString(KEY_ACTIVE_PRAYER_ID, activePrayerId)
            putLong(KEY_ACTIVE_SILENT_END_MILLIS, silentEndMillis)
            commit()
        }
    }

    fun getActiveSilentState(): ActiveSilentState {
        return ActiveSilentState(
            isSilencedByApp = prefs.getBoolean(KEY_IS_SILENCED_BY_APP, false),
            prevRingerMode = prefs.getInt(KEY_PREV_RINGER_MODE, 2),
            prevInterruptionFilter = prefs.getInt(KEY_PREV_INTERRUPTION_FILTER, 1),
            prevRingVolume = prefs.getInt(KEY_PREV_RING_VOLUME, -1),
            activePrayerId = prefs.getString(KEY_ACTIVE_PRAYER_ID, null),
            activeSilentEndMillis = prefs.getLong(KEY_ACTIVE_SILENT_END_MILLIS, 0L)
        )
    }

    fun markRestored() {
        prefs.edit().apply {
            putBoolean(KEY_IS_SILENCED_BY_APP, false)
            putString(KEY_ACTIVE_PRAYER_ID, null)
            putLong(KEY_ACTIVE_SILENT_END_MILLIS, 0L)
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
        private const val PREFS_NAME = "silent_salah_light_prefs"
        private const val KEY_IS_BENGALI = "is_bengali"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_NOTIFY_ON_CHANGE = "notify_on_change"

        private const val KEY_IS_SILENCED_BY_APP = "is_silenced_by_app"
        private const val KEY_PREV_RINGER_MODE = "prev_ringer_mode"
        private const val KEY_PREV_INTERRUPTION_FILTER = "prev_interruption_filter"
        private const val KEY_PREV_RING_VOLUME = "prev_ring_volume"
        private const val KEY_ACTIVE_PRAYER_ID = "active_prayer_id"
        private const val KEY_ACTIVE_SILENT_END_MILLIS = "active_silent_end_millis"

        private fun keyEnabled(type: PrayerType) = "w_${type.id}_enabled"
        private fun keyStartHour(type: PrayerType) = "w_${type.id}_sh"
        private fun keyStartMin(type: PrayerType) = "w_${type.id}_sm"
        private fun keyEndHour(type: PrayerType) = "w_${type.id}_eh"
        private fun keyEndMin(type: PrayerType) = "w_${type.id}_em"
        private fun keyMode(type: PrayerType) = "w_${type.id}_mode"
    }
}
