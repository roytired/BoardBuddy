package com.boardbuddy.ui.schedule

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.attachments.AttachmentSection
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.notes.NoteSummaryCard
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.datetime.LocalDate

/**
 * Layer 1 Blackboard Ultra slide-over for viewing a scheduled session and choosing between
 * single-occurrence adjustments and whole-series edits.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleDetailSlideOver(
    instance: ScheduleInstance?,
    subject: Subject?,
    overlappingInstances: List<ScheduleInstance>,
    attachedNotes: List<Note>,
    attachments: List<Attachment>,
    allAttachmentLinks: List<AttachmentLink>,
    defaultClassReminderMinutes: Int = 15,
    resolveAttachmentPath: (Attachment) -> String,
    onClose: () -> Unit,
    onEditOccurrence: (ScheduleInstance) -> Unit,
    onEditSeries: (blockId: String) -> Unit,
    onCancelOccurrence: (blockId: String, occurrenceDate: LocalDate) -> Unit,
    onRestoreOccurrence: (blockId: String, occurrenceDate: LocalDate) -> Unit,
    onDeleteBlockConfirmed: (blockId: String) -> Unit,
    onAddNote: (blockId: String, subjectId: String?) -> Unit,
    onOpenNote: (noteId: String) -> Unit,
    onImportFiles: suspend (blockId: String, paths: List<String>) -> List<AttachmentImportOutcome>,
    onOpenLightbox: (Attachment) -> Unit,
    onRemoveAttachment: (blockId: String, Attachment) -> Unit
) {
    if (instance == null) {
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
                Text("Schedule block not found.", style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onClose, shape = RoundedCornerShape(8.dp)) {
                    Text("Close")
                }
            }
        }
        return
    }

    val accentColor = SubjectColorPalette.parseHexColor(instance.colorHex)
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
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = accentColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = subject?.code ?: "Custom Block",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = BoardBuddyColors.SurfaceMuted,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
                    ) {
                        Text(
                            text = if (instance.isRecurring) "Weekly Recurring" else "One-Off Session",
                            color = BoardBuddyColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (instance.isOverridden) {
                        Surface(
                            color = BoardBuddyColors.BrandPrimarySoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Edited",
                                color = BoardBuddyColors.BrandPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = instance.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = BoardBuddyIcons.Delete,
                        contentDescription = "Delete block",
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (overlappingInstances.isNotEmpty()) {
                OverlapWarningBanner(
                    summary = "Overlaps with " + overlappingInstances.joinToString(", ") {
                        "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
                    }
                )
            }

            if (instance.isOverridden) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BoardBuddyColors.BrandPrimarySoft,
                    border = BorderStroke(1.dp, BoardBuddyColors.BrandPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "This session was adjusted specifically for ${ScheduleEngine.formatShortDate(instance.originalOccurrenceDate)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BoardBuddyColors.BrandPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                onRestoreOccurrence(instance.blockId, instance.originalOccurrenceDate)
                            }
                        ) {
                            Text("Revert to Series", fontWeight = FontWeight.SemiBold)
                        }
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
                        ScheduleEngine.isoDayOfWeek(instance.effectiveDate)
                    )
                    DetailPairRow(
                        label = "Date",
                        value = "$dayName, ${ScheduleEngine.formatShortDate(instance.effectiveDate)} (${instance.effectiveDate})"
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    DetailPairRow(
                        label = "Time",
                        value = ScheduleEngine.formatTimeRange(instance.startMinute, instance.endMinute)
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    DetailPairRow(
                        label = "Location",
                        value = instance.location.ifBlank { "Not specified" }
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    DetailPairRow(
                        label = "Subject",
                        value = subject?.let { "${it.code} — ${it.name}" } ?: "Standalone / Custom"
                    )
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    val defaultClassLabel = if (defaultClassReminderMinutes == 60) {
                        "Global default (1 hour before)"
                    } else {
                        "Global default ($defaultClassReminderMinutes min before)"
                    }
                    val reminderLabel = when {
                        instance.reminderMuted -> "Muted"
                        instance.reminderMinutesBefore != null -> "${instance.reminderMinutesBefore} min before"
                        else -> defaultClassLabel
                    }
                    DetailPairRow(label = "Reminder", value = reminderLabel)
                }
            }

            // Action Buttons
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Adjust Schedule", style = MaterialTheme.typography.titleMedium)

                if (instance.isRecurring) {
                    Button(
                        onClick = { onEditOccurrence(instance) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BoardBuddyColors.BrandPrimary,
                            contentColor = BoardBuddyColors.OnBrandPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit This Occurrence Only", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { onEditSeries(instance.blockId) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Whole Weekly Series", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            onCancelOccurrence(instance.blockId, instance.originalOccurrenceDate)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = BoardBuddyColors.Danger
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Cancel This Session (${ScheduleEngine.formatShortDate(instance.originalOccurrenceDate)})",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    Button(
                        onClick = { onEditSeries(instance.blockId) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BoardBuddyColors.BrandPrimary,
                            contentColor = BoardBuddyColors.OnBrandPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Block", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            // Attached Notes
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Class Notes (${attachedNotes.size})", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { onAddNote(instance.blockId, instance.subjectId) },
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
                        text = "No notes attached to this class block yet.",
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
                onImportPaths = { paths -> onImportFiles(instance.blockId, paths) },
                onOpenLightbox = onOpenLightbox,
                onRemoveAttachment = { att -> onRemoveAttachment(instance.blockId, att) },
                title = "Class Files & Images"
            )
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = {
                Text(if (instance.isRecurring) "Delete weekly series?" else "Delete schedule block?")
            },
            text = {
                Text(
                    if (instance.isRecurring) {
                        "\"${instance.title}\" and all of its per-date overrides will be permanently deleted."
                    } else {
                        "\"${instance.title}\" will be removed from your schedule."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteBlockConfirmed(instance.blockId)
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
