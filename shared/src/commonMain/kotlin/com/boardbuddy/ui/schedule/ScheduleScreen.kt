package com.boardbuddy.ui.schedule

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.boardbuddy.ui.components.BoardBuddyButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.boardbuddy.ui.components.BoardBuddyIconButton
import androidx.compose.material3.MaterialTheme
import com.boardbuddy.ui.components.BoardBuddyOutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.boardbuddy.ui.components.BoardBuddyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.Subject
import com.boardbuddy.model.resolveValidSubjectFilter
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.components.BoardBuddyFilterChip
import com.boardbuddy.ui.components.enumOrdinalSaver
import com.boardbuddy.ui.components.localDateSaver
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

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
    subjectsLoaded: Boolean = true,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    modifier: Modifier = Modifier
) {
    val initialWeekStart = remember { ScheduleEngine.weekStartMonday(today) }
    val dateSaver = remember(today) { localDateSaver(today) }
    var weekStart by rememberSaveable(stateSaver = dateSaver) {
        mutableStateOf(initialWeekStart)
    }
    var selectedDate by rememberSaveable(stateSaver = dateSaver) {
        mutableStateOf(today)
    }
    var compactMode by rememberSaveable(
        stateSaver = enumOrdinalSaver(ScheduleCompactMode.DAY)
    ) {
        mutableStateOf(ScheduleCompactMode.DAY)
    }
    var selectedSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCanceledPanel by remember { mutableStateOf(false) }
    val effectiveSubjectId = remember(selectedSubjectId, subjects, subjectsLoaded) {
        if (subjectsLoaded) resolveValidSubjectFilter(selectedSubjectId, subjects) else selectedSubjectId
    }
    LaunchedEffect(subjectsLoaded, selectedSubjectId, effectiveSubjectId) {
        if (subjectsLoaded && selectedSubjectId != effectiveSubjectId) {
            selectedSubjectId = effectiveSubjectId
        }
    }

    val weekEnd = remember(weekStart) { weekStart.plus(6, DateTimeUnit.DAY) }
    val weekDates = remember(weekStart) { ScheduleEngine.weekDates(weekStart) }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val visibleInstances = remember(blocks, overrides, subjectsById, weekStart, weekEnd, effectiveSubjectId) {
        ScheduleEngine.expandRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = weekStart,
            endDate = weekEnd
        ).filter { effectiveSubjectId == null || it.subjectId == effectiveSubjectId }
    }

    val canceledInstances = remember(blocks, overrides, subjectsById, weekStart, weekEnd, effectiveSubjectId) {
        ScheduleEngine.canceledOccurrencesInRange(
            blocks = blocks,
            overrides = overrides,
            subjectsById = subjectsById,
            startDate = weekStart,
            endDate = weekEnd
        ).filter { effectiveSubjectId == null || it.subjectId == effectiveSubjectId }
    }

    LaunchedEffect(canceledInstances.isEmpty()) {
        if (canceledInstances.isEmpty()) {
            showCanceledPanel = false
        }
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
            val onPrevWeek = {
                weekStart = weekStart.minus(7, DateTimeUnit.DAY)
                selectedDate = selectedDate.minus(7, DateTimeUnit.DAY)
            }
            val onJumpToday = {
                weekStart = ScheduleEngine.weekStartMonday(today)
                selectedDate = today
            }
            val onNextWeek = {
                weekStart = weekStart.plus(7, DateTimeUnit.DAY)
                selectedDate = selectedDate.plus(7, DateTimeUnit.DAY)
            }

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

                        NewBlockButton(
                            isCompact = true,
                            onClick = {
                                val targetDate = if (compactMode == ScheduleCompactMode.DAY) selectedDate else today
                                onCreateFromSlot(targetDate, 9 * 60, effectiveSubjectId)
                            }
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        WeekNavigationPager(
                            isCompact = true,
                            onPrevWeek = onPrevWeek,
                            onToday = onJumpToday,
                            onNextWeek = onNextWeek
                        )

                        ScheduleCompactMode.entries.forEach { mode ->
                            BoardBuddyFilterChip(
                                selected = compactMode == mode,
                                onClick = { compactMode = mode },
                                label = { Text(mode.label, maxLines = 1) }
                            )
                        }

                        if (canceledInstances.isNotEmpty()) {
                            BoardBuddyOutlinedButton(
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
                        WeekNavigationPager(
                            isCompact = false,
                            onPrevWeek = onPrevWeek,
                            onToday = onJumpToday,
                            onNextWeek = onNextWeek
                        )

                        if (canceledInstances.isNotEmpty()) {
                            BoardBuddyOutlinedButton(
                                onClick = { showCanceledPanel = !showCanceledPanel },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Canceled (${canceledInstances.size})")
                            }
                        }

                        NewBlockButton(
                            isCompact = false,
                            onClick = { onCreateFromSlot(today, 9 * 60, effectiveSubjectId) }
                        )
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
                            selectedSubjectId = effectiveSubjectId,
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
                            selectedSubjectId = effectiveSubjectId,
                            onSelectSubject = { selectedSubjectId = it }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showCanceledPanel && canceledInstances.isNotEmpty(),
                enter = expandVertically(tween(180, easing = BoardBuddyMotion.EmphasizedDecelerate)) +
                    fadeIn(tween(160, easing = BoardBuddyMotion.EmphasizedDecelerate)),
                exit = shrinkVertically(tween(140, easing = BoardBuddyMotion.EmphasizedAccelerate)) +
                    fadeOut(tween(110, easing = BoardBuddyMotion.EmphasizedAccelerate))
            ) {
                Column {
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
                                    BoardBuddyTextButton(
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
                val gridHeight = SCHEDULE_HOUR_HEIGHT * totalHours

                AnimatedContent(
                    targetState = if (isCompactSchedule) compactMode else null,
                    transitionSpec = {
                        fadeIn(tween(160, easing = BoardBuddyMotion.EmphasizedDecelerate))
                            .togetherWith(fadeOut(tween(100, easing = BoardBuddyMotion.StandardEasing)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "scheduleModeTransition"
                ) { activeCompactMode ->
                    val isCompactWeekScroll = activeCompactMode == ScheduleCompactMode.WEEK
                    val visibleDates = when (activeCompactMode) {
                        ScheduleCompactMode.DAY -> listOf(activeSelectedDate)
                        ScheduleCompactMode.THREE_DAY -> threeDayDates
                        ScheduleCompactMode.WEEK, null -> weekDates
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        if (activeCompactMode == ScheduleCompactMode.DAY) {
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

                            if (isCompactWeekScroll) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(weekHorizontalScroll)
                                ) {
                                    visibleDates.forEach { date ->
                                        ScheduleDayHeaderCell(
                                            date = date,
                                            isToday = date == today,
                                            modifier = Modifier.width(COMPACT_WEEK_DAY_WIDTH)
                                        )
                                    }
                                }
                            } else {
                                visibleDates.forEach { date ->
                                    ScheduleDayHeaderCell(
                                        date = date,
                                        isToday = date == today,
                                        modifier = Modifier.weight(1f)
                                    )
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
                                        .height(SCHEDULE_HOUR_HEIGHT)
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

                        if (isCompactWeekScroll) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(weekHorizontalScroll)
                            ) {
                                visibleDates.forEach { date ->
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
                                            onCreateFromSlot(date, hour * 60, effectiveSubjectId)
                                        },
                                        modifier = Modifier.width(COMPACT_WEEK_DAY_WIDTH)
                                    )
                                }
                            }
                        } else {
                            visibleDates.forEach { date ->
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
                                        onCreateFromSlot(date, hour * 60, effectiveSubjectId)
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
private fun WeekNavigationPager(
    isCompact: Boolean,
    onPrevWeek: () -> Unit,
    onToday: () -> Unit,
    onNextWeek: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BoardBuddyIconButton(
                onClick = onPrevWeek,
                modifier = if (isCompact) Modifier.size(40.dp) else Modifier
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.ChevronLeft,
                    contentDescription = "Previous week",
                    tint = BoardBuddyColors.TextPrimary
                )
            }
            BoardBuddyTextButton(
                onClick = onToday,
                modifier = if (isCompact) Modifier.heightIn(min = 40.dp) else Modifier
            ) {
                Text("Today", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            BoardBuddyIconButton(
                onClick = onNextWeek,
                modifier = if (isCompact) Modifier.size(40.dp) else Modifier
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.ChevronRight,
                    contentDescription = "Next week",
                    tint = BoardBuddyColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun NewBlockButton(
    isCompact: Boolean,
    onClick: () -> Unit
) {
    BoardBuddyButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BoardBuddyColors.BrandPrimary,
            contentColor = BoardBuddyColors.OnBrandPrimary
        ),
        contentPadding = if (isCompact) {
            PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        } else {
            PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        },
        modifier = if (isCompact) Modifier.heightIn(min = 44.dp) else Modifier
    ) {
        Icon(
            imageVector = BoardBuddyIcons.Add,
            contentDescription = null,
            modifier = Modifier.size(if (isCompact) 16.dp else 18.dp)
        )
        Spacer(modifier = Modifier.width(if (isCompact) 6.dp else 8.dp))
        Text("New Block", fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
