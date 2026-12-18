package com.boardbuddy.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleBlockDraft
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.ScheduleOverrideDraft
import com.boardbuddy.model.ScheduleValidationErrors
import com.boardbuddy.model.ScheduleValidator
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

/**
 * Slide-over form for creating or editing a weekly recurring or one-off [ScheduleBlock].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleBlockFormSlideOver(
    existingBlock: ScheduleBlock?,
    subjects: List<Subject>,
    allBlocks: List<ScheduleBlock>,
    allOverrides: List<ScheduleOverride>,
    initialSubjectId: String?,
    initialDayOfWeek: Int?,
    initialDate: LocalDate?,
    initialStartMinute: Int?,
    initialEndMinute: Int?,
    defaultClassReminderMinutes: Int = 15,
    isStackedLayer: Boolean,
    onCancel: () -> Unit,
    onSave: suspend (ScheduleBlockDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val today = remember { PlatformUtil.todayLocalDate() }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val defaultSubject = remember(existingBlock?.id, initialSubjectId, subjects) {
        val targetId = existingBlock?.subjectId ?: initialSubjectId
        targetId?.let { id -> subjects.firstOrNull { it.id == id } }
    }

    var isRecurring by remember(existingBlock?.id) {
        mutableStateOf(existingBlock?.isRecurring ?: true)
    }
    var subjectId by remember(existingBlock?.id, initialSubjectId) {
        mutableStateOf(existingBlock?.subjectId ?: initialSubjectId)
    }
    var title by remember(existingBlock?.id, defaultSubject?.id) {
        mutableStateOf(existingBlock?.title ?: defaultSubject?.let { "${it.code} Class" }.orEmpty())
    }
    var location by remember(existingBlock?.id, defaultSubject?.id) {
        mutableStateOf(existingBlock?.location ?: defaultSubject?.room.orEmpty())
    }
    var dayOfWeek by remember(existingBlock?.id, initialDayOfWeek) {
        mutableStateOf(
            existingBlock?.dayOfWeek
                ?: initialDayOfWeek
                ?: initialDate?.let { ScheduleEngine.isoDayOfWeek(it) }
                ?: ScheduleEngine.isoDayOfWeek(today)
        )
    }
    var dateText by remember(existingBlock?.id, initialDate) {
        mutableStateOf(
            (existingBlock?.specificDate ?: initialDate ?: today).toString()
        )
    }
    var startMinute by remember(existingBlock?.id, initialStartMinute) {
        mutableStateOf(existingBlock?.startMinute ?: initialStartMinute ?: (9 * 60))
    }
    var endMinute by remember(existingBlock?.id, initialEndMinute) {
        mutableStateOf(existingBlock?.endMinute ?: initialEndMinute ?: ((initialStartMinute ?: 9 * 60) + 60))
    }
    var colorHex by remember(existingBlock?.id, defaultSubject?.id) {
        mutableStateOf(existingBlock?.colorHex ?: defaultSubject?.colorHex ?: SubjectColorPalette.defaultHex)
    }
    var reminderMinutesBefore by remember(existingBlock?.id) {
        mutableStateOf(existingBlock?.reminderMinutesBefore)
    }
    var reminderMuted by remember(existingBlock?.id) {
        mutableStateOf(existingBlock?.reminderMuted ?: false)
    }
    var errors by remember(existingBlock?.id) { mutableStateOf(ScheduleValidationErrors()) }
    var attemptedSubmit by remember(existingBlock?.id) { mutableStateOf(false) }
    var isSaving by remember(existingBlock?.id) { mutableStateOf(false) }

    fun parseDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    val parsedDate = remember(dateText) {
        parseDate(dateText)
    }

    fun currentDraft(specificDateRaw: String = dateText) = ScheduleBlockDraft(
        subjectId = subjectId,
        title = title,
        location = location,
        isRecurring = isRecurring,
        dayOfWeek = if (isRecurring) dayOfWeek else null,
        specificDate = if (isRecurring) null else parseDate(specificDateRaw),
        startMinute = startMinute,
        endMinute = endMinute,
        colorHex = colorHex,
        reminderMinutesBefore = if (reminderMuted) null else reminderMinutesBefore,
        reminderMuted = reminderMuted
    )

    fun revalidateIfNeeded(draft: ScheduleBlockDraft = currentDraft()) {
        if (attemptedSubmit) {
            errors = ScheduleValidator.validateBlock(draft)
        }
    }

    val overlapWarningText = remember(
        isRecurring,
        dayOfWeek,
        parsedDate,
        startMinute,
        endMinute,
        allBlocks,
        allOverrides,
        subjectsById,
        existingBlock?.id
    ) {
        if (endMinute <= startMinute) return@remember null
        if (isRecurring) {
            val conflicts = ScheduleEngine.findRecurringOverlaps(
                dayOfWeek = dayOfWeek,
                startMinute = startMinute,
                endMinute = endMinute,
                blocks = allBlocks,
                ignoreBlockId = existingBlock?.id
            )
            if (conflicts.isEmpty()) null
            else "Weekly overlap with: " + conflicts.joinToString(", ") {
                "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
            }
        } else {
            val targetDate = parsedDate ?: return@remember null
            val dayInstances = ScheduleEngine.expandRange(
                blocks = allBlocks,
                overrides = allOverrides,
                subjectsById = subjectsById,
                startDate = targetDate,
                endDate = targetDate
            )
            val conflicts = ScheduleEngine.findOverlaps(
                candidateDate = targetDate,
                startMinute = startMinute,
                endMinute = endMinute,
                existingInstances = dayInstances,
                ignoreBlockId = existingBlock?.id
            )
            if (conflicts.isEmpty()) null
            else "Overlaps on ${ScheduleEngine.formatShortDate(targetDate)} with: " + conflicts.joinToString(", ") {
                "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
            }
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
                            contentDescription = "Back"
                        )
                    }
                }
                Column {
                    Text(
                        text = if (existingBlock == null) "New Schedule Block" else "Edit Schedule Block",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isRecurring) "Repeats every week on the selected day" else "Single dated event or study session",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close"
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
            // Block Type Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Schedule Type", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isRecurring,
                        onClick = {
                            isRecurring = true
                            revalidateIfNeeded(currentDraft().copy(isRecurring = true, dayOfWeek = dayOfWeek))
                        },
                        label = { Text("Weekly Recurring") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    FilterChip(
                        selected = !isRecurring,
                        onClick = {
                            isRecurring = false
                            revalidateIfNeeded(currentDraft().copy(isRecurring = false))
                        },
                        label = { Text("One-Off Block") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }
            }

            // Linked Subject Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Linked Subject (Optional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = subjectId == null,
                        onClick = { subjectId = null },
                        label = { Text("None (Custom)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    subjects.forEach { subj ->
                        val selected = subjectId == subj.id
                        val swatch = SubjectColorPalette.parseHexColor(subj.colorHex)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                subjectId = subj.id
                                colorHex = subj.colorHex
                                if (title.isBlank()) title = "${subj.code} Lecture"
                                if (location.isBlank() && subj.room.isNotBlank()) location = subj.room
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                            },
                            label = { Text(subj.code) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = swatch.copy(alpha = 0.14f),
                                selectedLabelColor = BoardBuddyColors.TextPrimary
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    revalidateIfNeeded(currentDraft().copy(title = it))
                },
                label = { Text("Session Title *") },
                placeholder = { Text("e.g., CS 101 Lecture or Midterm Review") },
                singleLine = true,
                isError = errors.titleError != null,
                supportingText = errors.titleError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = location,
                onValueChange = {
                    location = it
                    revalidateIfNeeded(currentDraft().copy(location = it))
                },
                label = { Text("Room / Location") },
                placeholder = { Text("e.g., Room 302 or Library") },
                singleLine = true,
                isError = errors.locationError != null,
                supportingText = errors.locationError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            if (isRecurring) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Day of Week *", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { day ->
                            FilterChip(
                                selected = dayOfWeek == day,
                                onClick = {
                                    dayOfWeek = day
                                    revalidateIfNeeded(currentDraft().copy(dayOfWeek = day))
                                },
                                label = { Text(ScheduleEngine.dayOfWeekShortLabel(day)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }
                    }
                }
            } else {
                DateStepperSection(
                    label = "Date (YYYY-MM-DD) *",
                    dateText = dateText,
                    parsedDate = parsedDate,
                    errorText = errors.dayOrDateError,
                    today = today,
                    onDateTextChange = {
                        dateText = it
                        revalidateIfNeeded(currentDraft(specificDateRaw = it))
                    }
                )
            }

            TimeRangeNudgeEditor(
                startMinute = startMinute,
                endMinute = endMinute,
                errorText = errors.timeError,
                onRangeChange = { newStart, newEnd ->
                    startMinute = newStart
                    endMinute = newEnd
                    revalidateIfNeeded(currentDraft().copy(startMinute = newStart, endMinute = newEnd))
                }
            )

            if (overlapWarningText != null) {
                OverlapWarningBanner(summary = overlapWarningText)
            }

            // Accent Color Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Block Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubjectColorPalette.swatches.forEach { swatch ->
                        val swatchColor = SubjectColorPalette.parseHexColor(swatch.hex)
                        val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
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
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Reminder Offset Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Reminder", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val defaultShort = if (defaultClassReminderMinutes == 60) "1h" else "${defaultClassReminderMinutes}m"
                    val options = listOf<Pair<String, Int?>>(
                        "Default ($defaultShort)" to null,
                        "5m before" to 5,
                        "10m before" to 10,
                        "30m before" to 30,
                        "1h before" to 60
                    )
                    options.forEach { (label, mins) ->
                        val selected = !reminderMuted && reminderMinutesBefore == mins
                        FilterChip(
                            selected = selected,
                            onClick = {
                                reminderMuted = false
                                reminderMinutesBefore = mins
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                selectedLabelColor = BoardBuddyColors.BrandPrimary
                            )
                        )
                    }
                    FilterChip(
                        selected = reminderMuted,
                        onClick = { reminderMuted = true },
                        label = { Text("Muted") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.DangerSoft,
                            selectedLabelColor = BoardBuddyColors.Danger
                        )
                    )
                }
            }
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
                    val validation = ScheduleValidator.validateBlock(draft)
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
                        existingBlock == null -> "Save Block"
                        else -> "Save Changes"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Layer 2 slide-over for adjusting or moving a single occurrence of a recurring class
 * without modifying the rest of the weekly series.
 */
@Composable
fun ScheduleOverrideFormSlideOver(
    instance: ScheduleInstance,
    allBlocks: List<ScheduleBlock>,
    allOverrides: List<ScheduleOverride>,
    subjects: List<Subject>,
    onCancel: () -> Unit,
    onRevertToSeries: () -> Unit,
    onSave: suspend (ScheduleOverrideDraft) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val today = remember { PlatformUtil.todayLocalDate() }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    var dateText by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.effectiveDate.toString())
    }
    var title by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.title)
    }
    var location by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.location)
    }
    var startMinute by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.startMinute)
    }
    var endMinute by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(instance.endMinute)
    }
    var errors by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(ScheduleValidationErrors())
    }
    var attemptedSubmit by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(false)
    }
    var isSaving by remember(instance.blockId, instance.originalOccurrenceDate) {
        mutableStateOf(false)
    }

    val parsedDate = remember(dateText) {
        runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
    }

    val overlapWarningText = remember(parsedDate, startMinute, endMinute, allBlocks, allOverrides, subjectsById) {
        val targetDate = parsedDate ?: return@remember null
        if (endMinute <= startMinute) return@remember null
        val dayInstances = ScheduleEngine.expandRange(
            blocks = allBlocks,
            overrides = allOverrides,
            subjectsById = subjectsById,
            startDate = targetDate,
            endDate = targetDate
        )
        val conflicts = ScheduleEngine.findOverlaps(
            candidateDate = targetDate,
            startMinute = startMinute,
            endMinute = endMinute,
            existingInstances = dayInstances,
            ignoreBlockId = instance.blockId,
            ignoreOriginalDate = instance.originalOccurrenceDate
        )
        if (conflicts.isEmpty()) null
        else "Overlaps on ${ScheduleEngine.formatShortDate(targetDate)} with: " + conflicts.joinToString(", ") {
            "${it.title} (${ScheduleEngine.formatTimeRange(it.startMinute, it.endMinute)})"
        }
    }

    val accentColor = SubjectColorPalette.parseHexColor(instance.colorHex)

    val isCompactOverride = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val ovHPad = if (isCompactOverride) 16.dp else 24.dp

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
                .padding(horizontal = ovHPad, vertical = if (isCompactOverride) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = BoardBuddyIcons.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column {
                    Text(
                        text = "Edit This Occurrence",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Original date: ${ScheduleEngine.formatShortDate(instance.originalOccurrenceDate)} (${instance.originalOccurrenceDate})",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close"
                )
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(ovHPad),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BoardBuddyColors.BrandPrimarySoft,
                border = BorderStroke(1.dp, BoardBuddyColors.BrandPrimary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Only changing the session on ${ScheduleEngine.formatShortDate(instance.originalOccurrenceDate)}. Other weeks remain unchanged.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardBuddyColors.BrandPrimary,
                    modifier = Modifier.padding(14.dp)
                )
            }

            DateStepperSection(
                label = "Move or Keep Date (YYYY-MM-DD) *",
                dateText = dateText,
                parsedDate = parsedDate,
                errorText = if (attemptedSubmit && parsedDate == null) "Enter a valid date (YYYY-MM-DD)." else null,
                today = today,
                onDateTextChange = { dateText = it }
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (attemptedSubmit) {
                        errors = ScheduleValidator.validateOverride(
                            ScheduleOverrideDraft(
                                overrideDate = parsedDate ?: instance.effectiveDate,
                                title = it,
                                location = location,
                                startMinute = startMinute,
                                endMinute = endMinute
                            )
                        )
                    }
                },
                label = { Text("Session Title *") },
                singleLine = true,
                isError = errors.titleError != null,
                supportingText = errors.titleError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = location,
                onValueChange = {
                    location = it
                    if (attemptedSubmit) {
                        errors = ScheduleValidator.validateOverride(
                            ScheduleOverrideDraft(
                                overrideDate = parsedDate ?: instance.effectiveDate,
                                title = title,
                                location = it,
                                startMinute = startMinute,
                                endMinute = endMinute
                            )
                        )
                    }
                },
                label = { Text("Room / Location") },
                singleLine = true,
                isError = errors.locationError != null,
                supportingText = errors.locationError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            TimeRangeNudgeEditor(
                startMinute = startMinute,
                endMinute = endMinute,
                errorText = errors.timeError,
                onRangeChange = { newStart, newEnd ->
                    startMinute = newStart
                    endMinute = newEnd
                    if (attemptedSubmit) {
                        errors = ScheduleValidator.validateOverride(
                            ScheduleOverrideDraft(
                                overrideDate = parsedDate ?: instance.effectiveDate,
                                title = title,
                                location = location,
                                startMinute = newStart,
                                endMinute = newEnd
                            )
                        )
                    }
                }
            )

            if (overlapWarningText != null) {
                OverlapWarningBanner(summary = overlapWarningText)
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (instance.isOverridden) {
                TextButton(onClick = onRevertToSeries) {
                    Text("Revert to Series")
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    enabled = !isSaving,
                    onClick = {
                        if (isSaving) return@Button
                        attemptedSubmit = true
                        val targetDate = parsedDate ?: return@Button
                        val draft = ScheduleOverrideDraft(
                            overrideDate = targetDate,
                            title = title,
                            location = location,
                            startMinute = startMinute,
                            endMinute = endMinute
                        )
                        val validation = ScheduleValidator.validateOverride(draft)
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
                    Text(if (isSaving) "Saving..." else "Save Occurrence", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DateStepperSection(
    label: String,
    dateText: String,
    parsedDate: LocalDate?,
    errorText: String?,
    today: LocalDate,
    onDateTextChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val base = parsedDate ?: today
                    onDateTextChange(base.minus(1, DateTimeUnit.DAY).toString())
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("-1d")
            }

            OutlinedTextField(
                value = dateText,
                onValueChange = onDateTextChange,
                singleLine = true,
                isError = errorText != null,
                placeholder = { Text("YYYY-MM-DD") },
                modifier = Modifier.weight(1f)
            )

            OutlinedButton(
                onClick = {
                    val base = parsedDate ?: today
                    onDateTextChange(base.plus(1, DateTimeUnit.DAY).toString())
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("+1d")
            }

            TextButton(onClick = { onDateTextChange(today.toString()) }) {
                Text("Today")
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                color = BoardBuddyColors.Danger,
                fontSize = 12.sp
            )
        } else if (parsedDate != null) {
            val dayLabel = ScheduleEngine.dayOfWeekFullLabel(ScheduleEngine.isoDayOfWeek(parsedDate))
            Text(
                text = "$dayLabel, ${ScheduleEngine.formatShortDate(parsedDate)}, ${parsedDate.year}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeRangeNudgeEditor(
    startMinute: Int,
    endMinute: Int,
    errorText: String?,
    onRangeChange: (start: Int, end: Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceMuted,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Time & Duration", style = MaterialTheme.typography.labelLarge)
                val duration = (endMinute - startMinute).coerceAtLeast(0)
                Text(
                    text = "${duration / 60}h ${duration % 60}m",
                    color = BoardBuddyColors.BrandPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }

            // Start & End nudges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NudgeControlBox(
                    label = "Start",
                    valueText = ScheduleEngine.formatMinuteOfDay(startMinute),
                    onMinus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, startDelta = -15)
                        onRangeChange(s, e)
                    },
                    onPlus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, startDelta = 15)
                        onRangeChange(s, e)
                    },
                    modifier = Modifier.weight(1f)
                )
                NudgeControlBox(
                    label = "End",
                    valueText = ScheduleEngine.formatMinuteOfDay(endMinute),
                    onMinus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, endDelta = -15)
                        onRangeChange(s, e)
                    },
                    onPlus = {
                        val (s, e) = ScheduleEngine.nudgeRange(startMinute, endMinute, endDelta = 15)
                        onRangeChange(s, e)
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Whole-block shift & quick duration presets
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val (s, e) = ScheduleEngine.shiftRange(startMinute, endMinute, -15)
                        onRangeChange(s, e)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Shift -15m", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val (s, e) = ScheduleEngine.shiftRange(startMinute, endMinute, 15)
                        onRangeChange(s, e)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Shift +15m", fontSize = 12.sp)
                }

                listOf(
                    "45m" to 45,
                    "1h" to 60,
                    "1.5h" to 90,
                    "2h" to 120
                ).forEach { (label, mins) ->
                    val active = (endMinute - startMinute) == mins
                    FilterChip(
                        selected = active,
                        onClick = {
                            val newEnd = (startMinute + mins).coerceAtMost(1440)
                            val newStart = if (newEnd - startMinute < 15) (newEnd - mins).coerceAtLeast(0) else startMinute
                            onRangeChange(newStart, newEnd)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText,
                    color = BoardBuddyColors.Danger,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun NudgeControlBox(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(label, fontSize = 11.sp, color = BoardBuddyColors.TextMuted)
            Text(valueText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BoardBuddyColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onMinus,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("-15m", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = onPlus,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+15m", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun OverlapWarningBanner(summary: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.WarningSoft,
        border = BorderStroke(1.dp, BoardBuddyColors.WarningBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = BoardBuddyIcons.Warning,
                contentDescription = "Overlap warning",
                tint = BoardBuddyColors.Warning,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Schedule Overlap Detected",
                    color = BoardBuddyColors.Warning,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = summary,
                    color = BoardBuddyColors.Warning,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun DetailPairRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.labelLarge, color = BoardBuddyColors.TextPrimary)
    }
}
