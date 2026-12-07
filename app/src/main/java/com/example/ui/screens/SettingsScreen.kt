package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode
import com.example.domain.model.AsrJuristic
import com.example.domain.model.CalculationMethod
import com.example.domain.model.PresetCity
import com.example.ui.components.LocationPickerDialog
import com.example.ui.state.MainUiState
import com.example.ui.theme.SuccessGreen
import com.example.ui.util.Formatters
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onToggleLanguage: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectMethod: (CalculationMethod) -> Unit,
    onSelectAsr: (AsrJuristic) -> Unit,
    onUpdateJumuahDuration: (Int) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSelectCity: (PresetCity) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = uiState.settings.isBengali
    var showLocationDialog by remember { mutableStateOf(false) }

    if (showLocationDialog) {
        LocationPickerDialog(
            isBengali = isBn,
            currentLocation = uiState.settings.location,
            onRequestGps = onRequestLocationPermission,
            onSelectCity = onSelectCity,
            onDismiss = { showLocationDialog = false }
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
                Text(
                    text = if (isBn) "অ্যাপ সেটিংস ও অনুমতি" else "Settings & Permissions",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Theme, Language & Notifications
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isBn) "অ্যাপ থিম (Theme)" else "App Theme",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.settings.themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    label = { Text(mode.displayName(isBn)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_chip_${mode.id}")
                                )
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isBn) "ভাষা (Language)" else "Language (ভাষা)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isBn) "বাংলা (সক্রিয়)" else "English (Active)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FilterChip(
                                selected = true,
                                onClick = onToggleLanguage,
                                label = { Text(if (isBn) "English এ পরিবর্তন" else "বাংলায় পরিবর্তন") },
                                modifier = Modifier.testTag("settings_language_button")
                            )
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "সাইলেন্ট ও রিংটোন নোটিফিকেশন" else "Silent & Restore Notifications",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isBn) "ফোন সাইলেন্ট হলে ও রিংটোন চালু হলে জানাবে" else "Notify when silenced and when ringtone restores",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.settings.notifyOnSilenceAndRestore,
                                onCheckedChange = onToggleNotify,
                                modifier = Modifier.testTag("settings_notify_switch")
                            )
                        }
                    }
                }
            }

            // Permissions Status Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isBn) "সিস্টেম অনুমতিসমূহ" else "System Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        PermissionRow(
                            icon = Icons.Default.DoNotDisturbOn,
                            title = if (isBn) "Do Not Disturb অ্যাক্সেস" else "Do Not Disturb Access",
                            subtitle = if (isBn) "স্বয়ংক্রিয় সাইলেন্ট ও রিংটোন রিস্টোরের জন্য জরুরি" else "Required to silence and restore ringer mode",
                            granted = uiState.hasDndAccess,
                            isBengali = isBn,
                            testTag = "perm_dnd_button",
                            onGrant = onOpenDndSettings
                        )
                        HorizontalDivider()
                        PermissionRow(
                            icon = Icons.Default.Alarm,
                            title = if (isBn) "সঠিক সময়ের অ্যালার্ম (Exact Alarm)" else "Exact Alarm Scheduling",
                            subtitle = if (isBn) "ঠিক নামাজের ওয়াক্তে সাইলেন্ট করার জন্য" else "Triggers silent mode at exact prayer time",
                            granted = uiState.canExactAlarms,
                            isBengali = isBn,
                            testTag = "perm_alarm_button",
                            onGrant = onOpenExactAlarmSettings
                        )
                        HorizontalDivider()
                        PermissionRow(
                            icon = Icons.Default.LocationOn,
                            title = if (isBn) "লোকেশন অনুমতি" else "Location Permission",
                            subtitle = if (isBn) "সঠিক ওয়াক্ত ও কাছাকাছি মসজিদ খুঁজতে" else "For local prayer times and nearby mosques",
                            granted = uiState.hasLocationPermission,
                            isBengali = isBn,
                            testTag = "perm_location_button",
                            onGrant = onRequestLocationPermission
                        )
                        HorizontalDivider()
                        PermissionRow(
                            icon = Icons.Default.Notifications,
                            title = if (isBn) "নোটিফিকেশন অনুমতি" else "Notification Permission",
                            subtitle = if (isBn) "সাইলেন্ট ও রিংটোন চালুর সতর্কতা দেখাতে" else "Shows alerts when silent starts and ends",
                            granted = uiState.hasNotificationPermission,
                            isBengali = isBn,
                            testTag = "perm_notification_button",
                            onGrant = onRequestNotificationPermission
                        )
                    }
                }
            }

            // Prayer Calculation & Jumu'ah
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isBn) "হিসাবের পদ্ধতি ও জুমুআ" else "Calculation Method & Jumu'ah",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        val jDurText = Formatters.localizeDigits(
                            uiState.settings.jumuahDurationMinutes.toString(),
                            isBn
                        )
                        Text(
                            text = if (isBn) {
                                "শুক্রবার জুমুআয় সাইলেন্ট সময়কাল: $jDurText মিনিট"
                            } else {
                                "Friday Jumu'ah silent duration: $jDurText min"
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = uiState.settings.jumuahDurationMinutes.toFloat(),
                            onValueChange = {
                                val stepped = (it / 5f).roundToInt() * 5
                                onUpdateJumuahDuration(stepped.coerceIn(20, 90))
                            },
                            valueRange = 20f..90f,
                            steps = 13,
                            modifier = Modifier.testTag("settings_jumuah_slider")
                        )

                        HorizontalDivider()

                        Text(
                            text = if (isBn) "আসরের ওয়াক্ত (মাজহাব)" else "Asr Juristic Method",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AsrJuristic.entries.forEach { asr ->
                                FilterChip(
                                    selected = uiState.settings.asrJuristic == asr,
                                    onClick = { onSelectAsr(asr) },
                                    label = { Text(asr.displayName(isBn)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("asr_chip_${asr.id}")
                                )
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = if (isBn) "নামাজের সময় গণনার মানদণ্ড" else "Calculation Convention",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        CalculationMethod.entries.forEach { method ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMethod(method) }
                                    .padding(vertical = 4.dp)
                                    .testTag("method_row_${method.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = uiState.settings.calculationMethod == method,
                                    onClick = { onSelectMethod(method) }
                                )
                                Text(
                                    text = method.displayName(isBn),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    isBengali: Boolean,
    testTag: String,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isBengali) "চালু" else "Granted",
                    style = MaterialTheme.typography.labelMedium,
                    color = SuccessGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Button(
                onClick = onGrant,
                modifier = Modifier.testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isBengali) "দিন" else "Grant")
            }
        }
    }
}
