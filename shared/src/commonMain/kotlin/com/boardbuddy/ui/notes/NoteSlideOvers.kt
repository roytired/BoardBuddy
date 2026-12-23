package com.boardbuddy.ui.notes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.boardbuddy.ui.components.BoardBuddyButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.boardbuddy.ui.components.BoardBuddyIconButton
import androidx.compose.material3.MaterialTheme
import com.boardbuddy.ui.components.BoardBuddyOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.boardbuddy.ui.components.BoardBuddyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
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
import com.boardbuddy.ui.components.BoardBuddyFilterChip
import com.boardbuddy.ui.components.ConfirmDeleteDialog
import com.boardbuddy.ui.components.SubjectChipSelector
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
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
    onTogglePreviewCheckboxPersist: (noteId: String, draft: NoteDraft) -> Unit,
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

    fun submitSave(closeAfterSave: Boolean) {
        if (isSaving) return
        attemptedSubmit = true
        val draft = currentDraft()
        val validation = NoteValidator.validate(draft)
        errors = validation
        if (validation.isValid) {
            isSaving = true
            coroutineScope.launch {
                try {
                    onSave(draft.normalized(), closeAfterSave)
                } finally {
                    isSaving = false
                }
            }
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
        val headerTitleRow: @Composable (Modifier) -> Unit = { titleModifier ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp),
                modifier = titleModifier
            ) {
                if (isStackedLayer) {
                    BoardBuddyIconButton(onClick = onClose) {
                        Icon(
                            imageVector = BoardBuddyIcons.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
                val subtitle = when {
                    linkedAssignment != null -> "Attached to Deadline: ${linkedAssignment.title}"
                    linkedScheduleBlock != null -> "Attached to Class: ${linkedScheduleBlock.title}"
                    selectedSubject != null -> "${selectedSubject.code} — ${selectedSubject.name}"
                    else -> "Standalone Markdown Note"
                }
                Column(modifier = if (isCompact) Modifier.weight(1f) else Modifier) {
                    Text(
                        text = if (existingNote == null) "New Note" else "Edit Note",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = if (isCompact) 1 else Int.MAX_VALUE,
                        overflow = if (isCompact) TextOverflow.Ellipsis else TextOverflow.Clip
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (isCompact) 1 else Int.MAX_VALUE,
                        overflow = if (isCompact) TextOverflow.Ellipsis else TextOverflow.Clip
                    )
                }
            }
        }
        val modeChips: @Composable () -> Unit = {
            BoardBuddyFilterChip(
                selected = !isPreviewMode,
                onClick = { isPreviewMode = false },
                leadingIcon = {
                    Icon(
                        imageVector = BoardBuddyIcons.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = { Text("Edit") }
            )
            BoardBuddyFilterChip(
                selected = isPreviewMode,
                onClick = { isPreviewMode = true },
                leadingIcon = {
                    Icon(
                        imageVector = BoardBuddyIcons.Eye,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = { Text("Preview") }
            )
        }
        val headerEndActions: @Composable () -> Unit = {
            if (existingNote != null) {
                BoardBuddyIconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = BoardBuddyIcons.Delete,
                        contentDescription = "Delete note",
                        tint = BoardBuddyColors.Danger
                    )
                }
            }

            BoardBuddyIconButton(onClick = onClose) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = "Close panel",
                    tint = BoardBuddyColors.TextSecondary
                )
            }
        }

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
                    headerTitleRow(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        headerEndActions()
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    modeChips()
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
                headerTitleRow(Modifier.weight(1f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    modeChips()
                    headerEndActions()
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
                    SubjectChipSelector(
                        subjects = subjects,
                        selectedSubjectId = subjectId,
                        onSelectSubject = { subjectId = it.id },
                        nullOptionLabel = "Standalone",
                        onSelectNull = { subjectId = null }
                    )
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

            AnimatedContent(
                targetState = isPreviewMode,
                transitionSpec = {
                    (fadeIn(tween(160, easing = BoardBuddyMotion.EmphasizedDecelerate)) +
                        slideInVertically(tween(160, easing = BoardBuddyMotion.EmphasizedDecelerate)) { 10 })
                        .togetherWith(fadeOut(tween(100, easing = BoardBuddyMotion.StandardEasing)))
                        .using(SizeTransform(clip = false))
                },
                label = "noteEditorModeTransition"
            ) { preview ->
                if (!preview) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Lightweight Markdown Toolbar (Guardrail #2)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BoardBuddyColors.SurfaceMuted,
                            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val toolbarButtons: @Composable () -> Unit = {
                                MarkdownToolbarAction.entries.forEach { action ->
                                    BoardBuddyOutlinedButton(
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
                                        modifier = if (isCompact) Modifier.heightIn(min = 40.dp) else Modifier
                                    ) {
                                        Text(action.label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            if (isCompact) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    toolbarButtons()
                                }
                            } else {
                                FlowRow(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    toolbarButtons()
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
                    }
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
                            BoardBuddyOutlinedButton(
                                enabled = !isSaving,
                                onClick = { submitSave(closeAfterSave = false) },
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
            BoardBuddyTextButton(onClick = onClose) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(10.dp))
            BoardBuddyButton(
                enabled = !isSaving,
                onClick = { submitSave(closeAfterSave = true) },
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
        ConfirmDeleteDialog(
            title = "Delete note?",
            message = "\"${existingNote.title}\" and any unlinked-only attachments will be removed.",
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                onDeleteConfirmed(existingNote.id)
            }
        )
    }
}
