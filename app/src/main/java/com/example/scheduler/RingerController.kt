package com.example.scheduler

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.SilentModeTarget

sealed class RingerSwitchResult {
    data object Success : RingerSwitchResult()
    data object FallbackToVibrateNoDnd : RingerSwitchResult()
    data class Failed(val reason: String) : RingerSwitchResult()
}

object RingerController {

    fun hasDndAccess(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun getCurrentRingerMode(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.ringerMode
    }

    fun enterSilentMode(
        context: Context,
        target: SilentModeTarget,
        prayerId: String,
        silentEndMillis: Long,
        settingsRepo: SettingsRepository
    ): RingerSwitchResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val activeState = settingsRepo.getActiveSilentState()
        if (!activeState.isSilencedByApp) {
            val currentMode = am.ringerMode
            val currentFilter = nm.currentInterruptionFilter
            val currentVol = am.getStreamVolume(AudioManager.STREAM_RING)
            settingsRepo.savePreSilenceState(
                ringerMode = currentMode,
                interruptionFilter = currentFilter,
                ringVolume = currentVol,
                activePrayerId = prayerId,
                silentEndMillis = silentEndMillis
            )
        } else {
            settingsRepo.savePreSilenceState(
                ringerMode = activeState.prevRingerMode,
                interruptionFilter = activeState.prevInterruptionFilter,
                ringVolume = activeState.prevRingVolume,
                activePrayerId = prayerId,
                silentEndMillis = silentEndMillis
            )
        }

        return try {
            when (target) {
                SilentModeTarget.SILENT -> {
                    if (hasDndAccess(context)) {
                        am.ringerMode = AudioManager.RINGER_MODE_SILENT
                        RingerSwitchResult.Success
                    } else {
                        am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                        RingerSwitchResult.FallbackToVibrateNoDnd
                    }
                }
                SilentModeTarget.VIBRATE -> {
                    am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    RingerSwitchResult.Success
                }
            }
        } catch (se: SecurityException) {
            RingerSwitchResult.Failed(se.message ?: "DND permission required")
        } catch (e: Exception) {
            RingerSwitchResult.Failed(e.message ?: "Failed to change ringer mode")
        }
    }

    fun restoreRingerMode(
        context: Context,
        settingsRepo: SettingsRepository,
        forceNormal: Boolean = false
    ): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val state = settingsRepo.getActiveSilentState()

        return try {
            if (hasDndAccess(context)) {
                val restoreFilter = if (forceNormal || state.prevInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else {
                    state.prevInterruptionFilter
                }
                if (nm.currentInterruptionFilter != restoreFilter) {
                    nm.setInterruptionFilter(restoreFilter)
                }
            }

            val targetMode = if (forceNormal) {
                AudioManager.RINGER_MODE_NORMAL
            } else {
                when (state.prevRingerMode) {
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                    AudioManager.RINGER_MODE_SILENT -> AudioManager.RINGER_MODE_NORMAL
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
            }

            am.ringerMode = targetMode

            if (targetMode == AudioManager.RINGER_MODE_NORMAL && state.prevRingVolume > 0) {
                val currentVol = am.getStreamVolume(AudioManager.STREAM_RING)
                if (currentVol == 0) {
                    am.setStreamVolume(AudioManager.STREAM_RING, state.prevRingVolume, 0)
                }
            }
            settingsRepo.markRestored()
            true
        } catch (_: SecurityException) {
            settingsRepo.markRestored()
            false
        } catch (_: Exception) {
            settingsRepo.markRestored()
            false
        }
    }
}
