package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DailyPrayerSchedule
import com.example.domain.model.PrayerRule
import com.example.domain.model.SilentModeTarget
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.util.Formatters
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class TimelineDragTarget {
    START,
    END,
    MOVE_WINDOW
}

@Composable
fun SilentWindowRangeControl(
    schedule: DailyPrayerSchedule,
    isBengali: Boolean,
    timeZoneId: String,
    jumuahDurationMinutes: Int,
    onUpdateRule: (PrayerRule) -> Unit,
    onUpdateJumuahDuration: (Int) -> Unit,
    onModeChipClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rule = schedule.rule
    val waqtSpanMinutes = ((schedule.waqtEndMillis - schedule.waqtStartMillis) / 60_000L)
        .toInt()
        .coerceAtLeast(15)

    val delayMin = rule.delayAfterWaqtMinutes.coerceIn(0, (waqtSpanMinutes - 5).coerceAtLeast(0))
    val durationMin = if (schedule.isJumuah) {
        jumuahDurationMinutes.coerceIn(5, (waqtSpanMinutes - delayMin).coerceAtLeast(5))
    } else {
        rule.durationMinutes.coerceIn(5, (waqtSpanMinutes - delayMin).coerceAtLeast(5))
    }

    val startFraction = (delayMin.toFloat() / waqtSpanMinutes.toFloat()).coerceIn(0f, 0.95f)
    val endFraction = ((delayMin + durationMin).toFloat() / waqtSpanMinutes.toFloat())
        .coerceIn((startFraction + 0.04f).coerceAtMost(1f), 1f)

    val latestRule by rememberUpdatedState(rule)
    val latestDelay by rememberUpdatedState(delayMin)
    val latestDuration by rememberUpdatedState(durationMin)
    val latestSpan by rememberUpdatedState(waqtSpanMinutes)
    val latestIsJumuah by rememberUpdatedState(schedule.isJumuah)
    val latestOnUpdateRule by rememberUpdatedState(onUpdateRule)
    val latestOnUpdateJumuah by rememberUpdatedState(onUpdateJumuahDuration)

    val commitRange: (Int, Int) -> Unit = { newDelay, newDuration ->
        val safeDelay = newDelay.coerceIn(0, (latestSpan - 5).coerceAtLeast(0))
        val safeDuration = newDuration.coerceIn(5, (latestSpan - safeDelay).coerceAtLeast(5))
        if (latestIsJumuah) {
            latestOnUpdateRule(latestRule.copy(delayAfterWaqtMinutes = safeDelay))
            latestOnUpdateJumuah(safeDuration)
        } else {
            latestOnUpdateRule(
                latestRule.copy(
                    delayAfterWaqtMinutes = safeDelay,
                    durationMinutes = safeDuration
                )
            )
        }
    }

    val adjustStartBy: (Int) -> Unit = { deltaMin ->
        val newDelay = (delayMin + deltaMin).coerceIn(0, (delayMin + durationMin - 5).coerceAtLeast(0))
        val appliedDelta = newDelay - delayMin
        val newDuration = (durationMin - appliedDelta).coerceAtLeast(5)
        commitRange(newDelay, newDuration)
    }

    val adjustEndBy: (Int) -> Unit = { deltaMin ->
        val maxDuration = (waqtSpanMinutes - delayMin).coerceAtLeast(5)
        val newDuration = (durationMin + deltaMin).coerceIn(5, maxDuration)
        commitRange(delayMin, newDuration)
    }

    val activeColor = MaterialTheme.colorScheme.primary
    val onActiveColor = MaterialTheme.colorScheme.onPrimary
    val dotMutedColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    val trackBgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Center duration + mode pill
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            shape = CircleShape,
            modifier = Modifier
                .clip(CircleShape)
                .then(
                    if (onModeChipClick != null) {
                        Modifier.clickable(onClick = onModeChipClick)
                    } else {
                        Modifier
                    }
                )
                .testTag("duration_pill_${schedule.prayerType.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (rule.modeTarget == SilentModeTarget.VIBRATE) {
                        Icons.Default.Vibration
                    } else {
                        Icons.Default.NotificationsOff
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = Formatters.formatDurationHoursMinutes(durationMin, isBengali),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Silent Start & End timestamps row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = Formatters.formatTime(schedule.silentStartMillis, isBengali, timeZoneId),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = Formatters.formatTime(schedule.silentEndMillis, isBengali, timeZoneId),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Interactive dotted Waqt timeline: tap or drag on the bar to adjust Start / End / Window
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("timeline_bar_${schedule.prayerType.id}")
                .pointerInput(schedule.prayerType.id) {
                    val padPx = 10.dp.toPx()
                    val handleThresholdPx = 22.dp.toPx()

                    fun xToSnappedMinutes(x: Float): Int {
                        val usable = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val frac = ((x - padPx) / usable).coerceIn(0f, 1f)
                        val rawMin = frac * latestSpan
                        return ((rawMin / 5f).roundToInt() * 5).coerceIn(0, latestSpan)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val usable = (size.width - padPx * 2f).coerceAtLeast(1f)
                        val curDelay = latestDelay
                        val curDuration = latestDuration
                        val curEnd = curDelay + curDuration

                        val curStartX = padPx + usable * (curDelay.toFloat() / latestSpan.toFloat())
                        val curEndX = padPx + usable * (curEnd.toFloat() / latestSpan.toFloat())
                        val downX = down.position.x

                        val distStart = abs(downX - curStartX)
                        val distEnd = abs(downX - curEndX)

                        val dragTarget = when {
                            distStart <= handleThresholdPx && distStart <= distEnd -> TimelineDragTarget.START
                            distEnd <= handleThresholdPx && distEnd < distStart -> TimelineDragTarget.END
                            downX > curStartX + handleThresholdPx && downX < curEndX - handleThresholdPx ->
                                TimelineDragTarget.MOVE_WINDOW
                            distStart <= distEnd -> TimelineDragTarget.START
                            else -> TimelineDragTarget.END
                        }

                        val anchorMinute = xToSnappedMinutes(downX)
                        val anchorDelay = curDelay
                        val anchorDuration = curDuration

                        fun applyPosition(posX: Float, target: TimelineDragTarget) {
                            val targetMin = xToSnappedMinutes(posX)
                            when (target) {
                                TimelineDragTarget.START -> {
                                    val fixedEnd = anchorDelay + anchorDuration
                                    val newDelay = targetMin.coerceIn(0, (fixedEnd - 5).coerceAtLeast(0))
                                    val newDuration = (fixedEnd - newDelay).coerceAtLeast(5)
                                    commitRange(newDelay, newDuration)
                                }
                                TimelineDragTarget.END -> {
                                    val newEnd = targetMin.coerceIn(anchorDelay + 5, latestSpan)
                                    val newDuration = (newEnd - anchorDelay).coerceAtLeast(5)
                                    commitRange(anchorDelay, newDuration)
                                }
                                TimelineDragTarget.MOVE_WINDOW -> {
                                    val delta = targetMin - anchorMinute
                                    val maxDelay = (latestSpan - anchorDuration).coerceAtLeast(0)
                                    val newDelay = (anchorDelay + delta).coerceIn(0, maxDelay)
                                    commitRange(newDelay, anchorDuration)
                                }
                            }
                        }

                        val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                            change.consume()
                        }

                        if (dragStart != null) {
                            applyPosition(dragStart.position.x, dragTarget)
                            horizontalDrag(dragStart.id) { change ->
                                change.consume()
                                applyPosition(change.position.x, dragTarget)
                            }
                        } else {
                            // Tap without dragging: move the closer edge (Start or End) to tapped point
                            val lastChange = currentEvent.changes.firstOrNull { it.id == down.id }
                            val tapUp = lastChange != null && !lastChange.pressed &&
                                abs(lastChange.position.y - down.position.y) < viewConfiguration.touchSlop
                            if (tapUp) {
                                val tapTarget = if (distStart <= distEnd) {
                                    TimelineDragTarget.START
                                } else {
                                    TimelineDragTarget.END
                                }
                                applyPosition(downX, tapTarget)
                            }
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            val padX = 10.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)

            val startX = padX + usableW * startFraction
            val endX = padX + usableW * endFraction

            // Subtle track background
            drawRoundRect(
                color = trackBgColor,
                topLeft = Offset(0f, cy - 11.dp.toPx()),
                size = Size(w, 22.dp.toPx()),
                cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx())
            )

            // Dotted Waqt timeline
            val dotCount = 15
            for (i in 0 until dotCount) {
                val frac = i.toFloat() / (dotCount - 1).toFloat()
                val dx = padX + usableW * frac
                drawCircle(
                    color = if (i == 0 || i == dotCount - 1) activeColor else dotMutedColor,
                    radius = 2.6.dp.toPx(),
                    center = Offset(dx, cy)
                )
            }

            // Highlighted silent window block between startX and endX
            val boxLeft = (startX + 4.dp.toPx()).coerceAtMost(endX - 4.dp.toPx())
            val boxRight = (endX - 4.dp.toPx()).coerceAtLeast(boxLeft + 6.dp.toPx())
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(boxLeft, cy - 9.dp.toPx()),
                size = Size(boxRight - boxLeft, 18.dp.toPx()),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )

            // Dots inside highlighted block
            for (i in 0 until dotCount) {
                val frac = i.toFloat() / (dotCount - 1).toFloat()
                val dx = padX + usableW * frac
                if (dx in (boxLeft + 4.dp.toPx())..(boxRight - 4.dp.toPx())) {
                    drawCircle(
                        color = onActiveColor.copy(alpha = 0.85f),
                        radius = 2.2.dp.toPx(),
                        center = Offset(dx, cy)
                    )
                }
            }

            // Vertical start & end boundary bars + subtle circular touch handles
            val barHalfH = 15.dp.toPx()
            drawLine(
                color = activeColor,
                start = Offset(startX, cy - barHalfH),
                end = Offset(startX, cy + barHalfH),
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = activeColor,
                radius = 4.5.dp.toPx(),
                center = Offset(startX, cy - barHalfH)
            )

            drawLine(
                color = activeColor,
                start = Offset(endX, cy - barHalfH),
                end = Offset(endX, cy + barHalfH),
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = activeColor,
                radius = 4.5.dp.toPx(),
                center = Offset(endX, cy - barHalfH)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // - Start + and - End + pill steppers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RangeStepperPill(
                label = if (isBengali) "শুরু" else "Start",
                canDecrease = delayMin > 0,
                canIncrease = durationMin > 5,
                onDecrease = { adjustStartBy(-5) },
                onIncrease = { adjustStartBy(5) },
                decreaseTag = "start_minus_${schedule.prayerType.id}",
                increaseTag = "start_plus_${schedule.prayerType.id}"
            )

            RangeStepperPill(
                label = if (isBengali) "শেষ" else "End",
                canDecrease = durationMin > 5,
                canIncrease = (delayMin + durationMin) < waqtSpanMinutes,
                onDecrease = { adjustEndBy(-5) },
                onIncrease = { adjustEndBy(5) },
                decreaseTag = "end_minus_${schedule.prayerType.id}",
                increaseTag = "end_plus_${schedule.prayerType.id}"
            )
        }
    }
}

@Composable
private fun RangeStepperPill(
    label: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseTag: String,
    increaseTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canDecrease, onClick = onDecrease)
                    .testTag(decreaseTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "$label -",
                    tint = if (canDecrease) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 2.dp)
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canIncrease, onClick = onIncrease)
                    .testTag(increaseTag)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "$label +",
                    tint = if (canIncrease) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
