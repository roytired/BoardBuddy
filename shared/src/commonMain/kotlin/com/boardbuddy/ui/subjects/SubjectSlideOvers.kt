package com.boardbuddy.ui.subjects

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.attachments.AttachmentSection
import com.boardbuddy.ui.components.ConfirmDeleteDialog
import com.boardbuddy.ui.components.DetailKeyValueRow
import com.boardbuddy.ui.components.SlideOverNotFoundState
import com.boardbuddy.ui.deadlines.AssignmentRowCard
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.notes.NoteSummaryCard
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.animatePressScaleAsState
import kotlinx.datetime.LocalDate

private enum class SubjectDetailTab(val label: String) {
    OVERVIEW("Overview"),
    SCHEDULE("Schedule"),
    DEADLINES("Deadlines"),
    NOTES("Notes"),
    FILES("Files")
}

/**
 * Layer 1 Blackboard Ultra slide-over displaying course details and inner sections.
 */
@Composable
fun SubjectDetailSlideOver(
    subjectWithStats: SubjectWithStats?,
    blocksForSubject: List<ScheduleBlock>,
    assignmentsForSubject: List<Assignment>,
    notesForSubject: List<Note>,
    attachmentsForSubject: List<Attachment>,
    noteAttachmentCountById: Map<String, Int>,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    resolveAttachmentPath: (Attachment) -> String,
    onClose: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleteConfirmed: (String) -> Unit,
    onAddScheduleBlock: (subjectId: String) -> Unit,
    onEditScheduleBlock: (blockId: String) -> Unit,
    onAddAssignment: (subjectId: String) -> Unit,
    onOpenAssignment: (assignmentId: String) -> Unit,
    onToggleAssignmentDone: (Assignment) -> Unit,
    onAddNote: (subjectId: String) -> Unit,
    onOpenNote: (noteId: String) -> Unit,
    onImportFilesForSubject: suspend (subjectId: String, paths: List<String>) -> List<AttachmentImportOutcome>,
    onOpenLightbox: (Attachment) -> Unit,
    onRemoveAttachmentFromSubject: (subjectId: String, Attachment) -> Unit
) {
    if (subjectWithStats == null) {
        SlideOverNotFoundState(message = "Subject not found.", onClose = onClose)
        return
    }

    val subject = subjectWithStats.subject
    val accentColor = SubjectColorPalette.parseHexColor(subject.colorHex)
    var selectedTab by remember(subject.id) { mutableStateOf(SubjectDetailTab.OVERVIEW) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val hPad = if (isCompact) 16.dp else 24.dp

    Column(modifier = Modifier.fillMaxSize()) {
        // Accent Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(accentColor)
        )

        // Slide-over Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = if (isCompact) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = subject.code,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BoardBuddyOutlinedButton(
                    onClick = { onEdit(subject.id) },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    if (!isCompact) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }

                BoardBuddyIconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = BoardBuddyIcons.Delete,
                        contentDescription = "Delete subject",
                        tint = BoardBuddyColors.Danger
                    )
                }

                BoardBuddyIconButton(onClick = onClose) {
                    Icon(
                        imageVector = BoardBuddyIcons.Close,
                        contentDescription = "Close panel",
                        tint = BoardBuddyColors.TextSecondary
                    )
                }
            }
        }

        // Inner Blackboard Ultra Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = hPad),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SubjectDetailTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val tabInteraction = remember { MutableInteractionSource() }
                val tabScale by animatePressScaleAsState(
                    interactionSource = tabInteraction,
                    pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
                )
                val tabBg by animateColorAsState(
                    targetValue = if (isSelected) BoardBuddyColors.BrandPrimarySoft else Color.Transparent,
                    animationSpec = BoardBuddyMotion.fastColorSpec(),
                    label = "subjectTabBg"
                )
                val tabTextColor by animateColorAsState(
                    targetValue = if (isSelected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextSecondary,
                    animationSpec = BoardBuddyMotion.fastColorSpec(),
                    label = "subjectTabText"
                )
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .graphicsLayer {
                            scaleX = tabScale
                            scaleY = tabScale
                        }
                        .clickable(
                            interactionSource = tabInteraction,
                            indication = BoardBuddyMotion.tintOnlyIndication(BoardBuddyColors.IsDark),
                            onClick = { selectedTab = tab }
                        ),
                    color = tabBg,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = tabTextColor,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        // Tab Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(hPad)
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val direction = targetState.ordinal.compareTo(initialState.ordinal)
                    val enterOffset = if (direction >= 0) 24 else -24
                    val exitOffset = -enterOffset / 2
                    (fadeIn(tween(150, easing = BoardBuddyMotion.EmphasizedDecelerate)) +
                        slideInHorizontally(tween(150, easing = BoardBuddyMotion.EmphasizedDecelerate)) { enterOffset })
                        .togetherWith(
                            fadeOut(tween(100, easing = BoardBuddyMotion.StandardEasing)) +
                                slideOutHorizontally(tween(100, easing = BoardBuddyMotion.StandardEasing)) { exitOffset }
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "subjectDetailTabContent"
            ) { tab ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    when (tab) {
                        SubjectDetailTab.OVERVIEW -> SubjectOverviewTab(subjectWithStats, accentColor)
                        SubjectDetailTab.SCHEDULE -> SubjectScheduleTab(
                            subjectCode = subject.code,
                            blocks = blocksForSubject,
                            onAddBlock = { onAddScheduleBlock(subject.id) },
                            onEditBlock = onEditScheduleBlock
                        )
                        SubjectDetailTab.DEADLINES -> SubjectDeadlinesTab(
                            subject = subject,
                            assignments = assignmentsForSubject,
                            today = today,
                            currentMinute = currentMinute,
                            onAddAssignment = { onAddAssignment(subject.id) },
                            onOpenAssignment = onOpenAssignment,
                            onToggleDone = onToggleAssignmentDone
                        )
                        SubjectDetailTab.NOTES -> SubjectNotesTab(
                            subject = subject,
                            notes = notesForSubject,
                            noteAttachmentCountById = noteAttachmentCountById,
                            onAddNote = { onAddNote(subject.id) },
                            onOpenNote = onOpenNote
                        )
                        SubjectDetailTab.FILES -> SubjectFilesTab(
                            subject = subject,
                            attachments = attachmentsForSubject,
                            resolveAttachmentPath = resolveAttachmentPath,
                            onImportPaths = { paths -> onImportFilesForSubject(subject.id, paths) },
                            onOpenLightbox = onOpenLightbox,
                            onRemoveAttachment = { att -> onRemoveAttachmentFromSubject(subject.id, att) }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        ConfirmDeleteDialog(
            title = "Delete ${subject.code}?",
            message = "\"${subject.name}\" will be removed from your subjects list. Any linked items will remain unlinked.",
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                onDeleteConfirmed(subject.id)
            }
        )
    }
}

@Composable
private fun SubjectOverviewTab(
    item: SubjectWithStats,
    accentColor: Color
) {
    val subject = item.subject

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SummaryStatBox(
            label = "Classes",
            value = item.scheduleCount.toString(),
            modifier = Modifier.weight(1f)
        )
        SummaryStatBox(
            label = "Open Deadlines",
            value = item.openAssignmentCount.toString(),
            modifier = Modifier.weight(1f)
        )
        SummaryStatBox(
            label = "Notes",
            value = item.noteCount.toString(),
            modifier = Modifier.weight(1f)
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceMuted,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DetailKeyValueRow("Instructor", subject.instructor.ifBlank { "Not specified" })
            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
            DetailKeyValueRow("Room / Location", subject.room.ifBlank { "Not specified" })
            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Course Color", style = MaterialTheme.typography.bodyMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = subject.colorHex,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Course Notes & Description", style = MaterialTheme.typography.titleMedium)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = subject.description.ifBlank { "No description added yet. Click Edit to add syllabus info, office hours, or grading notes." },
                color = if (subject.description.isBlank()) BoardBuddyColors.TextMuted else BoardBuddyColors.TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun SummaryStatBox(
    label: String,
    value: String,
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
                color = BoardBuddyColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = BoardBuddyColors.TextSecondary
            )
        }
    }
}

@Composable
private fun SubjectTabHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        BoardBuddyButton(
            onClick = onAction,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BoardBuddyColors.BrandPrimary,
                contentColor = BoardBuddyColors.OnBrandPrimary
            )
        ) {
            Icon(
                imageVector = BoardBuddyIcons.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(actionLabel, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SubjectScheduleTab(
    subjectCode: String,
    blocks: List<ScheduleBlock>,
    onAddBlock: () -> Unit,
    onEditBlock: (String) -> Unit
) {
    SubjectTabHeader(title = "Class Schedule", actionLabel = "Add Class Block", onAction = onAddBlock)

    if (blocks.isEmpty()) {
        DetailEmptySectionCard(
            title = "No class blocks yet",
            description = "Add recurring lectures, labs, or one-off sessions for $subjectCode to see them on your weekly schedule."
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            blocks.forEach { block ->
                val blockColor = SubjectColorPalette.parseHexColor(block.colorHex)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onEditBlock(block.id) },
                    shape = RoundedCornerShape(10.dp),
                    color = BoardBuddyColors.SurfaceCard,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 4.dp, height = 36.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(blockColor)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = block.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val dayOrDateText = if (block.isRecurring) {
                                    "Every ${ScheduleEngine.dayOfWeekFullLabel(block.dayOfWeek ?: 1)}"
                                } else {
                                    block.specificDate?.let { "${ScheduleEngine.formatShortDate(it)} ($it)" } ?: "One-off"
                                }
                                val timeText = ScheduleEngine.formatTimeRange(block.startMinute, block.endMinute)
                                val locText = block.location.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                                Text(
                                    text = "$dayOrDateText • $timeText$locText",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        Icon(
                            imageVector = BoardBuddyIcons.ChevronRight,
                            contentDescription = "Edit block",
                            tint = BoardBuddyColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectDeadlinesTab(
    subject: Subject,
    assignments: List<Assignment>,
    today: LocalDate,
    currentMinute: Int,
    onAddAssignment: () -> Unit,
    onOpenAssignment: (String) -> Unit,
    onToggleDone: (Assignment) -> Unit
) {
    val sortedAssignments = remember(assignments, subject, today, currentMinute) {
        AssignmentEngine.filterAndSort(
            assignments = assignments,
            subjectsById = mapOf(subject.id to subject),
            today = today,
            currentMinute = currentMinute
        )
    }

    SubjectTabHeader(title = "Assignments & Deadlines", actionLabel = "Add Assignment", onAction = onAddAssignment)

    if (sortedAssignments.isEmpty()) {
        DetailEmptySectionCard(
            title = "No assignments yet",
            description = "Add homework, labs, or exam deadlines for ${subject.code} to track them here and in Today's stream."
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sortedAssignments.forEach { assignment ->
                AssignmentRowCard(
                    assignment = assignment,
                    subject = subject,
                    today = today,
                    currentMinute = currentMinute,
                    onClick = { onOpenAssignment(assignment.id) },
                    onToggleDone = { onToggleDone(assignment) }
                )
            }
        }
    }
}

@Composable
private fun SubjectNotesTab(
    subject: Subject,
    notes: List<Note>,
    noteAttachmentCountById: Map<String, Int>,
    onAddNote: () -> Unit,
    onOpenNote: (String) -> Unit
) {
    SubjectTabHeader(title = "Course Notes", actionLabel = "Add Note", onAction = onAddNote)

    if (notes.isEmpty()) {
        DetailEmptySectionCard(
            title = "No notes for ${subject.code} yet",
            description = "Write Markdown lecture summaries, study checklists, or attach images and PDFs to ${subject.code}."
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            notes.forEach { note ->
                NoteSummaryCard(
                    note = note,
                    subject = subject,
                    contextLabel = when {
                        note.assignmentId != null -> "Deadline Note"
                        note.scheduleBlockId != null -> "Class Note"
                        else -> null
                    },
                    attachmentCount = noteAttachmentCountById[note.id] ?: 0,
                    onClick = { onOpenNote(note.id) }
                )
            }
        }
    }
}

@Composable
private fun SubjectFilesTab(
    subject: Subject,
    attachments: List<Attachment>,
    resolveAttachmentPath: (Attachment) -> String,
    onImportPaths: suspend (List<String>) -> List<AttachmentImportOutcome>,
    onOpenLightbox: (Attachment) -> Unit,
    onRemoveAttachment: (Attachment) -> Unit
) {
    AttachmentSection(
        attachments = attachments,
        resolvePath = resolveAttachmentPath,
        onImportPaths = onImportPaths,
        onOpenLightbox = onOpenLightbox,
        onRemoveAttachment = onRemoveAttachment,
        title = "${subject.code} Files & Images"
    )
}

@Composable
private fun DetailEmptySectionCard(
    title: String,
    description: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceMuted,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
