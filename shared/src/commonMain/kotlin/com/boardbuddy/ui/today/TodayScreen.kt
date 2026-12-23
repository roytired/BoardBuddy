package com.boardbuddy.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.material3.MaterialTheme
import com.boardbuddy.ui.components.BoardBuddyOutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.boardbuddy.ui.components.BoardBuddyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.deadlines.AssignmentRowCard
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.boardBuddyCardPressScale
import kotlinx.datetime.LocalDate

/**
 * Live Blackboard Ultra Activity Stream combining today's resolved schedule (with overrides)
 * and overdue / due-today / upcoming assignments alongside quick-add actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    blocks: List<ScheduleBlock>,
    overrides: List<ScheduleOverride>,
    assignments: List<Assignment>,
    subjects: List<Subject>,
    onOpenScheduleInstance: (ScheduleInstance) -> Unit,
    onOpenAssignment: (String) -> Unit,
    onToggleAssignmentDone: (Assignment) -> Unit,
    onQuickAddAssignment: (dueDate: LocalDate) -> Unit,
    onQuickAddScheduleBlock: (date: LocalDate) -> Unit,
    onQuickAddSubject: () -> Unit,
    onNavigateSchedule: () -> Unit,
    onNavigateDeadlines: () -> Unit,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    modifier: Modifier = Modifier
) {
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val summary = remember(blocks, overrides, assignments, subjectsById, today, currentMinute) {
        AssignmentEngine.buildTodayStream(
            blocks = blocks,
            overrides = overrides,
            assignments = assignments,
            subjectsById = subjectsById,
            today = today,
            currentMinute = currentMinute
        )
    }

    val dayName = ScheduleEngine.dayOfWeekFullLabel(ScheduleEngine.isoDayOfWeek(today))
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBuddyColors.WorkspaceBg)
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = if (isCompact) 16.dp else 32.dp,
                vertical = if (isCompact) 16.dp else 26.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 16.dp else 20.dp)
    ) {
        // Activity Stream Header
        val quickAddButtons: @Composable () -> Unit = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoardBuddyOutlinedButton(
                    onClick = onQuickAddSubject,
                    shape = RoundedCornerShape(8.dp),
                    modifier = if (isCompact) Modifier.heightIn(min = 44.dp) else Modifier
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Subject", maxLines = 1)
                }

                BoardBuddyOutlinedButton(
                    onClick = { onQuickAddScheduleBlock(today) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = if (isCompact) Modifier.heightIn(min = 44.dp) else Modifier
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Class / Block", maxLines = 1)
                }

                BoardBuddyButton(
                    onClick = { onQuickAddAssignment(today) },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BoardBuddyColors.BrandPrimary,
                        contentColor = BoardBuddyColors.OnBrandPrimary
                    ),
                    contentPadding = if (isCompact) {
                        PaddingValues(horizontal = 14.dp, vertical = 10.dp)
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
                    Text("New Assignment", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }

        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$dayName, ${ScheduleEngine.formatShortDate(today)}, ${today.year} • Offline Stream",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                quickAddButtons()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$dayName, ${ScheduleEngine.formatShortDate(today)}, ${today.year} • Offline Activity Stream",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                quickAddButtons()
            }
        }

        // KPI Summary Row (2x2 grid on compact phones, 4-across on wide screens)
        val kpiItems = listOf(
            Triple("Classes Today", summary.todayClasses.size.toString(), BoardBuddyColors.BrandPrimary),
            Triple("Due Today", summary.dueTodayAssignments.size.toString(), BoardBuddyColors.BrandPrimary),
            Triple(
                "Overdue",
                summary.overdueAssignments.size.toString(),
                if (summary.overdueAssignments.isNotEmpty()) BoardBuddyColors.Danger else BoardBuddyColors.TextSecondary
            ),
            Triple("Completed", summary.completedCount.toString(), BoardBuddyColors.Success)
        )
        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                kpiItems.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (label, value, accent) ->
                            TodayKpiCard(
                                label = label,
                                value = value,
                                accent = accent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                kpiItems.forEach { (label, value, accent) ->
                    TodayKpiCard(
                        label = label,
                        value = value,
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Two-Column Activity Stream Body
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useTwoColumns = maxWidth >= 880.dp
            val scheduleSection: @Composable (Modifier) -> Unit = { sectionModifier ->
                TodayScheduleSection(
                    todayClasses = summary.todayClasses,
                    nextClass = summary.nextClass,
                    currentMinute = currentMinute,
                    onOpenScheduleInstance = onOpenScheduleInstance,
                    onQuickAddBlock = { onQuickAddScheduleBlock(today) },
                    onNavigateSchedule = onNavigateSchedule,
                    modifier = sectionModifier
                )
            }
            val deadlinesSection: @Composable (Modifier) -> Unit = { sectionModifier ->
                TodayDeadlinesSection(
                    overdue = summary.overdueAssignments,
                    dueToday = summary.dueTodayAssignments,
                    upcoming = summary.upcomingAssignments,
                    subjectsById = subjectsById,
                    today = today,
                    currentMinute = currentMinute,
                    onOpenAssignment = onOpenAssignment,
                    onToggleDone = onToggleAssignmentDone,
                    onQuickAddAssignment = { onQuickAddAssignment(today) },
                    onNavigateDeadlines = onNavigateDeadlines,
                    modifier = sectionModifier
                )
            }
            if (useTwoColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    scheduleSection(Modifier.weight(1f))
                    deadlinesSection(Modifier.weight(1.15f))
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    scheduleSection(Modifier.fillMaxWidth())
                    deadlinesSection(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun TodayKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = BoardBuddyColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayScheduleSection(
    todayClasses: List<ScheduleInstance>,
    nextClass: ScheduleInstance?,
    currentMinute: Int,
    onOpenScheduleInstance: (ScheduleInstance) -> Unit,
    onQuickAddBlock: () -> Unit,
    onNavigateSchedule: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Schedule,
                        contentDescription = null,
                        tint = BoardBuddyColors.BrandPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Today's Schedule", style = MaterialTheme.typography.titleMedium)
                }
                BoardBuddyTextButton(onClick = onNavigateSchedule) {
                    Text("Full Week")
                }
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            if (todayClasses.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No classes or blocks scheduled today",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Enjoy the open day or add a custom study block.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BoardBuddyOutlinedButton(onClick = onQuickAddBlock, shape = RoundedCornerShape(8.dp)) {
                        Text("Add Today's Block")
                    }
                }
            } else {
                todayClasses.forEach { inst ->
                    val isHappeningNow = currentMinute in inst.startMinute until inst.endMinute
                    val isUpNext = !isHappeningNow && nextClass?.blockId == inst.blockId &&
                        nextClass.originalOccurrenceDate == inst.originalOccurrenceDate
                    TodayClassCard(
                        instance = inst,
                        isHappeningNow = isHappeningNow,
                        isUpNext = isUpNext,
                        onClick = { onOpenScheduleInstance(inst) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayClassCard(
    instance: ScheduleInstance,
    isHappeningNow: Boolean,
    isUpNext: Boolean,
    onClick: () -> Unit
) {
    val isDark = BoardBuddyColors.IsDark
    val accent = remember(instance.colorHex) { SubjectColorPalette.parseHexColor(instance.colorHex) }
    val readableAccent = remember(accent, isDark) {
        SubjectColorPalette.readableOnSurface(accent, isDark)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val baseBorder = if (isHappeningNow) readableAccent else BoardBuddyColors.BorderSubtle
    val borderColor by animateColorAsState(
        targetValue = if (isHovered || isFocused) {
            if (isHappeningNow) readableAccent else readableAccent.copy(alpha = if (isDark) 0.55f else 0.45f)
        } else {
            baseBorder
        },
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "todayClassCardBorder"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .boardBuddyCardPressScale(interactionSource)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = BoardBuddyMotion.tintOnlyIndication(isDark),
                onClick = onClick
            ),
        shape = RoundedCornerShape(8.dp),
        color = if (isHappeningNow) accent.copy(alpha = 0.08f) else BoardBuddyColors.SurfaceMuted,
        border = BorderStroke(
            width = if (isHappeningNow) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ScheduleEngine.formatTimeRange(instance.startMinute, instance.endMinute),
                        color = readableAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isHappeningNow) {
                            StreamTagPill("Now", BoardBuddyColors.BrandPrimarySoft, BoardBuddyColors.BrandPrimary)
                        } else if (isUpNext) {
                            StreamTagPill("Up Next", BoardBuddyColors.SuccessSoft, BoardBuddyColors.Success)
                        }
                        if (instance.isOverridden) {
                            StreamTagPill("Edited", BoardBuddyColors.BrandPrimarySoft, BoardBuddyColors.BrandPrimary)
                        }
                    }
                }

                Text(
                    text = instance.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val meta = listOfNotNull(
                    instance.subjectCode,
                    instance.location.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayDeadlinesSection(
    overdue: List<Assignment>,
    dueToday: List<Assignment>,
    upcoming: List<Assignment>,
    subjectsById: Map<String, Subject>,
    today: LocalDate,
    currentMinute: Int,
    onOpenAssignment: (String) -> Unit,
    onToggleDone: (Assignment) -> Unit,
    onQuickAddAssignment: () -> Unit,
    onNavigateDeadlines: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Deadlines,
                        contentDescription = null,
                        tint = BoardBuddyColors.BrandPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Assignments & Deadlines", style = MaterialTheme.typography.titleMedium)
                }
                BoardBuddyTextButton(onClick = onNavigateDeadlines) {
                    Text("View All")
                }
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            if (overdue.isEmpty() && dueToday.isEmpty() && upcoming.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("You're all caught up!", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "No overdue, due-today, or upcoming deadlines in the next 7 days.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BoardBuddyOutlinedButton(onClick = onQuickAddAssignment, shape = RoundedCornerShape(8.dp)) {
                        Text("Add Assignment")
                    }
                }
            } else {
                val groups = listOf(
                    Triple("Overdue (${overdue.size})", BoardBuddyColors.Danger, overdue),
                    Triple("Due Today (${dueToday.size})", BoardBuddyColors.BrandPrimary, dueToday),
                    Triple("Upcoming (Next 7 Days • ${upcoming.size})", BoardBuddyColors.TextSecondary, upcoming)
                )
                groups.forEach { (label, color, items) ->
                    if (items.isNotEmpty()) {
                        DeadlineGroupLabel(label, color)
                        items.forEach { item ->
                            AssignmentRowCard(
                                assignment = item,
                                subject = item.subjectId?.let { subjectsById[it] },
                                today = today,
                                currentMinute = currentMinute,
                                onClick = { onOpenAssignment(item.id) },
                                onToggleDone = { onToggleDone(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeadlineGroupLabel(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun StreamTagPill(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(5.dp)) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
