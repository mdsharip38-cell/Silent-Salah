package com.example.ui.screens

import android.app.TimePickerDialog
import android.media.AudioManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.PrayerType
import com.example.domain.model.PrayerWindow
import com.example.domain.model.SilentModeTarget
import com.example.ui.state.MainUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.util.Formatters

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onTogglePrayerEnabled: (PrayerType, Boolean) -> Unit,
    onTogglePrayerMode: (PrayerType) -> Unit,
    onSetStartTime: (PrayerType, Int, Int) -> Unit,
    onSetEndTime: (PrayerType, Int, Int) -> Unit,
    onRestoreNow: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = uiState.settings.isBengali
    val context = LocalContext.current
    val now = uiState.nowMillis
    val isTestActive = uiState.testSilentEndMillis > now
    val isSilenced = isTestActive || uiState.activeOccurrence != null ||
        uiState.isSilencedByApp || uiState.currentRingerMode != AudioManager.RINGER_MODE_NORMAL

    // Order: Fajr, Dhuhr, Asr, Maghrib, Isha, Jumu'ah, Sleep Time
    val orderedPrayers = PrayerType.entries

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSilenced) {
                item {
                    ActiveSilentRestoreStrip(
                        isBengali = isBn,
                        activeName = when {
                            isTestActive -> if (isBn) "টেস্ট সাইলেন্ট" else "Test Silence"
                            uiState.activeOccurrence != null -> uiState.activeOccurrence.prayerType.displayName(isBn)
                            else -> if (isBn) "সাইলেন্ট মোড চালু" else "Phone is silenced"
                        },
                        endMillis = if (isTestActive) uiState.testSilentEndMillis else (uiState.activeOccurrence?.endMillis ?: 0L),
                        nowMillis = now,
                        onRestoreNow = onRestoreNow
                    )
                }
            }

            if (!uiState.hasDndAccess || !uiState.canExactAlarms || !uiState.isBatteryUnrestricted) {
                item {
                    PermissionWarningCard(
                        isBengali = isBn,
                        hasDndAccess = uiState.hasDndAccess,
                        canExactAlarms = uiState.canExactAlarms,
                        isBatteryUnrestricted = uiState.isBatteryUnrestricted,
                        onOpenDndSettings = onOpenDndSettings,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                        onOpenBatterySettings = onOpenBatterySettings
                    )
                }
            }

            items(orderedPrayers, key = { it.id }) { type ->
                val window = uiState.settings.windows[type] ?: type.defaultWindow()
                val isActive = uiState.activeOccurrence?.prayerType == type
                val isNext = uiState.nextOccurrence?.prayerType == type

                PrayerTimeCard(
                    window = window,
                    isBengali = isBn,
                    masterEnabled = uiState.settings.masterEnabled,
                    isActive = isActive,
                    isNext = isNext,
                    onToggleEnabled = { onTogglePrayerEnabled(type, it) },
                    onToggleMode = { onTogglePrayerMode(type) },
                    onPickStart = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute -> onSetStartTime(type, hour, minute) },
                            window.startHour,
                            window.startMinute,
                            false
                        ).show()
                    },
                    onPickEnd = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute -> onSetEndTime(type, hour, minute) },
                            window.endHour,
                            window.endMinute,
                            false
                        ).show()
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ActiveSilentRestoreStrip(
    isBengali: Boolean,
    activeName: String,
    endMillis: Long,
    nowMillis: Long,
    onRestoreNow: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (endMillis > nowMillis) {
                    Text(
                        text = if (isBengali) {
                            "রিংটোন চালু হতে: ${Formatters.formatCountdown(endMillis - nowMillis, true)}"
                        } else {
                            "Restores in ${Formatters.formatCountdown(endMillis - nowMillis, false)}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onRestoreNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("restore_now_button")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_volume_up),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isBengali) "চালু করুন" else "Restore")
            }
        }
    }
}

@Composable
private fun PermissionWarningCard(
    isBengali: Boolean,
    hasDndAccess: Boolean,
    canExactAlarms: Boolean,
    isBatteryUnrestricted: Boolean,
    onOpenDndSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f)
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning_amber),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isBengali) "সময়মতো কাজ করার জন্য নিচের অনুমতি দিন" else "Grant permissions for exact timing",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            if (!hasDndAccess) {
                PermissionRowItem(
                    text = if (isBengali) "সাইলেন্ট মোড অনুমতি (শুধু রিংটোন সাইলেন্ট)" else "Silent mode access (Notification Policy)",
                    buttonLabel = if (isBengali) "চালু" else "Allow",
                    testTag = "banner_dnd_button",
                    onClick = onOpenDndSettings
                )
            }

            if (!canExactAlarms) {
                PermissionRowItem(
                    text = if (isBengali) "Exact Alarm (ঠিক সময়ে ট্রিগার)" else "Exact Alarm permission",
                    buttonLabel = if (isBengali) "চালু" else "Allow",
                    testTag = "banner_alarm_button",
                    onClick = onOpenExactAlarmSettings
                )
            }

            if (!isBatteryUnrestricted) {
                PermissionRowItem(
                    text = if (isBengali) "ব্যাটারি Unrestricted (ফোন যেন বন্ধ না করে)" else "Set battery to Unrestricted",
                    buttonLabel = if (isBengali) "সেটিংস" else "Open",
                    testTag = "banner_battery_button",
                    onClick = onOpenBatterySettings
                )
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    text: String,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Text(buttonLabel)
        }
    }
}

@Composable
private fun PrayerTimeCard(
    window: PrayerWindow,
    isBengali: Boolean,
    masterEnabled: Boolean,
    isActive: Boolean,
    isNext: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleMode: () -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit
) {
    val active = window.enabled && masterEnabled
    val containerColor = when {
        isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        isNext -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive || isNext) 2.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prayer_card_${window.prayerType.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (window.prayerType.isSleep) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bedtime),
                                contentDescription = null,
                                tint = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = window.prayerType.displayName(isBengali),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (window.prayerType.isFridayOnly) {
                            MiniBadge(
                                text = if (isBengali) "শুক্রবার" else "Friday",
                                container = MaterialTheme.colorScheme.surfaceVariant,
                                content = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (window.prayerType.isSleep) {
                            MiniBadge(
                                text = if (isBengali) "প্রতিদিন" else "Daily",
                                container = MaterialTheme.colorScheme.surfaceVariant,
                                content = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isActive) {
                            MiniBadge(
                                text = if (isBengali) "সাইলেন্ট চলছে" else "Silent Now",
                                container = MaterialTheme.colorScheme.primary,
                                content = MaterialTheme.colorScheme.onPrimary
                            )
                        } else if (isNext) {
                            MiniBadge(
                                text = if (isBengali) "পরবর্তী" else "Next",
                                container = MaterialTheme.colorScheme.secondary,
                                content = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                    }
                    val dur = Formatters.formatDuration(window.durationMinutes, isBengali)
                    val overnightSuffix = if (window.isOvernight) {
                        if (isBengali) " (পরদিন)" else " (next day)"
                    } else {
                        ""
                    }
                    Text(
                        text = if (active) {
                            if (isBengali) "মোট সাইলেন্ট: $dur$overnightSuffix" else "Duration: $dur$overnightSuffix"
                        } else {
                            if (isBengali) "বন্ধ আছে • $dur$overnightSuffix" else "Paused • $dur$overnightSuffix"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Compact Silent / Vibrate toggle button (48dp touch target)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = masterEnabled, onClick = onToggleMode)
                        .testTag("mode_toggle_${window.prayerType.id}")
                ) {
                    Icon(
                        painter = painterResource(
                            if (window.modeTarget == SilentModeTarget.VIBRATE) {
                                R.drawable.ic_vibration
                            } else {
                                R.drawable.ic_notifications_off
                            }
                        ),
                        contentDescription = window.modeTarget.displayName(isBengali),
                        tint = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Switch(
                    checked = window.enabled,
                    enabled = masterEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("switch_${window.prayerType.id}")
                )
            }

            // Explicit Start Time -> End Time pickers (always tappable so users can configure before enabling)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeSlotButton(
                    caption = if (isBengali) "শুরু" else "Start",
                    timeText = Formatters.formatHourMinute(window.startHour, window.startMinute, isBengali),
                    enabled = active,
                    onClick = onPickStart,
                    testTag = "start_time_${window.prayerType.id}",
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )

                TimeSlotButton(
                    caption = if (isBengali) "শেষ" else "End",
                    timeText = Formatters.formatHourMinute(window.endHour, window.endMinute, isBengali),
                    enabled = active,
                    onClick = onPickEnd,
                    testTag = "end_time_${window.prayerType.id}",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TimeSlotButton(
    caption: String,
    timeText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_access_time),
                contentDescription = caption,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MiniBadge(text: String, container: Color, content: Color) {
    Surface(color = container, shape = CircleShape) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
