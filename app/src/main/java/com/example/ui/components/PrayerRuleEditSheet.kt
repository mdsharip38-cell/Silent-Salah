package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.example.domain.model.DailyPrayerSchedule
import com.example.domain.model.PrayerRule
import com.example.domain.model.SilentModeTarget
import com.example.ui.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerRuleEditSheet(
    schedule: DailyPrayerSchedule,
    isBengali: Boolean,
    timeZoneId: String,
    jumuahDurationMinutes: Int,
    onUpdateRule: (PrayerRule) -> Unit,
    onUpdateJumuahDuration: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val rule = schedule.rule
    val title = if (schedule.isJumuah) {
        if (isBengali) "জুমুআ (যোহর) সাইলেন্ট সেটিংস" else "Jumu'ah (Dhuhr) Silent Settings"
    } else {
        if (isBengali) {
            "${schedule.prayerType.displayName(true)} সাইলেন্ট সেটিংস"
        } else {
            "${schedule.prayerType.displayName(false)} Silent Settings"
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${Formatters.formatTime(schedule.waqtStartMillis, isBengali, timeZoneId)} → ${Formatters.formatTime(schedule.waqtEndMillis, isBengali, timeZoneId)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isBengali) "এই ওয়াক্তে অটো-সাইলেন্ট" else "Auto-silent for this prayer",
                    style = MaterialTheme.typography.titleMedium
                )
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { onUpdateRule(rule.copy(enabled = it)) },
                    modifier = Modifier.testTag("sheet_rule_enabled_switch")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SilentWindowRangeControl(
                schedule = schedule,
                isBengali = isBengali,
                timeZoneId = timeZoneId,
                jumuahDurationMinutes = jumuahDurationMinutes,
                onUpdateRule = onUpdateRule,
                onUpdateJumuahDuration = onUpdateJumuahDuration
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = if (isBengali) "সাইলেন্ট মোডের ধরন:" else "Audio mode during prayer:",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = rule.modeTarget == SilentModeTarget.SILENT,
                    onClick = { onUpdateRule(rule.copy(modeTarget = SilentModeTarget.SILENT)) },
                    label = { Text(SilentModeTarget.SILENT.displayName(isBengali)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.NotificationsOff,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_mode_silent_chip")
                )
                FilterChip(
                    selected = rule.modeTarget == SilentModeTarget.VIBRATE,
                    onClick = { onUpdateRule(rule.copy(modeTarget = SilentModeTarget.VIBRATE)) },
                    label = { Text(SilentModeTarget.VIBRATE.displayName(isBengali)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Vibration,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_mode_vibrate_chip")
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_done_button")
            ) {
                Text(if (isBengali) "সংরক্ষণ করুন" else "Done")
            }
        }
    }
}
