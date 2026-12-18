package com.boardbuddy.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
private val GUTTER_WIDTH_WIDE = 68.dp
private val GUTTER_WIDTH_COMPACT = 56.dp
private val COMPACT_WEEK_DAY_WIDTH = 116.dp

private enum class ScheduleCompactMode(val label: String) {
    DAY("Day"),
    THREE_DAY("3-Day"),
    WEEK("Week")
}

/**
 * Interactive Blackboard Ultra schedule workspace supporting recurring classes,
 * one-off blocks, click-to-add empty slots, overlap column layout, canceled session recovery,
 * and adaptive Day / 3-Day / scrollable Week modes on compact screens.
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
    var selectedDate by remember { mutableStateOf(today) }
    var compactMode by remember { mutableStateOf(ScheduleCompactMode.DAY) }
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactSchedule = maxWidth < 620.dp
        val isLargeFont = LocalDensity.current.fontScale >= 1.4f
        val gutterWidth = when {
            !isCompactSchedule -> GUTTER_WIDTH_WIDE
            isLargeFont -> 80.dp
            else -> GUTTER_WIDTH_COMPACT
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BoardBuddyColors.WorkspaceBg)
                .padding(
                    horizontal = if (isCompactSchedule) 14.dp else 28.dp,
                    vertical = if (isCompactSchedule) 12.dp else 22.dp
                )
        ) {
            if (isCompactSchedule) {
                // Compact stacked header with Day / 3-Day / Week switcher
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Schedule",
                                style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                color = BoardBuddyColors.BrandPrimarySoft,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = ScheduleEngine.formatWeekRange(weekStart),
                                    color = BoardBuddyColors.BrandPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val targetDate = if (compactMode == ScheduleCompactMode.DAY) selectedDate else today
                                onCreateFromSlot(targetDate, 9 * 60, selectedSubjectId)
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BoardBuddyColors.BrandPrimary,
                                contentColor = BoardBuddyColors.OnBrandPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(
                                imageVector = BoardBuddyIcons.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Block", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BoardBuddyColors.SurfaceCard,
                            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        weekStart = weekStart.minus(7, DateTimeUnit.DAY)
                                        selectedDate = selectedDate.minus(7, DateTimeUnit.DAY)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = BoardBuddyIcons.ChevronLeft,
                                        contentDescription = "Previous week",
                                        tint = BoardBuddyColors.TextPrimary
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        weekStart = ScheduleEngine.weekStartMonday(today)
                                        selectedDate = today
                                    },
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text("Today", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                                IconButton(
                                    onClick = {
                                        weekStart = weekStart.plus(7, DateTimeUnit.DAY)
                                        selectedDate = selectedDate.plus(7, DateTimeUnit.DAY)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = BoardBuddyIcons.ChevronRight,
                                        contentDescription = "Next week",
                                        tint = BoardBuddyColors.TextPrimary
                                    )
                                }
                            }
                        }

                        ScheduleCompactMode.entries.forEach { mode ->
                            FilterChip(
                                selected = compactMode == mode,
                                onClick = { compactMode = mode },
                                label = { Text(mode.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }

                        if (canceledInstances.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showCanceledPanel = !showCanceledPanel },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text("Canceled (${canceledInstances.size})", maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                // Wide / Desktop Header Row (preserved unchanged)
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
                                IconButton(
                                    onClick = {
                                        weekStart = weekStart.minus(7, DateTimeUnit.DAY)
                                        selectedDate = selectedDate.minus(7, DateTimeUnit.DAY)
                                    }
                                ) {
                                    Icon(
                                        imageVector = BoardBuddyIcons.ChevronLeft,
                                        contentDescription = "Previous week",
                                        tint = BoardBuddyColors.TextPrimary
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        weekStart = ScheduleEngine.weekStartMonday(today)
                                        selectedDate = today
                                    }
                                ) {
                                    Text("Today", fontWeight = FontWeight.SemiBold)
                                }
                                IconButton(
                                    onClick = {
                                        weekStart = weekStart.plus(7, DateTimeUnit.DAY)
                                        selectedDate = selectedDate.plus(7, DateTimeUnit.DAY)
                                    }
                                ) {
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
            }

            if (subjects.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (isCompactSchedule) 8.dp else 12.dp))
                val chipRowModifier = if (isCompactSchedule) {
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                } else {
                    Modifier.fillMaxWidth()
                }
                if (isCompactSchedule) {
                    Row(
                        modifier = chipRowModifier,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubjectFilterChips(
                            subjects = subjects,
                            selectedSubjectId = selectedSubjectId,
                            onSelectSubject = { selectedSubjectId = it }
                        )
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SubjectFilterChips(
                            subjects = subjects,
                            selectedSubjectId = selectedSubjectId,
                            onSelectSubject = { selectedSubjectId = it }
                        )
                    }
                }
            }

            if (showCanceledPanel && canceledInstances.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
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
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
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

            Spacer(modifier = Modifier.height(if (isCompactSchedule) 10.dp else 14.dp))

            // Main Timetable Card
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = BoardBuddyColors.SurfaceCard,
                border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                shadowElevation = 1.dp
            ) {
                val activeSelectedDate = if (selectedDate in weekDates) selectedDate else weekDates.first()
                val threeDayDates = remember(weekDates, activeSelectedDate) {
                    val idx = weekDates.indexOf(activeSelectedDate).coerceIn(0, 4)
                    weekDates.subList(idx, idx + 3)
                }
                val scrollState = rememberScrollState()
                val weekHorizontalScroll = rememberScrollState()
                val totalHours = maxHour - minHour
                val gridHeight = HOUR_HEIGHT * totalHours

                Column(modifier = Modifier.fillMaxSize()) {
                    if (isCompactSchedule && compactMode == ScheduleCompactMode.DAY) {
                        // Compact 7-day strip for single-day selection
                        CompactWeekDayStrip(
                            weekDates = weekDates,
                            selectedDate = activeSelectedDate,
                            today = today,
                            instancesByDate = instancesByDate,
                            onSelectDate = { selectedDate = it }
                        )
                        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    } else {
                        // Sticky Day Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BoardBuddyColors.SurfaceMuted)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(gutterWidth)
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

                            when {
                                isCompactSchedule && compactMode == ScheduleCompactMode.THREE_DAY -> {
                                    threeDayDates.forEach { date ->
                                        ScheduleDayHeaderCell(
                                            date = date,
                                            isToday = date == today,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                isCompactSchedule && compactMode == ScheduleCompactMode.WEEK -> {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(weekHorizontalScroll)
                                    ) {
                                        weekDates.forEach { date ->
                                            ScheduleDayHeaderCell(
                                                date = date,
                                                isToday = date == today,
                                                modifier = Modifier.width(COMPACT_WEEK_DAY_WIDTH)
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    weekDates.forEach { date ->
                                        ScheduleDayHeaderCell(
                                            date = date,
                                            isToday = date == today,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    }

                    // Scrollable Time Grid
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                    ) {
                        // Pinned Left Hour Gutter (always stays visible even when Week scrolls horizontally)
                        Column(
                            modifier = Modifier
                                .width(gutterWidth)
                                .height(gridHeight)
                                .background(BoardBuddyColors.SurfaceMuted)
                        ) {
                            for (hour in minHour until maxHour) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(HOUR_HEIGHT)
                                        .padding(top = 6.dp, end = if (isCompactSchedule) 6.dp else 8.dp),
                                    contentAlignment = Alignment.TopEnd
                                ) {
                                    Text(
                                        text = formatHourLabel(hour),
                                        fontSize = 11.sp,
                                        color = BoardBuddyColors.TextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        when {
                            isCompactSchedule && compactMode == ScheduleCompactMode.DAY -> {
                                ScheduleDayColumn(
                                    date = activeSelectedDate,
                                    dayInstances = instancesByDate[activeSelectedDate].orEmpty(),
                                    today = today,
                                    currentMinute = currentMinute,
                                    minHour = minHour,
                                    maxHour = maxHour,
                                    gridHeight = gridHeight,
                                    onOpenInstance = onOpenInstance,
                                    onCreateSlot = { hour ->
                                        onCreateFromSlot(activeSelectedDate, hour * 60, selectedSubjectId)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            isCompactSchedule && compactMode == ScheduleCompactMode.THREE_DAY -> {
                                threeDayDates.forEach { date ->
                                    ScheduleDayColumn(
                                        date = date,
                                        dayInstances = instancesByDate[date].orEmpty(),
                                        today = today,
                                        currentMinute = currentMinute,
                                        minHour = minHour,
                                        maxHour = maxHour,
                                        gridHeight = gridHeight,
                                        onOpenInstance = onOpenInstance,
                                        onCreateSlot = { hour ->
                                            onCreateFromSlot(date, hour * 60, selectedSubjectId)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            isCompactSchedule && compactMode == ScheduleCompactMode.WEEK -> {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(weekHorizontalScroll)
                                ) {
                                    weekDates.forEach { date ->
                                        ScheduleDayColumn(
                                            date = date,
                                            dayInstances = instancesByDate[date].orEmpty(),
                                            today = today,
                                            currentMinute = currentMinute,
                                            minHour = minHour,
                                            maxHour = maxHour,
                                            gridHeight = gridHeight,
                                            onOpenInstance = onOpenInstance,
                                            onCreateSlot = { hour ->
                                                onCreateFromSlot(date, hour * 60, selectedSubjectId)
                                            },
                                            modifier = Modifier.width(COMPACT_WEEK_DAY_WIDTH)
                                        )
                                    }
                                }
                            }
                            else -> {
                                // Fixed 7-column Mon-Sun grid (>= 720.dp)
                                weekDates.forEach { date ->
                                    ScheduleDayColumn(
                                        date = date,
                                        dayInstances = instancesByDate[date].orEmpty(),
                                        today = today,
                                        currentMinute = currentMinute,
                                        minHour = minHour,
                                        maxHour = maxHour,
                                        gridHeight = gridHeight,
                                        onOpenInstance = onOpenInstance,
                                        onCreateSlot = { hour ->
                                            onCreateFromSlot(date, hour * 60, selectedSubjectId)
                                        },
                                        modifier = Modifier.weight(1f)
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
private fun SubjectFilterChips(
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
private fun CompactWeekDayStrip(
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
                                    !hasBlocks -> androidx.compose.ui.graphics.Color.Transparent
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
private fun ScheduleDayHeaderCell(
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
private fun ScheduleDayColumn(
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
                        .height(HOUR_HEIGHT)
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

private fun formatHourLabel(hour24: Int): String = when {
    hour24 == 0 -> "12 AM"
    hour24 < 12 -> "$hour24 AM"
    hour24 == 12 -> "12 PM"
    else -> "${hour24 - 12} PM"
}
