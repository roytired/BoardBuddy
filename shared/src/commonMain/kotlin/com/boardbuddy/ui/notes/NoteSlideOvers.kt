package com.boardbuddy.ui.notes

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.MarkdownBlock
import com.boardbuddy.model.MarkdownEngine
import com.boardbuddy.model.MarkdownToolbarAction
import com.boardbuddy.model.Note
import com.boardbuddy.model.NoteDraft
import com.boardbuddy.model.NoteValidationErrors
import com.boardbuddy.model.NoteValidator
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.attachments.AttachmentSection
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.coroutines.launch

internal fun validatePreviewCheckboxToggle(draft: NoteDraft): NoteValidationErrors =
    NoteValidator.validate(draft)

/**
 * Simple Markdown Note Editor + Preview slide-over (Guardrail #2) with formatting toolbar,
 * clickable Preview checkboxes, and embedded offline AttachmentSection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorSlideOver(
    existingNote: Note?,
    subjects: List<Subject>,
    linkedScheduleBlock: ScheduleBlock?,
    linkedAssignment: Assignment?,
    attachmentsForNote: List<Attachment>,
    resolveAttachmentPath: (Attachment) -> String,
    initialSubjectId: String?,
    initialScheduleBlockId: String?,
    initialAssignmentId: String?,
    isStackedLayer: Boolean,
    onClose: () -> Unit,
    onSave: suspend (NoteDraft, closeAfterSave: Boolean) -> Unit,
    onTogglePreviewCheckboxPersist: (noteId: String, updatedMarkdown: String, draft: NoteDraft) -> Unit,
    onDeleteConfirmed: (String) -> Unit,
    onImportFilesForNote: suspend (noteId: String, paths: List<String>) -> List<AttachmentImportOutcome>,
    onOpenLightbox: (Attachment) -> Unit,
    onRemoveAttachment: (noteId: String, Attachment) -> Unit
) {
    var title by remember(existingNote?.id) {
        mutableStateOf(existingNote?.title.orEmpty())
    }
    var contentField by remember(existingNote?.id) {
        val text = existingNote?.contentMarkdown.orEmpty()
        mutableStateOf(TextFieldValue(text = text, selection = TextRange(text.length)))
    }
    var subjectId by remember(existingNote?.id, initialSubjectId) {
        mutableStateOf(existingNote?.subjectId ?: initialSubjectId)
    }
    val scheduleBlockId = existingNote?.scheduleBlockId ?: initialScheduleBlockId
    val assignmentId = existingNote?.assignmentId ?: initialAssignmentId

    val coroutineScope = rememberCoroutineScope()
    var isPreviewMode by remember(existingNote?.id) { mutableStateOf(false) }
    var errors by remember(existingNote?.id) { mutableStateOf(NoteValidationErrors()) }
    var attemptedSubmit by remember(existingNote?.id) { mutableStateOf(false) }
    var isSaving by remember(existingNote?.id) { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    fun currentDraft() = NoteDraft(
        title = title,
        contentMarkdown = contentField.text,
        subjectId = subjectId,
        scheduleBlockId = scheduleBlockId,
        assignmentId = assignmentId
    )

    fun revalidateIfNeeded(draft: NoteDraft = currentDraft()) {
        if (attemptedSubmit) {
            errors = NoteValidator.validate(draft)
        }
    }

    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val hPad = if (isCompact) 16.dp else 24.dp
    val selectedSubject = subjectId?.let { id -> subjects.firstOrNull { it.id == id } }
    val accentColor = selectedSubject?.let { SubjectColorPalette.parseHexColor(it.colorHex) }
        ?: BoardBuddyColors.BrandPrimary

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(accentColor)
        )

        // Header
        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            Text(
                                text = if (existingNote == null) "New Note" else "Edit Note",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    linkedAssignment != null -> "Attached to Deadline: ${linkedAssignment.title}"
                                    linkedScheduleBlock != null -> "Attached to Class: ${linkedScheduleBlock.title}"
                                    selectedSubject != null -> "${selectedSubject.code} — ${selectedSubject.name}"
                                    else -> "Standalone Markdown Note"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (existingNote != null) {
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(
                                    imageVector = BoardBuddyIcons.Delete,
                                    contentDescription = "Delete note",
                                    tint = BoardBuddyColors.Danger
                                )
                            }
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !isPreviewMode,
                        onClick = { isPreviewMode = false },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Edit") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    FilterChip(
                        selected = isPreviewMode,
                        onClick = { isPreviewMode = true },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Eye,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Preview") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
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
                    Column {
                        Text(
                            text = if (existingNote == null) "New Note" else "Edit Note",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = when {
                                linkedAssignment != null -> "Attached to Deadline: ${linkedAssignment.title}"
                                linkedScheduleBlock != null -> "Attached to Class: ${linkedScheduleBlock.title}"
                                selectedSubject != null -> "${selectedSubject.code} — ${selectedSubject.name}"
                                else -> "Standalone Markdown Note"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = !isPreviewMode,
                        onClick = { isPreviewMode = false },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Edit") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    FilterChip(
                        selected = isPreviewMode,
                        onClick = { isPreviewMode = true },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Eye,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Preview") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )

                    if (existingNote != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = BoardBuddyIcons.Delete,
                                contentDescription = "Delete note",
                                tint = BoardBuddyColors.Danger
                            )
                        }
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
            // Linked Subject Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Subject Scope", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = subjectId == null,
                        onClick = { subjectId = null },
                        label = { Text("Standalone") },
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
                            onClick = { subjectId = subj.id },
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
                label = { Text("Note Title *") },
                placeholder = { Text("e.g., Week 4 Lecture Summary or Exam Checklist") },
                singleLine = true,
                isError = errors.titleError != null,
                supportingText = errors.titleError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )

            if (!isPreviewMode) {
                // Lightweight Markdown Toolbar (Guardrail #2)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BoardBuddyColors.SurfaceMuted,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isCompact) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MarkdownToolbarAction.entries.forEach { action ->
                                OutlinedButton(
                                    onClick = {
                                        val (updated, newCursor) = MarkdownEngine.insertSyntax(
                                            text = contentField.text,
                                            selectionStart = contentField.selection.start,
                                            selectionEnd = contentField.selection.end,
                                            action = action
                                        )
                                        contentField = TextFieldValue(
                                            text = updated,
                                            selection = TextRange(newCursor)
                                        )
                                        revalidateIfNeeded(currentDraft().copy(contentMarkdown = updated))
                                    },
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text(action.label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MarkdownToolbarAction.entries.forEach { action ->
                                OutlinedButton(
                                    onClick = {
                                        val (updated, newCursor) = MarkdownEngine.insertSyntax(
                                            text = contentField.text,
                                            selectionStart = contentField.selection.start,
                                            selectionEnd = contentField.selection.end,
                                            action = action
                                        )
                                        contentField = TextFieldValue(
                                            text = updated,
                                            selection = TextRange(newCursor)
                                        )
                                        revalidateIfNeeded(currentDraft().copy(contentMarkdown = updated))
                                    },
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(action.label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = contentField,
                    onValueChange = {
                        contentField = it
                        revalidateIfNeeded(currentDraft().copy(contentMarkdown = it.text))
                    },
                    label = { Text("Markdown Content") },
                    placeholder = {
                        Text("# Lecture Notes\n- Key takeaway\n- [ ] Review Chapter 4")
                    },
                    minLines = if (isCompact) 6 else 9,
                    maxLines = 18,
                    isError = errors.contentError != null,
                    supportingText = errors.contentError?.let { msg -> { Text(msg) } },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                // Preview Mode with Clickable Interactive Checkboxes
                MarkdownPreviewCard(
                    markdown = contentField.text,
                    onToggleCheckbox = { lineIndex ->
                        val updatedMarkdown = MarkdownEngine.toggleCheckboxAtLine(contentField.text, lineIndex)
                        contentField = TextFieldValue(
                            text = updatedMarkdown,
                            selection = TextRange(updatedMarkdown.length)
                        )
                        val updatedDraft = currentDraft().copy(contentMarkdown = updatedMarkdown)
                        val validation = validatePreviewCheckboxToggle(updatedDraft)
                        if (existingNote != null) {
                            if (validation.isValid) {
                                errors = validation
                                onTogglePreviewCheckboxPersist(
                                    existingNote.id,
                                    updatedMarkdown,
                                    updatedDraft
                                )
                            } else {
                                attemptedSubmit = true
                                errors = validation
                            }
                        } else {
                            revalidateIfNeeded(updatedDraft)
                        }
                    }
                )
            }

            HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

            if (existingNote != null) {
                AttachmentSection(
                    attachments = attachmentsForNote,
                    resolvePath = resolveAttachmentPath,
                    onImportPaths = { paths -> onImportFilesForNote(existingNote.id, paths) },
                    onOpenLightbox = onOpenLightbox,
                    onRemoveAttachment = { att -> onRemoveAttachment(existingNote.id, att) },
                    title = "Note Attachments"
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BoardBuddyColors.SurfaceMuted,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Files & Images", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Save this note first to attach images, PDFs, or study documents.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (title.trim().isNotEmpty()) {
                            Spacer(modifier = Modifier.width(12.dp))
                            OutlinedButton(
                                enabled = !isSaving,
                                onClick = {
                                    if (isSaving) return@OutlinedButton
                                    attemptedSubmit = true
                                    val draft = currentDraft()
                                    val validation = NoteValidator.validate(draft)
                                    errors = validation
                                    if (validation.isValid) {
                                        isSaving = true
                                        coroutineScope.launch {
                                            try {
                                                onSave(draft.normalized(), false)
                                            } finally {
                                                isSaving = false
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(if (isSaving) "Saving..." else "Save & Attach")
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = if (isCompact) 12.dp else 16.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onClose) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@Button
                    attemptedSubmit = true
                    val draft = currentDraft()
                    val validation = NoteValidator.validate(draft)
                    errors = validation
                    if (validation.isValid) {
                        isSaving = true
                        coroutineScope.launch {
                            try {
                                onSave(draft.normalized(), true)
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
                        existingNote == null -> "Save Note"
                        else -> "Save Changes"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showDeleteDialog && existingNote != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete note?") },
            text = {
                Text(
                    "\"${existingNote.title}\" and any unlinked-only attachments will be removed.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirmed(existingNote.id)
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
private fun MarkdownPreviewCard(
    markdown: String,
    onToggleCheckbox: (lineIndex: Int) -> Unit
) {
    val blocks = remember(markdown) { MarkdownEngine.parseBlocks(markdown) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (blocks.isEmpty()) {
                Text(
                    text = "Nothing to preview yet. Switch to Edit to write Markdown.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoardBuddyColors.TextMuted
                )
            } else {
                blocks.forEach { block ->
                    when (block) {
                        is MarkdownBlock.BlankLine -> Spacer(modifier = Modifier.height(4.dp))
                        is MarkdownBlock.Heading -> {
                            val fontSize = when (block.level) {
                                1 -> 20.sp
                                2 -> 17.sp
                                else -> 15.sp
                            }
                            Text(
                                text = buildInlineBoldText(block.text),
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                color = BoardBuddyColors.TextPrimary
                            )
                        }
                        is MarkdownBlock.BulletItem -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text("•", fontWeight = FontWeight.Bold, color = BoardBuddyColors.BrandPrimary)
                                Text(
                                    text = buildInlineBoldText(block.text),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        is MarkdownBlock.ChecklistItem -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onToggleCheckbox(block.lineIndex) }
                                    .padding(vertical = 3.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(if (block.checked) BoardBuddyColors.Success else Color.Transparent)
                                        .border(
                                            width = 1.6.dp,
                                            color = if (block.checked) BoardBuddyColors.Success else BoardBuddyColors.BorderStrong,
                                            shape = RoundedCornerShape(5.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (block.checked) {
                                        Icon(
                                            imageVector = BoardBuddyIcons.Check,
                                            contentDescription = "Checked",
                                            tint = BoardBuddyColors.OnSuccess,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildInlineBoldText(block.text),
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (block.checked) BoardBuddyColors.TextMuted else BoardBuddyColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        is MarkdownBlock.Paragraph -> {
                            Text(
                                text = buildInlineBoldText(block.text),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildInlineBoldText(input: String): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < input.length) {
        val open = input.indexOf("**", startIndex = index)
        if (open < 0) {
            append(input.substring(index))
            break
        }
        val close = input.indexOf("**", startIndex = open + 2)
        if (close < 0) {
            append(input.substring(index))
            break
        }
        if (open > index) {
            append(input.substring(index, open))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(input.substring(open + 2, close))
        }
        index = close + 2
    }
}
