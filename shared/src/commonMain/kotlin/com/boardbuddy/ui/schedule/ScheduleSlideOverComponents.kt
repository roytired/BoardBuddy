package com.boardbuddy.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

@Composable
internal fun DateStepperSection(
    label: String,
    dateText: String,
    parsedDate: LocalDate?,
    errorText: String?,
    today: LocalDate,
    onDateTextChange: (String) -> Unit,
    quickPresets: List<Pair<String, LocalDate>> = listOf("Today" to today)
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val base = parsedDate ?: today
                    onDateTextChange(base.minus(1, DateTimeUnit.DAY).toString())
                },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("-1d", maxLines = 1, softWrap = false)
            }

            OutlinedTextField(
                value = dateText,
                onValueChange = onDateTextChange,
                singleLine = true,
                isError = errorText != null,
                placeholder = { Text("YYYY-MM-DD") },
                modifier = Modifier.weight(1f)
            )

            OutlinedButton(
                onClick = {
                    val base = parsedDate ?: today
                    onDateTextChange(base.plus(1, DateTimeUnit.DAY).toString())
                },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("+1d", maxLines = 1, softWrap = false)
            }
        }
        if (quickPresets.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                quickPresets.forEach { (presetLabel, presetDate) ->
                    TextButton(onClick = { onDateTextChange(presetDate.toString()) }) {
                        Text(presetLabel)
                    }
                }
            }
            DateHelperOrErrorText(errorText = errorText, parsedDate = parsedDate)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DateHelperOrErrorText(
                    errorText = errorText,
                    parsedDate = parsedDate,
                    modifier = Modifier.weight(1f)
                )
                quickPresets.firstOrNull()?.let { (presetLabel, presetDate) ->
                    TextButton(onClick = { onDateTextChange(presetDate.toString()) }) {
                        Text(presetLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateHelperOrErrorText(
    errorText: String?,
    parsedDate: LocalDate?,
    modifier: Modifier = Modifier
) {
    if (errorText != null) {
        Text(
            text = errorText,
            color = BoardBuddyColors.Danger,
            fontSize = 12.sp,
            modifier = modifier
        )
    } else if (parsedDate != null) {
        val dayLabel = ScheduleEngine.dayOfWeekFullLabel(ScheduleEngine.isoDayOfWeek(parsedDate))
        Text(
            text = "$dayLabel, ${ScheduleEngine.formatShortDate(parsedDate)}, ${parsedDate.year}",
            style = MaterialTheme.typography.bodyMedium,
            modifier = modifier
        )
    } else if (modifier != Modifier) {
        Spacer(modifier = modifier)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimeRangeNudgeEditor(
    startMinute: Int,
    endMinute: Int,
    errorText: String?,
    onRangeChange: (start: Int, end: Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceMuted,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Time & Duration", style = MaterialTheme.typography.labelLarge)
                val duration = (endMinute - startMinute).coerceAtLeast(0)
                Text(
                    text = "${duration / 60}h ${duration % 60}m",
                    color = BoardBuddyColors.BrandPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }

            // Start & End nudges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NudgeControlBox(
                    label = "Start",
                    valueText = ScheduleEngine.formatMinuteOfDay(startMinute),
                    onMinus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, startDelta = -15)
                        onRangeChange(s, e)
                    },
                    onPlus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, startDelta = 15)
                        onRangeChange(s, e)
                    },
                    modifier = Modifier.weight(1f)
                )
                NudgeControlBox(
                    label = "End",
                    valueText = ScheduleEngine.formatMinuteOfDay(endMinute),
                    onMinus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, endDelta = -15)
                        onRangeChange(s, e)
                    },
                    onPlus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, endDelta = 15)
                        onRangeChange(s, e)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Whole-block shift & quick duration presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val (s, e) = ScheduleEngine.shiftRange(startMinute, endMinute, -15)
                        onRangeChange(s, e)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Shift -15m", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val (s, e) = ScheduleEngine.shiftRange(startMinute, endMinute, 15)
                        onRangeChange(s, e)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Shift +15m", fontSize = 12.sp)
                }

                listOf(
                    "45m" to 45,
                    "1h" to 60,
                    "1.5h" to 90,
                    "2h" to 120
                ).forEach { (label, mins) ->
                    val active = (endMinute - startMinute) == mins
                    FilterChip(
                        selected = active,
                        onClick = {
                            val newEnd = (startMinute + mins).coerceAtMost(1440)
                            val newStart = if (newEnd - startMinute < 15) (newEnd - mins).coerceAtLeast(0) else startMinute
                            onRangeChange(newStart, newEnd)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText,
                    color = BoardBuddyColors.Danger,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun NudgeControlBox(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(label, fontSize = 11.sp, color = BoardBuddyColors.TextMuted)
            Text(valueText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BoardBuddyColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onMinus,
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("-15m", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onPlus,
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+15m", fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
internal fun OverlapWarningBanner(summary: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.WarningSoft,
        border = BorderStroke(1.dp, BoardBuddyColors.WarningBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = BoardBuddyIcons.Warning,
                contentDescription = "Overlap warning",
                tint = BoardBuddyColors.Warning,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Schedule Overlap Detected",
                    color = BoardBuddyColors.Warning,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = summary,
                    color = BoardBuddyColors.Warning,
                    fontSize = 12.sp
                )
            }
        }
    }
}
