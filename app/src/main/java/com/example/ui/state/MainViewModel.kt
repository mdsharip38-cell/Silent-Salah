package com.example.ui.state

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.location.LocationService
import com.example.data.network.MosqueFetchResult
import com.example.data.network.MosqueRepository
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrJuristic
import com.example.domain.model.CalculationMethod
import com.example.domain.model.DailyPrayerSchedule
import com.example.domain.model.MosquePlace
import com.example.domain.model.PrayerRule
import com.example.domain.model.PrayerType
import com.example.domain.model.PresetCity
import com.example.domain.model.SilentModeTarget
import com.example.domain.model.UserLocation
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.scheduler.NotificationHelper
import com.example.scheduler.PrayerAlarmScheduler
import com.example.scheduler.RingerController
import com.example.scheduler.RingerSwitchResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

sealed class MosqueUiState {
    data object Idle : MosqueUiState()
    data object Loading : MosqueUiState()
    data class Success(
        val mosques: List<MosquePlace>,
        val radiusMeters: Int,
        val qiblaBearing: Double
    ) : MosqueUiState()
    data class Error(
        val messageBn: String,
        val messageEn: String,
        val radiusMeters: Int
    ) : MosqueUiState()
}

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val nowMillis: Long = System.currentTimeMillis(),
    val todaySchedules: List<DailyPrayerSchedule> = emptyList(),
    val activeSilentSchedule: DailyPrayerSchedule? = null,
    val nextSilentSchedule: DailyPrayerSchedule? = null,
    val currentWaqtSchedule: DailyPrayerSchedule? = null,
    val isSilencedByApp: Boolean = false,
    val testSilentEndMillis: Long = 0L,
    val hasDndAccess: Boolean = false,
    val canExactAlarms: Boolean = true,
    val hasLocationPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val currentRingerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val isRefreshingLocation: Boolean = false,
    val statusSnackbar: String? = null,
    val mosqueRadiusMeters: Int = 2000,
    val mosqueUiState: MosqueUiState = MosqueUiState.Idle,
    val selectedMosqueId: Long? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepo = SettingsRepository(appContext)
    private val locationService = LocationService(appContext)
    private val mosqueRepository = MosqueRepository()

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        NotificationHelper.ensureChannel(appContext)
        refreshSystemStatus()

        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                _uiState.update { current ->
                    recomputeDerived(current.copy(settings = settings))
                }
                PrayerAlarmScheduler.rescheduleAll(appContext, settingsRepo)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _uiState.update { current ->
                    val ringerMode = RingerController.getCurrentRingerMode(appContext)
                    val activeState = settingsRepo.getActiveSilentState()
                    val testEnd = if (current.testSilentEndMillis > now) current.testSilentEndMillis else 0L
                    recomputeDerived(
                        current.copy(
                            nowMillis = now,
                            currentRingerMode = ringerMode,
                            isSilencedByApp = activeState.isSilencedByApp,
                            testSilentEndMillis = testEnd
                        )
                    )
                }
                delay(1000L)
            }
        }
    }

    fun refreshSystemStatus() {
        val hasDnd = RingerController.hasDndAccess(appContext)
        val canExact = PrayerAlarmScheduler.canScheduleExactAlarms(appContext)
        val hasLoc = locationService.hasLocationPermission()
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val ringerMode = RingerController.getCurrentRingerMode(appContext)
        val activeState = settingsRepo.getActiveSilentState()
        val now = System.currentTimeMillis()

        _uiState.update {
            recomputeDerived(
                it.copy(
                    nowMillis = now,
                    hasDndAccess = hasDnd,
                    canExactAlarms = canExact,
                    hasLocationPermission = hasLoc,
                    hasNotificationPermission = hasNotif,
                    currentRingerMode = ringerMode,
                    isSilencedByApp = activeState.isSilencedByApp
                )
            )
        }
    }

    private fun recomputeDerived(state: MainUiState): MainUiState {
        val locationTz = TimeZone.getTimeZone(state.settings.location.timeZoneId)
        val cal = Calendar.getInstance(locationTz).apply { timeInMillis = state.nowMillis }
        val today = PrayerTimeCalculator.buildDailySchedules(cal, state.settings)
        val upcoming = PrayerTimeCalculator.buildUpcomingSchedules(state.nowMillis, state.settings)

        val activeSilent = upcoming.firstOrNull {
            it.rule.enabled && state.settings.autoSilenceMasterEnabled &&
                state.nowMillis in it.silentStartMillis until it.silentEndMillis
        }
        val nextSilent = upcoming.firstOrNull {
            it.rule.enabled && state.settings.autoSilenceMasterEnabled &&
                it.silentStartMillis > state.nowMillis
        }
        val currentWaqt = today.firstOrNull {
            state.nowMillis in it.waqtStartMillis until it.waqtEndMillis
        }

        return state.copy(
            todaySchedules = today,
            activeSilentSchedule = activeSilent,
            nextSilentSchedule = nextSilent,
            currentWaqtSchedule = currentWaqt
        )
    }

    fun toggleMasterAutoSilence(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(autoSilenceMasterEnabled = enabled) }
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(isBengali = !it.isBengali) }
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(themeMode = mode) }
        }
    }

    fun updatePrayerRule(type: PrayerType, transform: (PrayerRule) -> PrayerRule) {
        viewModelScope.launch {
            settingsRepo.updateSettings { settings ->
                val current = settings.prayerRules[type] ?: PrayerRule()
                val updatedMap = settings.prayerRules.toMutableMap().apply {
                    put(type, transform(current))
                }
                settings.copy(prayerRules = updatedMap)
            }
        }
    }

    fun updateJumuahDuration(minutes: Int) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(jumuahDurationMinutes = minutes.coerceIn(20, 90)) }
        }
    }

    fun updateCalculationMethod(method: CalculationMethod) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(calculationMethod = method) }
        }
    }

    fun updateAsrJuristic(asr: AsrJuristic) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(asrJuristic = asr) }
        }
    }

    fun updateNotifyOnChange(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateSettings { it.copy(notifyOnSilenceAndRestore = enabled) }
        }
    }

    fun selectPresetCity(city: PresetCity) {
        viewModelScope.launch {
            settingsRepo.updateSettings {
                it.copy(
                    location = UserLocation(
                        latitude = city.latitude,
                        longitude = city.longitude,
                        cityNameBn = city.nameBn,
                        cityNameEn = city.nameEn,
                        timeZoneId = city.timeZoneId,
                        isGps = false
                    )
                )
            }
            loadNearbyMosques(_uiState.value.mosqueRadiusMeters)
        }
    }

    fun refreshGpsLocation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingLocation = true) }
            val loc = locationService.fetchCurrentLocation()
            val isBn = _uiState.value.settings.isBengali
            if (loc != null) {
                settingsRepo.updateSettings { it.copy(location = loc) }
                _uiState.update {
                    it.copy(
                        isRefreshingLocation = false,
                        statusSnackbar = if (isBn) {
                            "বর্তমান লোকেশন আপডেট হয়েছে: ${loc.cityNameBn}"
                        } else {
                            "Location updated: ${loc.cityNameEn}"
                        }
                    )
                }
                loadNearbyMosques(_uiState.value.mosqueRadiusMeters)
            } else {
                _uiState.update {
                    it.copy(
                        isRefreshingLocation = false,
                        statusSnackbar = if (isBn) {
                            "লোকেশন পাওয়া যায়নি। GPS চালু আছে কিনা দেখুন অথবা শহর নির্বাচন করুন।"
                        } else {
                            "Could not get GPS fix. Enable GPS or choose a city manually."
                        }
                    )
                }
            }
            refreshSystemStatus()
        }
    }

    fun loadNearbyMosques(radiusMeters: Int = _uiState.value.mosqueRadiusMeters) {
        val loc = _uiState.value.settings.location
        val isBn = _uiState.value.settings.isBengali
        val qibla = MosqueRepository.qiblaBearingDegrees(loc.latitude, loc.longitude)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    mosqueRadiusMeters = radiusMeters,
                    mosqueUiState = MosqueUiState.Loading
                )
            }
            when (val res = mosqueRepository.findNearbyMosques(loc.latitude, loc.longitude, radiusMeters, isBn)) {
                is MosqueFetchResult.Success -> {
                    _uiState.update {
                        it.copy(
                            mosqueUiState = MosqueUiState.Success(
                                mosques = res.mosques,
                                radiusMeters = radiusMeters,
                                qiblaBearing = qibla
                            ),
                            selectedMosqueId = res.mosques.firstOrNull()?.id
                        )
                    }
                }
                is MosqueFetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            mosqueUiState = MosqueUiState.Error(
                                messageBn = res.messageBn,
                                messageEn = res.messageEn,
                                radiusMeters = radiusMeters
                            )
                        )
                    }
                }
            }
        }
    }

    fun selectMosque(id: Long) {
        _uiState.update { it.copy(selectedMosqueId = id) }
    }

    fun startQuickTestSilence(durationSeconds: Int = 10) {
        val isBn = _uiState.value.settings.isBengali
        val endMillis = System.currentTimeMillis() + durationSeconds * 1000L
        val result = RingerController.enterSilentMode(
            context = appContext,
            target = SilentModeTarget.SILENT,
            prayerId = "test",
            silentEndMillis = endMillis,
            settingsRepo = settingsRepo
        )

        if (result is RingerSwitchResult.Failed) {
            _uiState.update {
                it.copy(
                    statusSnackbar = if (isBn) {
                        "সাইলেন্ট করতে Do Not Disturb অনুমতি দিন।"
                    } else {
                        "Please grant Do Not Disturb access first."
                    }
                )
            }
            return
        }

        PrayerAlarmScheduler.scheduleTestRestore(appContext, durationSeconds)
        val fmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone(_uiState.value.settings.location.timeZoneId)
        }
        if (_uiState.value.settings.notifyOnSilenceAndRestore) {
            NotificationHelper.showSilencedNotification(
                context = appContext,
                prayerName = if (isBn) "টেস্ট সাইলেন্ট" else "Test Silence",
                endTimeFormatted = fmt.format(Date(endMillis)),
                isBengali = isBn
            )
        }

        val msg = when (result) {
            RingerSwitchResult.FallbackToVibrateNoDnd -> if (isBn) {
                "DND অনুমতি না থাকায় ভাইব্রেট মোড চালু হয়েছে — $durationSeconds সেকেন্ড পর রিংটোন ফিরবে।"
            } else {
                "Switched to Vibrate (grant DND for full Silent) — restoring in ${durationSeconds}s."
            }
            else -> if (isBn) {
                "মোবাইল সাইলেন্ট হয়েছে! $durationSeconds সেকেন্ড পর স্বয়ংক্রিয়ভাবে রিংটোন চালু হবে।"
            } else {
                "Phone silenced! Ringtone will restore automatically in ${durationSeconds}s."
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
        RingerController.restoreRingerMode(appContext, settingsRepo, forceNormal = true)
        NotificationHelper.showRestoredNotification(
            context = appContext,
            prayerName = if (isBn) "নামাজ" else "Prayer",
            isBengali = isBn
        )
        _uiState.update {
            it.copy(
                testSilentEndMillis = 0L,
                isSilencedByApp = false,
                currentRingerMode = RingerController.getCurrentRingerMode(appContext),
                statusSnackbar = if (isBn) "রিংটোন পুনরায় চালু করা হয়েছে।" else "Ringtone restored."
            )
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(statusSnackbar = null) }
    }
}
