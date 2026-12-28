package com.example.ui.state

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.PrayerType
import com.example.domain.model.PrayerWindow
import com.example.domain.model.SilentModeTarget
import com.example.domain.model.WindowOccurrence
import com.example.domain.prayer.PrayerWindowCalculator
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PrayerAlarmScheduler
import com.example.scheduler.RingerController
import com.example.scheduler.RingerSwitchResult
import com.example.ui.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val nowMillis: Long = System.currentTimeMillis(),
    val activeOccurrence: WindowOccurrence? = null,
    val nextOccurrence: WindowOccurrence? = null,
    val isSilencedByApp: Boolean = false,
    val testSilentEndMillis: Long = 0L,
    val currentRingerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val hasDndAccess: Boolean = false,
    val canExactAlarms: Boolean = true,
    val hasNotificationPermission: Boolean = true,
    val isBatteryUnrestricted: Boolean = true,
    val statusSnackbar: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepo = SettingsRepository(appContext)

    private val _uiState = MutableStateFlow(MainUiState(settings = settingsRepo.getSettingsSnapshot()))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        NotificationHelper.ensureChannel(appContext)
        PrayerAlarmScheduler.reconcileAndReschedule(appContext, settingsRepo)
        refreshSystemStatus()

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                _uiState.update { current ->
                    recompute(current.copy(settings = settings))
                }
            }
        }

        // Lightweight 1-second UI ticker for live countdown and instant UI self-healing
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val activeState = settingsRepo.getActiveSilentState()
                if (activeState.isSilencedByApp &&
                    activeState.activeSilentEndMillis > 0L &&
                    now >= activeState.activeSilentEndMillis
                ) {
                    PrayerAlarmScheduler.reconcileAndReschedule(appContext, settingsRepo)
                }

                val ringer = RingerController.getCurrentRingerMode(appContext)
                _uiState.update { current ->
                    val freshState = settingsRepo.getActiveSilentState()
                    recompute(
                        current.copy(
                            nowMillis = now,
                            currentRingerMode = ringer,
                            isSilencedByApp = freshState.isSilencedByApp,
                            testSilentEndMillis = if (current.testSilentEndMillis > now) current.testSilentEndMillis else 0L
                        )
                    )
                }
                delay(1000L)
            }
        }
    }

    fun refreshSystemStatus() {
        PrayerAlarmScheduler.reconcileAndReschedule(appContext, settingsRepo)
        val hasDnd = RingerController.hasDndAccess(appContext)
        val canExact = PrayerAlarmScheduler.canScheduleExactAlarms(appContext)
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryUnrestricted = pm.isIgnoringBatteryOptimizations(appContext.packageName)
        val activeState = settingsRepo.getActiveSilentState()
        val ringer = RingerController.getCurrentRingerMode(appContext)

        _uiState.update {
            recompute(
                it.copy(
                    nowMillis = System.currentTimeMillis(),
                    hasDndAccess = hasDnd,
                    canExactAlarms = canExact,
                    hasNotificationPermission = hasNotif,
                    isBatteryUnrestricted = batteryUnrestricted,
                    isSilencedByApp = activeState.isSilencedByApp,
                    currentRingerMode = ringer
                )
            )
        }
    }

    private fun recompute(state: MainUiState): MainUiState {
        return state.copy(
            activeOccurrence = PrayerWindowCalculator.findActiveOccurrence(state.nowMillis, state.settings),
            nextOccurrence = PrayerWindowCalculator.findNextUpcomingOccurrence(state.nowMillis, state.settings)
        )
    }

    fun toggleMaster(enabled: Boolean) {
        settingsRepo.updateSettings { it.copy(masterEnabled = enabled) }
        if (!enabled) {
            PrayerAlarmScheduler.rescheduleAllPrayers(appContext, settingsRepo)
        } else {
            PrayerAlarmScheduler.reconcileAndReschedule(appContext, settingsRepo)
        }
    }

    fun toggleLanguage() {
        settingsRepo.updateSettings { it.copy(isBengali = !it.isBengali) }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        settingsRepo.updateSettings { it.copy(themeMode = mode) }
    }

    fun updateNotifyOnChange(enabled: Boolean) {
        settingsRepo.updateSettings { it.copy(notifyOnChange = enabled) }
    }

    fun togglePrayerEnabled(type: PrayerType, enabled: Boolean) {
        updateWindow(type) { it.copy(enabled = enabled) }
    }

    fun togglePrayerMode(type: PrayerType) {
        updateWindow(type) {
            val next = if (it.modeTarget == SilentModeTarget.SILENT) {
                SilentModeTarget.VIBRATE
            } else {
                SilentModeTarget.SILENT
            }
            it.copy(modeTarget = next)
        }
    }

    fun setPrayerStartTime(type: PrayerType, hour: Int, minute: Int) {
        updateWindow(type) { it.copy(startHour = hour, startMinute = minute) }
    }

    fun setPrayerEndTime(type: PrayerType, hour: Int, minute: Int) {
        updateWindow(type) { it.copy(endHour = hour, endMinute = minute) }
    }

    private fun updateWindow(type: PrayerType, transform: (PrayerWindow) -> PrayerWindow) {
        val updated = settingsRepo.updateSettings { settings ->
            val current = settings.windows[type] ?: type.defaultWindow()
            val newMap = settings.windows.toMutableMap().apply {
                put(type, transform(current))
            }
            settings.copy(windows = newMap)
        }
        PrayerAlarmScheduler.rescheduleAllPrayers(appContext, settingsRepo)
        val isBn = updated.isBengali
        val window = updated.windows[type]
        if (window != null && window.enabled && updated.masterEnabled) {
            val startStr = Formatters.formatHourMinute(window.startHour, window.startMinute, isBn)
            val endStr = Formatters.formatHourMinute(window.endHour, window.endMinute, isBn)
            _uiState.update {
                it.copy(
                    statusSnackbar = if (isBn) {
                        "${type.displayName(true)}: $startStr – $endStr সেট হয়েছে"
                    } else {
                        "${type.displayName(false)}: set to $startStr – $endStr"
                    }
                )
            }
        }
    }

    fun startQuickTestSilence(durationSeconds: Int = 15) {
        val isBn = _uiState.value.settings.isBengali
        val endMillis = System.currentTimeMillis() + durationSeconds * 1000L

        PrayerAlarmScheduler.scheduleTestRestore(appContext, durationSeconds)
        val result = RingerController.enterSilentMode(
            context = appContext,
            target = SilentModeTarget.SILENT,
            prayerId = "test",
            silentEndMillis = endMillis,
            settingsRepo = settingsRepo
        )

        if (result is RingerSwitchResult.Failed) {
            PrayerAlarmScheduler.cancelTestRestore(appContext)
            _uiState.update {
                it.copy(
                    statusSnackbar = if (isBn) {
                        "সাইলেন্ট করতে সাইলেন্ট মোড অনুমতি দিন।"
                    } else {
                        "Grant silent mode access first."
                    }
                )
            }
            return
        }

        if (_uiState.value.settings.notifyOnChange) {
            NotificationHelper.showSilencedNotification(
                context = appContext,
                prayerName = if (isBn) "টেস্ট সাইলেন্ট" else "Test Silence",
                endTimeFormatted = Formatters.formatTimeMillis(endMillis, isBn),
                isBengali = isBn
            )
        }

        val msg = when (result) {
            RingerSwitchResult.FallbackToVibrateNoDnd -> if (isBn) {
                "অনুমতি না থাকায় ভাইব্রেট হয়েছে — $durationSeconds সেকেন্ড পর রিংটোন ফিরবে।"
            } else {
                "Vibrate mode on (allow silent access for Silent) — restores in ${durationSeconds}s."
            }
            else -> if (isBn) {
                "সাইলেন্ট চালু হয়েছে — $durationSeconds সেকেন্ড পর রিংটোন চালু হবে।"
            } else {
                "Silenced! Ringtone restores automatically in ${durationSeconds}s."
            }
        }

        _uiState.update {
            it.copy(
                testSilentEndMillis = endMillis,
                isSilencedByApp = true,
                currentRingerMode = RingerController.getCurrentRingerMode(appContext),
                statusSnackbar = msg
            )
        }
    }

    fun restoreRingerNow() {
        val isBn = _uiState.value.settings.isBengali
        PrayerAlarmScheduler.cancelTestRestore(appContext)
        PrayerAlarmScheduler.cancelActiveEndSafety(appContext)
        RingerController.restoreRingerMode(appContext, settingsRepo, forceNormal = true)
        NotificationHelper.cancelSilencedNotification(appContext)
        PrayerAlarmScheduler.rescheduleAllPrayers(appContext, settingsRepo)
        _uiState.update {
            it.copy(
                testSilentEndMillis = 0L,
                isSilencedByApp = false,
                currentRingerMode = RingerController.getCurrentRingerMode(appContext),
                statusSnackbar = if (isBn) "রিংটোন পুনরায় চালু হয়েছে।" else "Ringtone restored."
            )
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(statusSnackbar = null) }
    }
}
