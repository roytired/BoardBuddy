package com.boardbuddy.ui.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentDraft
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.AssignmentValidationErrors
import com.boardbuddy.model.AssignmentValidator
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.attachments.AttachmentSection
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.notes.NoteSummaryCard
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Slide-over detail panel for an [Assignment], usable on Layer 1 (from Deadlines/Today)
 * or stacked on Layer 2 (from Subject Detail -> Deadlines tab).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssignmentDetailSlideOver(
    assignment: Assignment?,
    subject: Subject?,
    attachedNotes: List<Note>,
    attachments: List<Attachment>,
    allAttachmentLinks: List<AttachmentLink>,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    defaultAssignmentReminderOffsets: List<Int> = listOf(1440, 60),
    resolveAttachmentPath: (Attachment) -> String,
    isStackedLayer: Boolean,
    onClose: () -> Unit,
    onEdit: (String) -> Unit,
    onChangeStatus: (String, AssignmentStatus) -> Unit,
    onDeleteConfirmed: (String) -> Unit,
    onAddNote: (assignmentId: String, subjectId: String?) -> Unit,
    onOpenNote: (noteId: String) -> Unit,
    onImportFiles: suspend (assignmentId: String, paths: List<String>) -> List<AttachmentImportOutcome>,
    onOpenLightbox: (Attachment) -> Unit,
    onRemoveAttachment: (assignmentId: String, Attachment) -> Unit
) {
    if (assignment == null) {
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
                Text("Assignment not found.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onClose, shape = RoundedCornerShape(8.dp)) {
                    Text("Close")
                }
            }
        }
        return
    }

    val accentColor = subject?.let { SubjectColorPalette.parseHexColor(it.colorHex) }
        ?: BoardBuddyColors.AttachmentTag
    var showDeleteDialog by remember { mutableStateOf(false) }

    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val hPad = if (isCompact) 16.dp else 24.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(accentColor)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = if (isCompact) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (isStackedLayer) {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = BoardBuddyIcons.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = if (subject != null) accentColor else BoardBuddyColors.SurfaceMuted,
                            shape = RoundedCornerShape(6.dp),
                            border = if (subject == null) BorderStroke(1.dp, BoardBuddyColors.BorderSubtle) else null
                        ) {
                            Text(
                                text = subject?.code ?: "Standalone",
                                color = if (subject != null) Color.White else BoardBuddyColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        PriorityBadge(priority = assignment.priority)
                        StatusBadge(status = assignment.status)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = assignment.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = { onEdit(assignment.id) },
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
                        contentDescription = "Delete assignment",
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

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(hPad),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Instant Status Switcher
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Progress Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssignmentStatus.entries.forEach { st ->
                        val selected = assignment.status == st
                        FilterChip(
                            selected = selected,
                            onClick = { onChangeStatus(assignment.id, st) },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (st == AssignmentStatus.DONE) {
                                    BoardBuddyColors.SuccessSoft
                                } else {
                                    BoardBuddyColors.BrandPrimarySoft
                                },
                                selectedLabelColor = if (st == AssignmentStatus.DONE) {
                                    BoardBuddyColors.Success
                                } else {
                                    BoardBuddyColors.BrandPrimary
                                }
                            )
                        )
                    }
                }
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
                    val dayName = ScheduleEngine.dayOfWeekFullLabel(
                        ScheduleEngine.isoDayOfWeek(assignment.dueDate)
                    )
                    val dueTime = ScheduleEngine.formatMinuteOfDay(assignment.dueMinute)
                    AssignmentMetaRow(
                        label = "Due Date",
                        value = "$dayName, ${ScheduleEngine.formatShortDate(assignment.dueDate)} (${assignment.dueDate}) at $dueTime"
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    AssignmentMetaRow(
                        label = "Status Summary",
                        value = AssignmentEngine.relativeDueLabel(assignment, today, currentMinute)
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    AssignmentMetaRow(
                        label = "Subject",
                        value = subject?.let { "${it.code} — ${it.name}" } ?: "Standalone task"
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    AssignmentMetaRow(
                        label = "Reminders",
                        value = formatReminderSummary(assignment, defaultAssignmentReminderOffsets)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Instructions & Notes", style = MaterialTheme.typography.titleMedium)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BoardBuddyColors.SurfaceCard,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = assignment.description.ifBlank {
                            "No instructions or notes added yet. Click Edit to attach submission details or rubric notes."
                        },
                        color = if (assignment.description.isBlank()) BoardBuddyColors.TextMuted else BoardBuddyColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // Attached Notes
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Attached Notes (${attachedNotes.size})", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { onAddNote(assignment.id, assignment.subjectId) },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Note")
                    }
                }

                if (attachedNotes.isEmpty()) {
                    Text(
                        text = "No notes attached to this assignment yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardBuddyColors.TextMuted
                    )
                } else {
                    val noteAttCounts = remember(allAttachmentLinks) {
                        allAttachmentLinks
                            .filter { it.targetType == AttachmentTargetType.NOTE }
                            .groupingBy { it.targetId }
                            .eachCount()
                    }
                    attachedNotes.forEach { note ->
                        NoteSummaryCard(
                            note = note,
                            subject = subject,
                            contextLabel = null,
                            attachmentCount = noteAttCounts[note.id] ?: 0,
                            onClick = { onOpenNote(note.id) }
                        )
                    }
                }
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            AttachmentSection(
                attachments = attachments,
                resolvePath = resolveAttachmentPath,
                onImportPaths = { paths -> onImportFiles(assignment.id, paths) },
                onOpenLightbox = onOpenLightbox,
                onRemoveAttachment = { att -> onRemoveAttachment(assignment.id, att) },
                title = "Assignment Files & Images"
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete assignment?") },
            text = {
                Text(
                    "\"${assignment.title}\" will be permanently removed.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirmed(assignment.id)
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
private fun AssignmentMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = BoardBuddyColors.TextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun formatReminderSummary(
    assignment: Assignment,
    defaultOffsets: List<Int>
): String {
    if (assignment.reminderMuted) return "Muted"
    val offsets = assignment.reminderOffsetsMinutes
    if (offsets == null) {
        return if (defaultOffsets.isEmpty()) {
            "Global default (none)"
        } else {
            "Global default (${defaultOffsets.joinToString(", ") { formatOffsetLead(it) }})"
        }
    }
    return offsets.joinToString(", ") { formatOffsetLead(it) }
}

private fun formatOffsetLead(mins: Int): String = when {
    mins == 0 -> "At due time"
    mins % 1440 == 0 -> "${mins / 1440}d before"
    mins % 60 == 0 -> "${mins / 60}h before"
    else -> "${mins}m before"
}
