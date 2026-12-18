package com.boardbuddy.ui.subjects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.model.SubjectDraft
import com.boardbuddy.model.SubjectValidationErrors
import com.boardbuddy.model.SubjectValidator
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.attachments.AttachmentSection
import com.boardbuddy.ui.deadlines.AssignmentRowCard
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.notes.NoteSummaryCard
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.launch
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
    allAttachmentLinks: List<AttachmentLink>,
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
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close panel",
                    tint = BoardBuddyColors.TextSecondary
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Subject not found.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onClose, shape = RoundedCornerShape(8.dp)) {
                    Text("Close")
                }
            }
        }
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
                OutlinedButton(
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

                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = BoardBuddyIcons.Delete,
                        contentDescription = "Delete subject",
                        tint = BoardBuddyColors.Danger
                    )
                }

                IconButton(onClick = onClose) {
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
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .clickable { selectedTab = tab },
                    color = if (isSelected) BoardBuddyColors.BrandPrimarySoft else Color.Transparent,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                ) {
                    Text(
                        text = tab.label,
                        color = if (isSelected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextSecondary,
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
                .padding(hPad),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            when (selectedTab) {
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
                    attachmentLinks = allAttachmentLinks,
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

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${subject.code}?") },
            text = {
                Text(
                    "\"${subject.name}\" will be removed from your subjects list. Any linked items will remain unlinked.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirmed(subject.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BoardBuddyColors.Danger,
                        contentColor = BoardBuddyColors.OnDanger
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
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
            DetailInfoRow("Instructor", subject.instructor.ifBlank { "Not specified" })
            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
            DetailInfoRow("Room / Location", subject.room.ifBlank { "Not specified" })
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
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.labelLarge, color = BoardBuddyColors.TextPrimary)
    }
}

@Composable
private fun SubjectScheduleTab(
    subjectCode: String,
    blocks: List<ScheduleBlock>,
    onAddBlock: () -> Unit,
    onEditBlock: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Class Schedule", style = MaterialTheme.typography.titleMedium)
        Button(
            onClick = onAddBlock,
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
            Text("Add Class Block", fontWeight = FontWeight.SemiBold)
        }
    }

    if (blocks.isEmpty()) {
        DetailMilestonePlaceholder(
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

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Assignments & Deadlines", style = MaterialTheme.typography.titleMedium)
        Button(
            onClick = onAddAssignment,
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
            Text("Add Assignment", fontWeight = FontWeight.SemiBold)
        }
    }

    if (sortedAssignments.isEmpty()) {
        DetailMilestonePlaceholder(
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
    attachmentLinks: List<AttachmentLink>,
    onAddNote: () -> Unit,
    onOpenNote: (String) -> Unit
) {
    val attachmentCounts = remember(attachmentLinks) {
        attachmentLinks
            .filter { it.targetType == AttachmentTargetType.NOTE }
            .groupingBy { it.targetId }
            .eachCount()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Course Notes", style = MaterialTheme.typography.titleMedium)
        Button(
            onClick = onAddNote,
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
            Text("Add Note", fontWeight = FontWeight.SemiBold)
        }
    }

    if (notes.isEmpty()) {
        DetailMilestonePlaceholder(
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
                    attachmentCount = attachmentCounts[note.id] ?: 0,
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
private fun DetailMilestonePlaceholder(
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

/**
 * Slide-over form used both for creating a subject (Layer 1) and editing an existing one (Layer 2).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectFormSlideOver(
    existingSubject: Subject?,
    isStackedLayer: Boolean,
    onCancel: () -> Unit,
    onSave: suspend (SubjectDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val initialDraft = remember(existingSubject?.id) {
        if (existingSubject != null) {
            SubjectDraft(
                code = existingSubject.code,
                name = existingSubject.name,
                instructor = existingSubject.instructor,
                room = existingSubject.room,
                colorHex = existingSubject.colorHex,
                description = existingSubject.description
            )
        } else {
            SubjectDraft()
        }
    }

    var code by remember(existingSubject?.id) { mutableStateOf(initialDraft.code) }
    var name by remember(existingSubject?.id) { mutableStateOf(initialDraft.name) }
    var instructor by remember(existingSubject?.id) { mutableStateOf(initialDraft.instructor) }
    var room by remember(existingSubject?.id) { mutableStateOf(initialDraft.room) }
    var colorHex by remember(existingSubject?.id) { mutableStateOf(initialDraft.colorHex) }
    var description by remember(existingSubject?.id) { mutableStateOf(initialDraft.description) }
    var errors by remember(existingSubject?.id) { mutableStateOf(SubjectValidationErrors()) }
    var attemptedSubmit by remember(existingSubject?.id) { mutableStateOf(false) }
    var isSaving by remember(existingSubject?.id) { mutableStateOf(false) }

    fun currentDraft() = SubjectDraft(
        code = code,
        name = name,
        instructor = instructor,
        room = room,
        colorHex = colorHex,
        description = description
    )

    fun revalidateIfNeeded(draft: SubjectDraft) {
        if (attemptedSubmit) {
            errors = SubjectValidator.validate(draft)
        }
    }

    val headerAccent = SubjectColorPalette.parseHexColor(colorHex)

    val isCompactForm = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val formHPad = if (isCompactForm) 16.dp else 24.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(headerAccent)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = formHPad, vertical = if (isCompactForm) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isStackedLayer) {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = BoardBuddyIcons.ArrowBack,
                            contentDescription = "Back to subject details"
                        )
                    }
                }
                Column {
                    Text(
                        text = if (existingSubject == null) "New Subject" else "Edit Subject",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (existingSubject == null) "Add a course to your offline planner" else "Update course details",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close form"
                )
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(formHPad),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = code,
                onValueChange = {
                    code = it
                    revalidateIfNeeded(currentDraft().copy(code = it))
                },
                label = { Text("Course Code *") },
                placeholder = { Text("e.g., CS 101") },
                singleLine = true,
                isError = errors.codeError != null,
                supportingText = errors.codeError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    revalidateIfNeeded(currentDraft().copy(name = it))
                },
                label = { Text("Subject Name *") },
                placeholder = { Text("e.g., Data Structures & Algorithms") },
                singleLine = true,
                isError = errors.nameError != null,
                supportingText = errors.nameError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = instructor,
                    onValueChange = {
                        instructor = it
                        revalidateIfNeeded(currentDraft().copy(instructor = it))
                    },
                    label = { Text("Instructor") },
                    placeholder = { Text("e.g., Prof. Reyes") },
                    singleLine = true,
                    isError = errors.instructorError != null,
                    supportingText = errors.instructorError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.weight(1f)
                )

                OutlinedTextField(
                    value = room,
                    onValueChange = {
                        room = it
                        revalidateIfNeeded(currentDraft().copy(room = it))
                    },
                    label = { Text("Room / Building") },
                    placeholder = { Text("e.g., Lab 302") },
                    singleLine = true,
                    isError = errors.roomError != null,
                    supportingText = errors.roomError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Course Accent Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubjectColorPalette.swatches.forEach { swatch ->
                        val swatchColor = SubjectColorPalette.parseHexColor(swatch.hex)
                        val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, BoardBuddyColors.TextPrimary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorHex = swatch.hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Check,
                                    contentDescription = swatch.name,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    revalidateIfNeeded(currentDraft().copy(description = it))
                },
                label = { Text("Description / Syllabus Notes") },
                placeholder = { Text("Optional details, grading breakdown, or textbook info...") },
                minLines = 3,
                maxLines = 6,
                isError = errors.descriptionError != null,
                supportingText = errors.descriptionError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@Button
                    attemptedSubmit = true
                    val draft = currentDraft()
                    val validation = SubjectValidator.validate(draft)
                    errors = validation
                    if (validation.isValid) {
                        isSaving = true
                        coroutineScope.launch {
                            try {
                                onSave(draft.normalized())
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BoardBuddyColors.BrandPrimary,
                    contentColor = BoardBuddyColors.OnBrandPrimary
                )
            ) {
                Text(
                    text = when {
                        isSaving -> "Saving..."
                        existingSubject == null -> "Save Subject"
                        else -> "Save Changes"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
