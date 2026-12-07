package com.example.ui.screens

import android.media.AudioManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DailyPrayerSchedule
import com.example.domain.model.PrayerRule
import com.example.domain.model.PrayerType
import com.example.domain.model.PresetCity
import com.example.domain.model.SilentModeTarget
import com.example.ui.components.LocationPickerDialog
import com.example.ui.components.PrayerRuleEditSheet
import com.example.ui.components.SilentWindowRangeControl
import com.example.ui.state.MainUiState
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.GoldLuminous
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.util.Formatters

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onToggleMaster: (Boolean) -> Unit,
    onUpdateRule: (PrayerType, (PrayerRule) -> PrayerRule) -> Unit,
    onUpdateJumuahDuration: (Int) -> Unit,
    onTestSilence: () -> Unit,
    onRestoreNow: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestLocation: () -> Unit,
    onSelectCity: (PresetCity) -> Unit,
    onNavigateToMosques: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = uiState.settings.isBengali
    val tzId = uiState.settings.location.timeZoneId
    var showLocationDialog by remember { mutableStateOf(false) }
    var editingPrayerType by remember { mutableStateOf<PrayerType?>(null) }

    val editingSchedule = editingPrayerType?.let { type ->
        uiState.todaySchedules.firstOrNull { it.prayerType == type }
    }

    if (showLocationDialog) {
        LocationPickerDialog(
            isBengali = isBn,
            currentLocation = uiState.settings.location,
            onRequestGps = onRequestLocation,
            onSelectCity = onSelectCity,
            onDismiss = { showLocationDialog = false }
        )
    }

    if (editingSchedule != null) {
        PrayerRuleEditSheet(
            schedule = editingSchedule,
            isBengali = isBn,
            timeZoneId = tzId,
            jumuahDurationMinutes = uiState.settings.jumuahDurationMinutes,
            onUpdateRule = { updated -> onUpdateRule(editingSchedule.prayerType) { updated } },
            onUpdateJumuahDuration = onUpdateJumuahDuration,
            onDismiss = { editingPrayerType = null }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HeroStatusCard(
                    uiState = uiState,
                    onLocationClick = { showLocationDialog = true },
                    onTestSilence = onTestSilence,
                    onRestoreNow = onRestoreNow
                )
            }

            if (!uiState.hasDndAccess || !uiState.canExactAlarms) {
                item {
                    PermissionSetupCard(
                        isBengali = isBn,
                        hasDndAccess = uiState.hasDndAccess,
                        canExactAlarms = uiState.canExactAlarms,
                        onOpenDndSettings = onOpenDndSettings,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings
                    )
                }
            }

            item {
                MasterControlRow(
                    isBengali = isBn,
                    masterEnabled = uiState.settings.autoSilenceMasterEnabled,
                    onToggleMaster = onToggleMaster,
                    onOpenMosques = onNavigateToMosques
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "আজকের নামাজ ও সাইলেন্ট সূচি" else "Today's Prayer & Silent Schedule",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "সম্পাদনা করতে ট্যাপ করুন" else "Tap to edit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(uiState.todaySchedules, key = { it.prayerType.id }) { schedule ->
                val isActive = uiState.activeSilentSchedule?.prayerType == schedule.prayerType
                val isNext = uiState.nextSilentSchedule?.prayerType == schedule.prayerType
                val isCurrentWaqt = uiState.currentWaqtSchedule?.prayerType == schedule.prayerType

                PrayerScheduleCard(
                    schedule = schedule,
                    isBengali = isBn,
                    timeZoneId = tzId,
                    jumuahDurationMinutes = uiState.settings.jumuahDurationMinutes,
                    masterEnabled = uiState.settings.autoSilenceMasterEnabled,
                    isCurrentlySilent = isActive,
                    isNextSilent = isNext,
                    isCurrentWaqt = isCurrentWaqt,
                    onToggleEnabled = { enabled ->
                        onUpdateRule(schedule.prayerType) { it.copy(enabled = enabled) }
                    },
                    onUpdateRule = { updated ->
                        onUpdateRule(schedule.prayerType) { updated }
                    },
                    onUpdateJumuahDuration = onUpdateJumuahDuration,
                    onClick = { editingPrayerType = schedule.prayerType }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    uiState: MainUiState,
    onLocationClick: () -> Unit,
    onTestSilence: () -> Unit,
    onRestoreNow: () -> Unit
) {
    val isBn = uiState.settings.isBengali
    val now = uiState.nowMillis
    val isTestActive = uiState.testSilentEndMillis > now
    val activeSlot = uiState.activeSilentSchedule
    val isCurrentlySilenced = isTestActive || activeSlot != null || uiState.isSilencedByApp

    val ringerLabel = when (uiState.currentRingerMode) {
        AudioManager.RINGER_MODE_SILENT -> if (isBn) "সাইলেন্ট মোড" else "Silent Mode"
        AudioManager.RINGER_MODE_VIBRATE -> if (isBn) "ভাইব্রেট মোড" else "Vibrate Mode"
        else -> if (isBn) "রিংটোন চালু" else "Ringtone Active"
    }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(EmeraldDeep)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_mosque_hero_1796653609002),
                contentDescription = if (isBn) "মসজিদের দৃশ্য" else "Mosque courtyard banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC07271E),
                                Color(0xE6082E24)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onLocationClick)
                            .testTag("hero_location_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = GoldLuminous,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = uiState.settings.location.displayName(isBn),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = if (uiState.currentRingerMode == AudioManager.RINGER_MODE_NORMAL) {
                            Color(0xFF1B7F5E).copy(alpha = 0.9f)
                        } else {
                            GoldLuminous.copy(alpha = 0.25f)
                        },
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (uiState.currentRingerMode) {
                                    AudioManager.RINGER_MODE_SILENT -> Icons.Default.NotificationsOff
                                    AudioManager.RINGER_MODE_VIBRATE -> Icons.Default.Vibration
                                    else -> Icons.Default.VolumeUp
                                },
                                contentDescription = null,
                                tint = if (uiState.currentRingerMode == AudioManager.RINGER_MODE_NORMAL) {
                                    Color.White
                                } else {
                                    GoldLuminous
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = ringerLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val subtitle = when {
                        isTestActive -> if (isBn) "টেস্ট সাইলেন্ট সক্রিয় — রিংটোন ফিরতে বাকি" else "Test silence active — restoring ringtone in"
                        activeSlot != null -> {
                            val pName = activeSlot.prayerType.displayName(isBn)
                            if (isBn) "$pName নামাজ চলছে — রিংটোন চালু হতে বাকি" else "$pName prayer active — ringtone restores in"
                        }
                        uiState.nextSilentSchedule != null -> {
                            val pName = uiState.nextSilentSchedule.prayerType.displayName(isBn)
                            if (isBn) "পরবর্তী অটো-সাইলেন্ট: $pName" else "Next auto-silent: $pName"
                        }
                        else -> if (isBn) "অটো-সাইলেন্ট বন্ধ আছে" else "Auto-silent is paused"
                    }

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldLuminous
                    )

                    val targetMillis = when {
                        isTestActive -> uiState.testSilentEndMillis
                        activeSlot != null -> activeSlot.silentEndMillis
                        uiState.nextSilentSchedule != null -> uiState.nextSilentSchedule.silentStartMillis
                        else -> 0L
                    }

                    val countdownText = if (targetMillis > now) {
                        Formatters.formatCountdown(targetMillis - now, isBn)
                    } else {
                        "--:--"
                    }

                    Text(
                        text = countdownText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    uiState.currentWaqtSchedule?.let { waqt ->
                        val waqtRemaining = Formatters.formatCountdown(waqt.waqtEndMillis - now, isBn)
                        val waqtName = waqt.prayerType.displayName(isBn)
                        Text(
                            text = if (isBn) {
                                "চলমান ওয়াক্ত: $waqtName (শেষ হতে বাকি $waqtRemaining)"
                            } else {
                                "Current Waqt: $waqtName ($waqtRemaining left)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isCurrentlySilenced || uiState.currentRingerMode != AudioManager.RINGER_MODE_NORMAL) {
                        Button(
                            onClick = onRestoreNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldLuminous,
                                contentColor = EmeraldDeep
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_ringtone_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBn) "এখনই রিংটোন চালু" else "Restore Ringtone",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onTestSilence,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_test_silence_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBn) "১০ সেকেন্ড টেস্ট" else "10s Quick Test",
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onLocationClick,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                            brush = Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.35f))
                            )
                        ),
                        modifier = Modifier.testTag("change_location_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBn) "লোকেশন" else "Location")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionSetupCard(
    isBengali: Boolean,
    hasDndAccess: Boolean,
    canExactAlarms: Boolean,
    onOpenDndSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isBengali) "স্বয়ংক্রিয় সাইলেন্ট চালু করতে অনুমতি প্রয়োজন" else "Permissions Required for Auto-Silence",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            if (!hasDndAccess) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBengali) {
                            "ফোন সম্পূর্ণ সাইলেন্ট ও রিংটোন রিস্টোর করতে Do Not Disturb অনুমতি দিন।"
                        } else {
                            "Grant Do Not Disturb access to silence and restore ringtone."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenDndSettings,
                        modifier = Modifier.testTag("grant_dnd_button")
                    ) {
                        Text(if (isBengali) "অনুমতি দিন" else "Grant")
                    }
                }
            }

            if (!canExactAlarms) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBengali) {
                            "সঠিক সময়ে নামাজের অ্যালার্ম চালাতে Exact Alarm অনুমতি দিন।"
                        } else {
                            "Allow Exact Alarms for on-time prayer silencing."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenExactAlarmSettings,
                        modifier = Modifier.testTag("grant_exact_alarm_button")
                    ) {
                        Text(if (isBengali) "অনুমতি দিন" else "Allow")
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterControlRow(
    isBengali: Boolean,
    masterEnabled: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onOpenMosques: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (masterEnabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.weight(1.35f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBengali) "অটো-সাইলেন্ট" else "Auto-Silent",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (masterEnabled) {
                            if (isBengali) "সক্রিয় আছে" else "Enabled"
                        } else {
                            if (isBengali) "বন্ধ আছে" else "Paused"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = masterEnabled,
                    onCheckedChange = onToggleMaster,
                    modifier = Modifier.testTag("master_auto_silent_switch")
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            shape = MaterialTheme.shapes.large,
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenMosques)
                .testTag("quick_open_mosques_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mosque,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBengali) "মসজিদ" else "Mosques",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PrayerScheduleCard(
    schedule: DailyPrayerSchedule,
    isBengali: Boolean,
    timeZoneId: String,
    jumuahDurationMinutes: Int,
    masterEnabled: Boolean,
    isCurrentlySilent: Boolean,
    isNextSilent: Boolean,
    isCurrentWaqt: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateRule: (PrayerRule) -> Unit,
    onUpdateJumuahDuration: (Int) -> Unit,
    onClick: () -> Unit
) {
    val activeHighlight = isCurrentlySilent || isNextSilent
    val containerColor = when {
        isCurrentlySilent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
        isNextSilent -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = if (activeHighlight) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("prayer_card_${schedule.prayerType.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Row: Prayer Name + Waqt Start -> End + Toggle Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val prayerTitle = if (schedule.isJumuah) {
                            if (isBengali) "জুমুআ (যোহর)" else "Jumu'ah (Dhuhr)"
                        } else {
                            schedule.prayerType.displayName(isBengali)
                        }
                        Text(
                            text = prayerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        if (isCurrentlySilent) {
                            StatusTag(
                                text = if (isBengali) "সাইলেন্ট চলছে" else "Silent Now",
                                container = MaterialTheme.colorScheme.primary,
                                content = MaterialTheme.colorScheme.onPrimary
                            )
                        } else if (isNextSilent) {
                            StatusTag(
                                text = if (isBengali) "পরবর্তী" else "Next",
                                container = MaterialTheme.colorScheme.secondary,
                                content = MaterialTheme.colorScheme.onSecondary
                            )
                        } else if (isCurrentWaqt) {
                            StatusTag(
                                text = if (isBengali) "চলমান ওয়াক্ত" else "Current",
                                container = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                content = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${Formatters.formatTime(schedule.waqtStartMillis, isBengali, timeZoneId)}  →  ${Formatters.formatTime(schedule.waqtEndMillis, isBengali, timeZoneId)}",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Switch(
                    checked = schedule.rule.enabled,
                    enabled = masterEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("prayer_switch_${schedule.prayerType.id}")
                )
            }

            if (schedule.rule.enabled && masterEnabled) {
                Spacer(modifier = Modifier.height(12.dp))
                SilentWindowRangeControl(
                    schedule = schedule,
                    isBengali = isBengali,
                    timeZoneId = timeZoneId,
                    jumuahDurationMinutes = jumuahDurationMinutes,
                    onUpdateRule = onUpdateRule,
                    onUpdateJumuahDuration = onUpdateJumuahDuration,
                    onModeChipClick = onClick
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isBengali) "অটো-সাইলেন্ট বন্ধ আছে" else "Auto-silent paused",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusTag(text: String, container: Color, content: Color) {
    Surface(
        color = container,
        shape = CircleShape
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
