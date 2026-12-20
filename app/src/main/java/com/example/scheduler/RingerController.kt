package com.example.scheduler

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import com.example.data.prefs.SettingsRepository
import com.example.domain.model.SilentModeTarget
import kotlin.math.roundToInt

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
        val prevMode = if (activeState.isSilencedByApp) activeState.prevRingerMode else am.ringerMode
        val prevFilter = if (activeState.isSilencedByApp) activeState.prevInterruptionFilter else nm.currentInterruptionFilter
        val prevVol = if (activeState.isSilencedByApp) activeState.prevRingVolume else am.getStreamVolume(AudioManager.STREAM_RING)

        settingsRepo.savePreSilenceState(
            ringerMode = prevMode,
            interruptionFilter = prevFilter,
            ringVolume = prevVol,
            activePrayerId = prayerId,
            silentEndMillis = silentEndMillis
        )

        return try {
            when (target) {
                SilentModeTarget.SILENT -> {
                    if (hasDndAccess(context)) {
                        // First ensure normal filter so ringerMode change takes effect cleanly
                        if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE) {
                            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                        }
                        am.ringerMode = AudioManager.RINGER_MODE_SILENT
                        // Some OEM ROMs ignore RINGER_MODE_SILENT unless DND filter is also applied
                        if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                        }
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
            // CRITICAL: Always clear DND interruption filter FIRST on Android 12+ so ringerMode un-mutes reliably
            if (hasDndAccess(context)) {
                val desiredFilter = if (forceNormal ||
                    state.prevInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN ||
                    state.prevInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                    state.prevInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALARMS
                ) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else {
                    state.prevInterruptionFilter
                }
                if (nm.currentInterruptionFilter != desiredFilter) {
                    nm.setInterruptionFilter(desiredFilter)
                }
            }

            val targetMode = if (forceNormal) {
                AudioManager.RINGER_MODE_NORMAL
            } else {
                when (state.prevRingerMode) {
                    AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                    else -> AudioManager.RINGER_MODE_NORMAL
                }
            }

            am.ringerMode = targetMode

            if (targetMode == AudioManager.RINGER_MODE_NORMAL) {
                val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_RING)
                val currentVol = am.getStreamVolume(AudioManager.STREAM_RING)
                if (currentVol == 0) {
                    val restoreVol = when {
                        state.prevRingVolume > 0 -> state.prevRingVolume.coerceAtMost(maxVol)
                        forceNormal -> (maxVol * 0.7f).roundToInt().coerceAtLeast(1)
                        else -> (maxVol * 0.6f).roundToInt().coerceAtLeast(1)
                    }
                    am.setStreamVolume(AudioManager.STREAM_RING, restoreVol, 0)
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
