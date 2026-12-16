package com.boardbuddy.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.PositionedScheduleInstance
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private val HOUR_HEIGHT = 64.dp
private val GUTTER_WIDTH = 68.dp

/**
 * Interactive Blackboard Ultra weekly Mon–Sun schedule workspace supporting recurring classes,
 * one-off blocks, click-to-add empty slots, overlap column layout, and canceled session recovery.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(
    blocks: List<ScheduleBlock>,
    overrides: List<ScheduleOverride>,
    subjects: List<Subject>,
    onOpenInstance: (ScheduleInstance) -> Unit,
    onCreateFromSlot: (date: LocalDate, startMinute: Int, preselectedSubjectId: String?) -> Unit,
    onRestoreOccurrence: (blockId: String, occurrenceDate: LocalDate) -> Unit,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    modifier: Modifier = Modifier
) {
    var weekStart by remember { mutableStateOf(ScheduleEngine.weekStartMonday(today)) }
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }
    var showCanceledPanel by remember { mutableStateOf(false) }

    val weekEnd = remember(weekStart) { weekStart.plus(6, DateTimeUnit.DAY) }
    val weekDates = remember(weekStart) { ScheduleEngine.weekDates(weekStart) }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val visibleInstances = remember(blocks, overrides, subjectsById, weekStart, weekEnd, selectedSubjectId) {
        ScheduleEngine.expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = weekStart,
            endDate = weekEnd
        ).filter { selectedSubjectId == null || it.subjectId == selectedSubjectId }
    }

    val canceledInstances = remember(blocks, overrides, subjectsById, weekStart, weekEnd, selectedSubjectId) {
        ScheduleEngine.canceledOccurrencesInRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = weekStart,
            endDate = weekEnd
        ).filter { selectedSubjectId == null || it.subjectId == selectedSubjectId }
    }

    val minHour = remember(visibleInstances) {
        val earliest = visibleInstances.minOfOrNull { it.startMinute / 60 } ?: 6
        minOf(6, earliest).coerceAtLeast(0)
    }
    val maxHour = remember(visibleInstances) {
        val latest = visibleInstances.maxOfOrNull { (it.endMinute + 59) / 60 } ?: 22
        maxOf(22, latest).coerceAtMost(24)
    }

    val instancesByDate = remember(visibleInstances) {
        visibleInstances.groupBy { it.effectiveDate }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBuddyColors.WorkspaceBg)
            .padding(horizontal = 28.dp, vertical = 22.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Schedule",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Surface(
                        color = BoardBuddyColors.BrandPrimarySoft,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = ScheduleEngine.formatWeekRange(weekStart),
                            color = BoardBuddyColors.BrandPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Click any empty slot to add a class or study block. Click a block to adjust this week or the whole series.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BoardBuddyColors.SurfaceCard,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { weekStart = weekStart.minus(7, DateTimeUnit.DAY) }) {
                            Icon(
                                imageVector = BoardBuddyIcons.ChevronLeft,
                                contentDescription = "Previous week",
                                tint = BoardBuddyColors.TextPrimary
                            )
                        }
                        TextButton(onClick = { weekStart = ScheduleEngine.weekStartMonday(today) }) {
                            Text("Today", fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = { weekStart = weekStart.plus(7, DateTimeUnit.DAY) }) {
                            Icon(
                                imageVector = BoardBuddyIcons.ChevronRight,
                                contentDescription = "Next week",
                                tint = BoardBuddyColors.TextPrimary
                            )
                        }
                    }
                }

                if (canceledInstances.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showCanceledPanel = !showCanceledPanel },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Canceled (${canceledInstances.size})")
                    }
                }

                Button(
                    onClick = {
                        onCreateFromSlot(today, 9 * 60, selectedSubjectId)
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BoardBuddyColors.BrandPrimary,
                        contentColor = BoardBuddyColors.OnBrandPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("New Block", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (subjects.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedSubjectId == null,
                    onClick = { selectedSubjectId = null },
                    label = { Text("All Subjects") },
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
                            selectedSubjectId = if (selected) null else subject.id
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                            )
                        },
                        label = { Text(subject.code) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = swatchColor.copy(alpha = 0.14f),
                            selectedLabelColor = BoardBuddyColors.TextPrimary
                        )
                    )
                }
            }
        }

        if (showCanceledPanel && canceledInstances.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BoardBuddyColors.SurfaceCard,
                border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Canceled Sessions This Week",
                        style = MaterialTheme.typography.labelLarge
                    )
                    canceledInstances.forEach { canceled ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${canceled.title} • ${ScheduleEngine.formatShortDate(canceled.originalOccurrenceDate)} (${ScheduleEngine.formatTimeRange(canceled.startMinute, canceled.endMinute)})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(
                                onClick = {
                                    onRestoreOccurrence(canceled.blockId, canceled.originalOccurrenceDate)
                                }
                            ) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Main Mon–Sun Timetable Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sticky Day Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BoardBuddyColors.SurfaceMuted)
                ) {
                    Box(
                        modifier = Modifier
                            .width(GUTTER_WIDTH)
                            .height(54.dp)
                            .border(width = 0.5.dp, color = BoardBuddyColors.BorderSubtle),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Time",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = BoardBuddyColors.TextMuted
                        )
                    }

                    weekDates.forEach { date ->
                        val isToday = date == today
                        val dayLabel = ScheduleEngine.dayOfWeekShortLabel(ScheduleEngine.isoDayOfWeek(date))
                        Column(
                            modifier = Modifier
                                .weight(1f)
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
                                color = if (isToday) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextSecondary
                            )
                            Text(
                                text = ScheduleEngine.formatShortDate(date),
                                fontSize = 12.sp,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isToday) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextPrimary
                            )
                        }
                    }
                }

                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

                // Scrollable Time Grid
                val scrollState = rememberScrollState()
                val totalHours = maxHour - minHour
                val gridHeight = HOUR_HEIGHT * totalHours

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                ) {
                    // Left Hour Gutter
                    Column(
                        modifier = Modifier
                            .width(GUTTER_WIDTH)
                            .height(gridHeight)
                            .background(BoardBuddyColors.SurfaceMuted)
                    ) {
                        for (hour in minHour until maxHour) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(HOUR_HEIGHT)
                                    .padding(top = 6.dp, end = 8.dp),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Text(
                                    text = formatHourLabel(hour),
                                    fontSize = 11.sp,
                                    color = BoardBuddyColors.TextMuted
                                )
                            }
                        }
                    }

                    // 7 Day Columns
                    weekDates.forEach { date ->
                        val dayInstances = instancesByDate[date].orEmpty()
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
                            modifier = Modifier
                                .weight(1f)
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
                                            .height(HOUR_HEIGHT)
                                            .clickable { onCreateFromSlot(date, hour * 60, selectedSubjectId) }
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
                                val topDp = HOUR_HEIGHT * (startOffsetMinutes / 60f)
                                val heightDp = HOUR_HEIGHT * (durationMinutes / 60f)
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
                                val lineTop = HOUR_HEIGHT * ((currentMinute - minHour * 60) / 60f)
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
                }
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
                    .padding(horizontal = 7.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                    maxLines = if (durationMinutes >= 60) 2 else 1,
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

private fun formatHourLabel(hour24: Int): String = when {
    hour24 == 0 -> "12 AM"
    hour24 < 12 -> "$hour24 AM"
    hour24 == 12 -> "12 PM"
    else -> "${hour24 - 12} PM"
}
