package com.boardbuddy.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.PositionedScheduleInstance
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.theme.BoardBuddyColors
import kotlinx.datetime.LocalDate

internal val SCHEDULE_HOUR_HEIGHT = 64.dp

@Composable
internal fun SubjectFilterChips(
    subjects: List<Subject>,
    selectedSubjectId: String?,
    onSelectSubject: (String?) -> Unit
) {
    FilterChip(
        selected = selectedSubjectId == null,
        onClick = { onSelectSubject(null) },
        label = { Text("All Subjects", maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
            selectedLabelColor = BoardBuddyColors.BrandPrimary
        )
    )
    subjects.forEach { subject ->
        val swatchColor = SubjectColorPalette.parseHexColor(subject.colorHex)
        val selected = selectedSubjectId == subject.id
        FilterChip(
            selected = selected,
            onClick = {
                onSelectSubject(if (selected) null else subject.id)
            },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                )
            },
            label = { Text(subject.code, maxLines = 1) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = swatchColor.copy(alpha = 0.14f),
                selectedLabelColor = BoardBuddyColors.TextPrimary
            )
        )
    }
}

@Composable
internal fun CompactWeekDayStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    instancesByDate: Map<LocalDate, List<ScheduleInstance>>,
    onSelectDate: (LocalDate) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BoardBuddyColors.SurfaceMuted)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        weekDates.forEach { date ->
            val isSelected = date == selectedDate
            val isToday = date == today
            val hasBlocks = !instancesByDate[date].isNullOrEmpty()
            val dayLabel = ScheduleEngine.dayOfWeekShortLabel(ScheduleEngine.isoDayOfWeek(date))

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelectDate(date) },
                shape = RoundedCornerShape(8.dp),
                color = when {
                    isSelected -> BoardBuddyColors.BrandPrimary
                    isToday -> BoardBuddyColors.BrandPrimarySoft
                    else -> BoardBuddyColors.SurfaceCard
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        isSelected -> BoardBuddyColors.BrandPrimary
                        isToday -> BoardBuddyColors.BrandPrimary.copy(alpha = 0.4f)
                        else -> BoardBuddyColors.BorderSubtle
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = dayLabel.take(1),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        color = when {
                            isSelected -> BoardBuddyColors.OnBrandPrimary
                            isToday -> BoardBuddyColors.BrandPrimary
                            else -> BoardBuddyColors.TextSecondary
                        }
                    )
                    Text(
                        text = date.day.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        color = when {
                            isSelected -> BoardBuddyColors.OnBrandPrimary
                            isToday -> BoardBuddyColors.BrandPrimary
                            else -> BoardBuddyColors.TextPrimary
                        }
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !hasBlocks -> Color.Transparent
                                    isSelected -> BoardBuddyColors.OnBrandPrimary
                                    else -> BoardBuddyColors.BrandPrimary
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
internal fun ScheduleDayHeaderCell(
    date: LocalDate,
    isToday: Boolean,
    modifier: Modifier = Modifier
) {
    val dayLabel = ScheduleEngine.dayOfWeekShortLabel(ScheduleEngine.isoDayOfWeek(date))
    Column(
        modifier = modifier
            .height(54.dp)
            .background(
                if (isToday) BoardBuddyColors.BrandPrimarySoft else BoardBuddyColors.SurfaceMuted
            )
            .border(width = 0.5.dp, color = BoardBuddyColors.BorderSubtle),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = dayLabel,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            color = if (isToday) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextSecondary
        )
        Text(
            text = ScheduleEngine.formatShortDate(date),
            fontSize = 12.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (isToday) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextPrimary
        )
    }
}

@Composable
internal fun ScheduleDayColumn(
    date: LocalDate,
    dayInstances: List<ScheduleInstance>,
    today: LocalDate,
    currentMinute: Int,
    minHour: Int,
    maxHour: Int,
    gridHeight: Dp,
    onOpenInstance: (ScheduleInstance) -> Unit,
    onCreateSlot: (hour: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val positioned = remember(dayInstances) {
        ScheduleEngine.computeColumnLayout(dayInstances)
    }
    val overlapKeys = remember(dayInstances) {
        dayInstances.filter { inst ->
            ScheduleEngine.findOverlaps(
                candidateDate = date,
                startMinute = inst.startMinute,
                endMinute = inst.endMinute,
                existingInstances = dayInstances,
                ignoreBlockId = inst.blockId,
                ignoreOriginalDate = inst.originalOccurrenceDate
            ).isNotEmpty()
        }.map { it.blockId to it.originalOccurrenceDate }.toSet()
    }

    BoxWithConstraints(
        modifier = modifier
            .height(gridHeight)
            .background(
                if (date == today) BoardBuddyColors.BrandPrimarySoft.copy(alpha = 0.22f)
                else BoardBuddyColors.SurfaceCard
            )
            .border(width = 0.5.dp, color = BoardBuddyColors.BorderSubtle)
    ) {
        val columnWidth = maxWidth

        // Clickable empty hour slots
        Column(modifier = Modifier.fillMaxSize()) {
            for (hour in minHour until maxHour) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SCHEDULE_HOUR_HEIGHT)
                        .clickable { onCreateSlot(hour) }
                ) {
                    HorizontalDivider(
                        color = BoardBuddyColors.BorderSubtle.copy(alpha = 0.7f),
                        thickness = 0.5.dp
                    )
                }
            }
        }

        // Positioned schedule blocks
        positioned.forEach { item ->
            val inst = item.instance
            val startOffsetMinutes = (inst.startMinute - minHour * 60).coerceAtLeast(0)
            val durationMinutes = (inst.endMinute - inst.startMinute).coerceAtLeast(15)
            val topDp = SCHEDULE_HOUR_HEIGHT * (startOffsetMinutes / 60f)
            val heightDp = SCHEDULE_HOUR_HEIGHT * (durationMinutes / 60f)
            val colWidth = columnWidth / item.totalColumns
            val leftDp = colWidth * item.columnIndex
            val hasOverlap = (inst.blockId to inst.originalOccurrenceDate) in overlapKeys

            ScheduleGridCard(
                positioned = item,
                hasOverlap = hasOverlap,
                onClick = { onOpenInstance(inst) },
                modifier = Modifier
                    .offset(x = leftDp, y = topDp)
                    .width(colWidth)
                    .height(heightDp)
                    .padding(2.dp)
            )
        }

        // Current time indicator across Today's column
        if (date == today && currentMinute in (minHour * 60)..(maxHour * 60)) {
            val lineTop = SCHEDULE_HOUR_HEIGHT * ((currentMinute - minHour * 60) / 60f)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = lineTop - 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(BoardBuddyColors.Danger)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .background(BoardBuddyColors.Danger)
                )
            }
        }
    }
}

@Composable
private fun ScheduleGridCard(
    positioned: PositionedScheduleInstance,
    hasOverlap: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inst = positioned.instance
    val accent = SubjectColorPalette.parseHexColor(inst.colorHex)
    val durationMinutes = inst.endMinute - inst.startMinute

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(
            width = if (hasOverlap) 1.5.dp else 1.dp,
            color = if (hasOverlap) BoardBuddyColors.WarningBorder else accent.copy(alpha = 0.35f)
        ),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(accent.copy(alpha = 0.10f))
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val badgeText = inst.subjectCode ?: if (inst.isRecurring) "Class" else "One-off"
                    Text(
                        text = badgeText,
                        color = SubjectColorPalette.readableOnSurface(accent, BoardBuddyColors.IsDark),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (inst.isOverridden) {
                        Text(
                            text = "Edited",
                            color = BoardBuddyColors.BrandPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (!inst.isRecurring && inst.subjectCode != null) {
                        Text(
                            text = "1x",
                            color = BoardBuddyColors.TextMuted,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text(
                    text = inst.title,
                    color = BoardBuddyColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (durationMinutes >= 90 && inst.location.isBlank()) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (durationMinutes >= 45) {
                    Text(
                        text = ScheduleEngine.formatTimeRange(inst.startMinute, inst.endMinute),
                        color = BoardBuddyColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (durationMinutes >= 60 && inst.location.isNotBlank()) {
                    Text(
                        text = inst.location,
                        color = BoardBuddyColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

internal fun formatHourLabel(hour24: Int): String = when {
    hour24 == 0 -> "12 AM"
    hour24 < 12 -> "$hour24 AM"
    hour24 == 12 -> "12 PM"
    else -> "${hour24 - 12} PM"
}
