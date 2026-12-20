package com.example.ui.components

import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppThemeMode
import com.example.ui.state.MainUiState
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    uiState: MainUiState,
    onToggleMaster: (Boolean) -> Unit,
    onTestSilence: () -> Unit,
    onRestoreNow: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val isBn = uiState.settings.isBengali
    val isTestActive = uiState.testSilentEndMillis > uiState.nowMillis
    val isSilenced = isTestActive || uiState.activeOccurrence != null ||
        uiState.isSilencedByApp || uiState.currentRingerMode != AudioManager.RINGER_MODE_NORMAL

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isBn) "সেটিংস ও অনুমতি" else "Settings & Permissions",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // Master Auto-Silent control (moved from removed top status bar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications_active),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "অটো-সাইলেন্ট চালু" else "Auto-silent enabled",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = uiState.settings.masterEnabled,
                    onCheckedChange = onToggleMaster,
                    modifier = Modifier.testTag("master_switch")
                )
            }

            if (isSilenced) {
                Button(
                    onClick = {
                        onRestoreNow()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restore_now_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_volume_up),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBn) "এখনই রিংটোন চালু করুন" else "Restore Ringtone Now")
                }
            } else {
                FilledTonalButton(
                    onClick = {
                        onTestSilence()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_test_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_arrow),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isBn) "১৫ সেকেন্ড টেস্ট (সাইলেন্ট ও চালু)" else "15s Test (Silence & Restore)")
                }
            }

            HorizontalDivider()

            // Theme selector
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_dark_mode),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isBn) "থিম" else "Theme",
                    style = MaterialTheme.typography.titleSmall,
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

            // Language + Notification toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_language),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "ভাষা" else "Language",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FilterChip(
                    selected = true,
                    onClick = onToggleLanguage,
                    label = { Text(if (isBn) "English" else "বাংলা") },
                    modifier = Modifier.testTag("settings_language_button")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notifications),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "সাইলেন্ট/রিংটোন নোটিফিকেশন" else "Status notifications",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = uiState.settings.notifyOnChange,
                    onCheckedChange = onToggleNotify,
                    modifier = Modifier.testTag("settings_notify_switch")
                )
            }

            HorizontalDivider()

            Text(
                text = if (isBn) "সঠিক সময়ে কাজের জন্য অনুমতি" else "Required Permissions",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            SheetPermissionRow(
                iconRes = R.drawable.ic_do_not_disturb_on,
                title = if (isBn) "Do Not Disturb অ্যাক্সেস" else "Do Not Disturb Access",
                granted = uiState.hasDndAccess,
                isBengali = isBn,
                testTag = "perm_dnd_button",
                onGrant = onOpenDndSettings
            )
            SheetPermissionRow(
                iconRes = R.drawable.ic_alarm,
                title = if (isBn) "Exact Alarm অনুমতি" else "Exact Alarms",
                granted = uiState.canExactAlarms,
                isBengali = isBn,
                testTag = "perm_alarm_button",
                onGrant = onOpenExactAlarmSettings
            )
            SheetPermissionRow(
                iconRes = R.drawable.ic_notifications,
                title = if (isBn) "নোটিফিকেশন অনুমতি" else "Notifications",
                granted = uiState.hasNotificationPermission,
                isBengali = isBn,
                testTag = "perm_notification_button",
                onGrant = onRequestNotificationPermission
            )
            SheetPermissionRow(
                iconRes = R.drawable.ic_battery_charging,
                title = if (isBn) "ব্যাটারি ব্যাকগ্রাউন্ড (Unrestricted)" else "Unrestricted Battery",
                granted = uiState.isBatteryUnrestricted,
                isBengali = isBn,
                testTag = "perm_battery_button",
                onGrant = onOpenBatterySettings
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SheetPermissionRow(
    @DrawableRes iconRes: Int,
    title: String,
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
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (granted) SuccessGreen else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_circle),
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isBengali) "চালু" else "OK",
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
                Text(if (isBengali) "অনুমতি" else "Allow")
            }
        }
    }
}
