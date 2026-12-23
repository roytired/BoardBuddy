package com.boardbuddy.ui.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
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
import com.boardbuddy.ui.components.SubjectChipSelector
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.animatePressScaleAsState
import com.boardbuddy.ui.theme.boardBuddyCardPressScale
import kotlinx.datetime.LocalDate

internal val SCHEDULE_HOUR_HEIGHT = 64.dp

@Composable
internal fun SubjectFilterChips(
    subjects: List<Subject>,
    selectedSubjectId: String?,
    onSelectSubject: (String?) -> Unit
) {
    SubjectChipSelector(
        subjects = subjects,
        selectedSubjectId = selectedSubjectId,
        onSelectSubject = { subject ->
            onSelectSubject(if (selectedSubjectId == subject.id) null else subject.id)
        },
        nullOptionLabel = "All Subjects",
        onSelectNull = { onSelectSubject(null) },
        dotSize = 9.dp
    )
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
            val interactionSource = remember { MutableInteractionSource() }
            val scale by animatePressScaleAsState(
                interactionSource = interactionSource,
                pressedScale = 0.96f
            )
            val bgColor by animateColorAsState(
                targetValue = when {
                    isSelected -> BoardBuddyColors.BrandPrimary
                    isToday -> BoardBuddyColors.BrandPrimarySoft
                    else -> BoardBuddyColors.SurfaceCard
                },
                animationSpec = BoardBuddyMotion.fastColorSpec(),
                label = "dayStripBg"
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    isSelected -> BoardBuddyColors.BrandPrimary
                    isToday -> BoardBuddyColors.BrandPrimary.copy(alpha = 0.4f)
                    else -> BoardBuddyColors.BorderSubtle
                },
                animationSpec = BoardBuddyMotion.fastColorSpec(),
                label = "dayStripBorder"
            )
            val labelColor by animateColorAsState(
                targetValue = when {
                    isSelected -> BoardBuddyColors.OnBrandPrimary
                    isToday -> BoardBuddyColors.BrandPrimary
                    else -> BoardBuddyColors.TextSecondary
                },
                animationSpec = BoardBuddyMotion.fastColorSpec(),
                label = "dayStripLabel"
            )
            val numberColor by animateColorAsState(
                targetValue = when {
                    isSelected -> BoardBuddyColors.OnBrandPrimary
                    isToday -> BoardBuddyColors.BrandPrimary
                    else -> BoardBuddyColors.TextPrimary
                },
                animationSpec = BoardBuddyMotion.fastColorSpec(),
                label = "dayStripNumber"
            )

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = BoardBuddyMotion.tintOnlyIndication(BoardBuddyColors.IsDark),
                        onClick = { onSelectDate(date) }
                    ),
                shape = RoundedCornerShape(8.dp),
                color = bgColor,
                border = BorderStroke(width = 1.dp, color = borderColor)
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
                        color = labelColor
                    )
                    Text(
                        text = date.day.toString(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        color = numberColor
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
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = BoardBuddyMotion.tintOnlyIndication(BoardBuddyColors.IsDark),
                            onClick = { onCreateSlot(hour) }
                        )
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
            val hasOverlap = item.totalColumns > 1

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
    val isDark = BoardBuddyColors.IsDark
    val accent = remember(inst.colorHex) { SubjectColorPalette.parseHexColor(inst.colorHex) }
    val readableAccent = remember(accent, isDark) {
        SubjectColorPalette.readableOnSurface(accent, isDark)
    }
    val durationMinutes = inst.endMinute - inst.startMinute
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .boardBuddyCardPressScale(interactionSource)
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = BoardBuddyMotion.tintOnlyIndication(isDark),
                onClick = onClick
            ),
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
                        color = readableAccent,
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
