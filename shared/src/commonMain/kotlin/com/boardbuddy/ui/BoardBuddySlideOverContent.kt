package com.boardbuddy.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.boardbuddy.data.AssignmentRepository
import com.boardbuddy.data.AttachmentRepository
import com.boardbuddy.data.NoteRepository
import com.boardbuddy.data.ScheduleRepository
import com.boardbuddy.data.SubjectRepository
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.ui.deadlines.AssignmentDetailSlideOver
import com.boardbuddy.ui.deadlines.AssignmentFormSlideOver
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.notes.NoteEditorSlideOver
import com.boardbuddy.ui.schedule.ScheduleBlockFormSlideOver
import com.boardbuddy.ui.schedule.ScheduleDetailSlideOver
import com.boardbuddy.ui.schedule.ScheduleOverrideFormSlideOver
import com.boardbuddy.ui.subjects.SubjectDetailSlideOver
import com.boardbuddy.ui.subjects.SubjectFormSlideOver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@Composable
internal fun BoardBuddySlideOverContent(
    layer: BoardBuddySlideOver,
    depthIndex: Int,
    slideOverStack: SlideOverStack<BoardBuddySlideOver>,
    subjectsWithStats: List<SubjectWithStats>,
    subjects: List<Subject>,
    subjectsById: Map<String, Subject>,
    scheduleBlocks: List<ScheduleBlock>,
    scheduleOverrides: List<ScheduleOverride>,
    assignments: List<Assignment>,
    notes: List<Note>,
    attachmentLinks: List<AttachmentLink>,
    appSettings: AppSettings,
    today: LocalDate,
    currentMinute: Int,
    subjectRepository: SubjectRepository,
    scheduleRepository: ScheduleRepository,
    assignmentRepository: AssignmentRepository,
    noteRepository: NoteRepository,
    attachmentRepository: AttachmentRepository,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    attachmentsForTarget: (AttachmentTargetType, String) -> List<Attachment>,
    importPathsForTarget: suspend (AttachmentTargetType, String, List<String>) -> List<AttachmentImportOutcome>,
    removeAttachmentFromTarget: (AttachmentTargetType, String, Attachment) -> Unit,
    onToggleAssignmentDone: (Assignment) -> Unit,
    onSetSlideOverStack: (SlideOverStack<BoardBuddySlideOver>) -> Unit,
    onOpenLightbox: (Attachment) -> Unit,
    onReminderDataChanged: () -> Unit
) {
    when (layer) {
        is BoardBuddySlideOver.SubjectDetail -> {
            val item = subjectsWithStats.firstOrNull { it.subject.id == layer.subjectId }
            val subjectBlocks = scheduleBlocks.filter { it.subjectId == layer.subjectId }
            val subjectAssignments = assignments.filter { it.subjectId == layer.subjectId }
            val subjectNotes = notes.filter { it.subjectId == layer.subjectId }
            val subjectAttachments = attachmentsForTarget(AttachmentTargetType.SUBJECT, layer.subjectId)

            SubjectDetailSlideOver(
                subjectWithStats = item,
                blocksForSubject = subjectBlocks,
                assignmentsForSubject = subjectAssignments,
                notesForSubject = subjectNotes,
                attachmentsForSubject = subjectAttachments,
                allAttachmentLinks = attachmentLinks,
                today = today,
                currentMinute = currentMinute,
                resolveAttachmentPath = attachmentRepository::resolveAttachmentPath,
                onClose = { onSetSlideOverStack(slideOverStack.pop()) },
                onEdit = { subjectId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.SubjectForm(editingSubjectId = subjectId)
                        )
                    )
                },
                onDeleteConfirmed = { subjectId ->
                    coroutineScope.launch {
                        attachmentRepository.cleanupLinksForDeletedTarget(
                            AttachmentTargetType.SUBJECT,
                            subjectId
                        )
                        val deleted = subjectRepository.deleteSubject(subjectId)
                        onSetSlideOverStack(slideOverStack.clear())
                        if (deleted) {
                            onReminderDataChanged()
                            snackbarHostState.showSnackbar("Subject deleted")
                        }
                    }
                },
                onAddScheduleBlock = { subjectId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.ScheduleBlockForm(initialSubjectId = subjectId)
                        )
                    )
                },
                onEditScheduleBlock = { blockId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.ScheduleBlockForm(editingBlockId = blockId)
                        )
                    )
                },
                onAddAssignment = { subjectId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.AssignmentForm(initialSubjectId = subjectId)
                        )
                    )
                },
                onOpenAssignment = { assignmentId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.AssignmentDetail(assignmentId)
                        )
                    )
                },
                onToggleAssignmentDone = onToggleAssignmentDone,
                onAddNote = { subjectId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.NoteEditor(initialSubjectId = subjectId)
                        )
                    )
                },
                onOpenNote = { noteId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                        )
                    )
                },
                onImportFilesForSubject = { subjectId, paths ->
                    importPathsForTarget(AttachmentTargetType.SUBJECT, subjectId, paths)
                },
                onOpenLightbox = onOpenLightbox,
                onRemoveAttachmentFromSubject = { subjectId, att ->
                    removeAttachmentFromTarget(AttachmentTargetType.SUBJECT, subjectId, att)
                }
            )
        }

        is BoardBuddySlideOver.SubjectForm -> {
            val editingSubject = layer.editingSubjectId?.let { id ->
                subjectsById[id]
            }
            SubjectFormSlideOver(
                existingSubject = editingSubject,
                isStackedLayer = depthIndex > 0,
                onCancel = { onSetSlideOverStack(slideOverStack.pop()) },
                onSave = { draft ->
                    if (layer.editingSubjectId == null) {
                        val created = subjectRepository.createSubject(draft)
                        onSetSlideOverStack(
                            SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.SubjectDetail(created.id))
                            )
                        )
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Created ${created.code}")
                        }
                    } else {
                        val updated = subjectRepository.updateSubject(
                            id = layer.editingSubjectId,
                            draft = draft
                        )
                        onSetSlideOverStack(slideOverStack.pop())
                        if (updated != null) {
                            onReminderDataChanged()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Updated ${updated.code}")
                            }
                        }
                    }
                }
            )
        }

        is BoardBuddySlideOver.ScheduleDetail -> {
            val block = scheduleBlocks.firstOrNull { it.id == layer.blockId }
            val resolvedInstance = block?.let { blk ->
                val matchingOverride = scheduleOverrides.firstOrNull {
                    it.blockId == blk.id && it.occurrenceDate == layer.originalOccurrenceDate
                }
                val targetDate = matchingOverride?.overrideDate ?: layer.originalOccurrenceDate
                ScheduleEngine.expandRange(
                    blocks = listOf(blk),
                    overrides = scheduleOverrides,
                    subjectsById = subjectsById,
                    startDate = targetDate,
                    endDate = targetDate
                ).firstOrNull {
                    it.blockId == blk.id && it.originalOccurrenceDate == layer.originalOccurrenceDate
                }
            }
            val dayOverlaps = if (resolvedInstance != null) {
                val dayInstances = ScheduleEngine.expandRange(
                    blocks = scheduleBlocks,
                    overrides = scheduleOverrides,
                    subjectsById = subjectsById,
                    startDate = resolvedInstance.effectiveDate,
                    endDate = resolvedInstance.effectiveDate
                )
                ScheduleEngine.findOverlaps(
                    candidateDate = resolvedInstance.effectiveDate,
                    startMinute = resolvedInstance.startMinute,
                    endMinute = resolvedInstance.endMinute,
                    existingInstances = dayInstances,
                    ignoreBlockId = resolvedInstance.blockId,
                    ignoreOriginalDate = resolvedInstance.originalOccurrenceDate
                )
            } else {
                emptyList()
            }
            val blockNotes = notes.filter { it.scheduleBlockId == layer.blockId }
            val blockAttachments = attachmentsForTarget(AttachmentTargetType.SCHEDULE_BLOCK, layer.blockId)

            ScheduleDetailSlideOver(
                instance = resolvedInstance,
                subject = resolvedInstance?.subjectId?.let { subjectsById[it] },
                overlappingInstances = dayOverlaps,
                attachedNotes = blockNotes,
                attachments = blockAttachments,
                allAttachmentLinks = attachmentLinks,
                defaultClassReminderMinutes = appSettings.defaultClassReminderMinutes,
                resolveAttachmentPath = attachmentRepository::resolveAttachmentPath,
                onClose = { onSetSlideOverStack(slideOverStack.pop()) },
                onEditOccurrence = { inst ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.ScheduleOverrideForm(inst)
                        )
                    )
                },
                onEditSeries = { blockId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.ScheduleBlockForm(editingBlockId = blockId)
                        )
                    )
                },
                onCancelOccurrence = { blockId, occurrenceDate ->
                    coroutineScope.launch {
                        scheduleRepository.cancelOccurrence(blockId, occurrenceDate)
                        onReminderDataChanged()
                        onSetSlideOverStack(slideOverStack.clear())
                        snackbarHostState.showSnackbar(
                            "Canceled session on ${ScheduleEngine.formatShortDate(occurrenceDate)}"
                        )
                    }
                },
                onRestoreOccurrence = { blockId, occurrenceDate ->
                    coroutineScope.launch {
                        scheduleRepository.restoreOccurrence(blockId, occurrenceDate)
                        onReminderDataChanged()
                        snackbarHostState.showSnackbar("Reverted session to weekly series")
                    }
                },
                onDeleteBlockConfirmed = { blockId ->
                    coroutineScope.launch {
                        attachmentRepository.cleanupLinksForDeletedTarget(
                            AttachmentTargetType.SCHEDULE_BLOCK,
                            blockId
                        )
                        val deleted = scheduleRepository.deleteBlock(blockId)
                        onSetSlideOverStack(slideOverStack.clear())
                        if (deleted) {
                            onReminderDataChanged()
                            snackbarHostState.showSnackbar("Schedule block deleted")
                        }
                    }
                },
                onAddNote = { blockId, subjectId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.NoteEditor(
                                initialSubjectId = subjectId,
                                initialScheduleBlockId = blockId
                            )
                        )
                    )
                },
                onOpenNote = { noteId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                        )
                    )
                },
                onImportFiles = { blockId, paths ->
                    importPathsForTarget(AttachmentTargetType.SCHEDULE_BLOCK, blockId, paths)
                },
                onOpenLightbox = onOpenLightbox,
                onRemoveAttachment = { blockId, att ->
                    removeAttachmentFromTarget(AttachmentTargetType.SCHEDULE_BLOCK, blockId, att)
                }
            )
        }

        is BoardBuddySlideOver.ScheduleBlockForm -> {
            val editingBlock = layer.editingBlockId?.let { id ->
                scheduleBlocks.firstOrNull { it.id == id }
            }
            ScheduleBlockFormSlideOver(
                existingBlock = editingBlock,
                subjects = subjects,
                allBlocks = scheduleBlocks,
                allOverrides = scheduleOverrides,
                initialSubjectId = layer.initialSubjectId,
                initialDayOfWeek = layer.initialDayOfWeek,
                initialDate = layer.initialDate,
                initialStartMinute = layer.initialStartMinute,
                initialEndMinute = layer.initialEndMinute,
                defaultClassReminderMinutes = appSettings.defaultClassReminderMinutes,
                isStackedLayer = depthIndex > 0,
                onCancel = { onSetSlideOverStack(slideOverStack.pop()) },
                onSave = { draft ->
                    if (layer.editingBlockId == null) {
                        val created = scheduleRepository.createBlock(draft)
                        onReminderDataChanged()
                        onSetSlideOverStack(slideOverStack.pop())
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Added ${created.title}")
                        }
                    } else {
                        val updated = scheduleRepository.updateBlock(
                            id = layer.editingBlockId,
                            draft = draft
                        )
                        var nextStack = slideOverStack.pop()
                        if (updated != null) {
                            onReminderDataChanged()
                            val topDetail = nextStack.layers.lastOrNull() as? BoardBuddySlideOver.ScheduleDetail
                            if (topDetail != null && topDetail.blockId == updated.id) {
                                val newOccurrenceDate = when {
                                    !updated.isRecurring && updated.specificDate != null ->
                                        updated.specificDate
                                    updated.isRecurring && updated.dayOfWeek != null -> {
                                        val weekDates = ScheduleEngine.weekDates(
                                            ScheduleEngine.weekStartMonday(topDetail.originalOccurrenceDate)
                                        )
                                        weekDates.firstOrNull {
                                            ScheduleEngine.isoDayOfWeek(it) == updated.dayOfWeek
                                        } ?: topDetail.originalOccurrenceDate
                                    }
                                    else -> topDetail.originalOccurrenceDate
                                }
                                nextStack = nextStack.replaceTop(
                                    topDetail.copy(originalOccurrenceDate = newOccurrenceDate)
                                )
                            }
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Updated ${updated.title}")
                            }
                        }
                        onSetSlideOverStack(nextStack)
                    }
                }
            )
        }

        is BoardBuddySlideOver.ScheduleOverrideForm -> {
            ScheduleOverrideFormSlideOver(
                instance = layer.instance,
                allBlocks = scheduleBlocks,
                allOverrides = scheduleOverrides,
                subjects = subjects,
                onCancel = { onSetSlideOverStack(slideOverStack.pop()) },
                onRevertToSeries = {
                    coroutineScope.launch {
                        scheduleRepository.restoreOccurrence(
                            blockId = layer.instance.blockId,
                            occurrenceDate = layer.instance.originalOccurrenceDate
                        )
                        onReminderDataChanged()
                        onSetSlideOverStack(slideOverStack.pop())
                        snackbarHostState.showSnackbar("Reverted session to weekly series")
                    }
                },
                onSave = { draft ->
                    scheduleRepository.saveOccurrenceOverride(
                        blockId = layer.instance.blockId,
                        occurrenceDate = layer.instance.originalOccurrenceDate,
                        draft = draft
                    )
                    onReminderDataChanged()
                    onSetSlideOverStack(slideOverStack.pop())
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            "Updated ${ScheduleEngine.formatShortDate(layer.instance.originalOccurrenceDate)} session"
                        )
                    }
                }
            )
        }

        is BoardBuddySlideOver.AssignmentDetail -> {
            val assignment = assignments.firstOrNull { it.id == layer.assignmentId }
            val assignmentNotes = notes.filter { it.assignmentId == layer.assignmentId }
            val assignmentAttachments = attachmentsForTarget(AttachmentTargetType.ASSIGNMENT, layer.assignmentId)

            AssignmentDetailSlideOver(
                assignment = assignment,
                subject = assignment?.subjectId?.let { subjectsById[it] },
                attachedNotes = assignmentNotes,
                attachments = assignmentAttachments,
                allAttachmentLinks = attachmentLinks,
                today = today,
                currentMinute = currentMinute,
                defaultAssignmentReminderOffsets = appSettings.defaultAssignmentReminderOffsets,
                resolveAttachmentPath = attachmentRepository::resolveAttachmentPath,
                isStackedLayer = depthIndex > 0,
                onClose = { onSetSlideOverStack(slideOverStack.pop()) },
                onEdit = { id ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.AssignmentForm(editingAssignmentId = id)
                        )
                    )
                },
                onChangeStatus = { id, newStatus ->
                    coroutineScope.launch {
                        assignmentRepository.updateAssignmentStatus(id, newStatus)
                        onReminderDataChanged()
                        snackbarHostState.showSnackbar("Marked ${newStatus.label}")
                    }
                },
                onDeleteConfirmed = { id ->
                    coroutineScope.launch {
                        attachmentRepository.cleanupLinksForDeletedTarget(
                            AttachmentTargetType.ASSIGNMENT,
                            id
                        )
                        val deleted = assignmentRepository.deleteAssignment(id)
                        onSetSlideOverStack(slideOverStack.pop())
                        if (deleted) {
                            onReminderDataChanged()
                            snackbarHostState.showSnackbar("Assignment deleted")
                        }
                    }
                },
                onAddNote = { assignmentId, subjectId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.NoteEditor(
                                initialSubjectId = subjectId,
                                initialAssignmentId = assignmentId
                            )
                        )
                    )
                },
                onOpenNote = { noteId ->
                    onSetSlideOverStack(
                        slideOverStack.push(
                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                        )
                    )
                },
                onImportFiles = { assignmentId, paths ->
                    importPathsForTarget(AttachmentTargetType.ASSIGNMENT, assignmentId, paths)
                },
                onOpenLightbox = onOpenLightbox,
                onRemoveAttachment = { assignmentId, att ->
                    removeAttachmentFromTarget(AttachmentTargetType.ASSIGNMENT, assignmentId, att)
                }
            )
        }

        is BoardBuddySlideOver.AssignmentForm -> {
            val editingAssignment = layer.editingAssignmentId?.let { id ->
                assignments.firstOrNull { it.id == id }
            }
            AssignmentFormSlideOver(
                existingAssignment = editingAssignment,
                subjects = subjects,
                initialSubjectId = layer.initialSubjectId,
                initialDueDate = layer.initialDueDate,
                defaultAssignmentReminderOffsets = appSettings.defaultAssignmentReminderOffsets,
                isStackedLayer = depthIndex > 0,
                onCancel = { onSetSlideOverStack(slideOverStack.pop()) },
                onSave = { draft ->
                    if (layer.editingAssignmentId == null) {
                        val created = assignmentRepository.createAssignment(draft)
                        onReminderDataChanged()
                        onSetSlideOverStack(slideOverStack.pop())
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Created ${created.title}")
                        }
                    } else {
                        val updated = assignmentRepository.updateAssignment(
                            id = layer.editingAssignmentId,
                            draft = draft
                        )
                        onSetSlideOverStack(slideOverStack.pop())
                        if (updated != null) {
                            onReminderDataChanged()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Updated ${updated.title}")
                            }
                        }
                    }
                }
            )
        }

        is BoardBuddySlideOver.NoteEditor -> {
            val existingNote = layer.noteId?.let { id ->
                notes.firstOrNull { it.id == id }
            }
            val linkedBlockId = existingNote?.scheduleBlockId ?: layer.initialScheduleBlockId
            val linkedAssignmentId = existingNote?.assignmentId ?: layer.initialAssignmentId
            val noteAttachments = layer.noteId?.let { id ->
                attachmentsForTarget(AttachmentTargetType.NOTE, id)
            }.orEmpty()

            NoteEditorSlideOver(
                existingNote = existingNote,
                subjects = subjects,
                linkedScheduleBlock = linkedBlockId?.let { id ->
                    scheduleBlocks.firstOrNull { it.id == id }
                },
                linkedAssignment = linkedAssignmentId?.let { id ->
                    assignments.firstOrNull { it.id == id }
                },
                attachmentsForNote = noteAttachments,
                resolveAttachmentPath = attachmentRepository::resolveAttachmentPath,
                initialSubjectId = layer.initialSubjectId,
                initialScheduleBlockId = layer.initialScheduleBlockId,
                initialAssignmentId = layer.initialAssignmentId,
                isStackedLayer = depthIndex > 0,
                onClose = { onSetSlideOverStack(slideOverStack.pop()) },
                onSave = { draft, closeAfterSave ->
                    if (layer.noteId == null) {
                        val created = noteRepository.createNote(draft)
                        if (closeAfterSave) {
                            onSetSlideOverStack(slideOverStack.pop())
                        } else {
                            onSetSlideOverStack(
                                slideOverStack.replaceTop(
                                    BoardBuddySlideOver.NoteEditor(noteId = created.id)
                                )
                            )
                        }
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Saved ${created.title}")
                        }
                    } else {
                        val updated = noteRepository.updateNote(layer.noteId, draft)
                        if (closeAfterSave) {
                            onSetSlideOverStack(slideOverStack.pop())
                        }
                        if (updated != null) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Updated ${updated.title}")
                            }
                        }
                    }
                },
                onTogglePreviewCheckboxPersist = { noteId, _, draft ->
                    coroutineScope.launch {
                        noteRepository.updateNote(noteId, draft)
                    }
                },
                onDeleteConfirmed = { noteId ->
                    coroutineScope.launch {
                        attachmentRepository.cleanupLinksForDeletedTarget(
                            AttachmentTargetType.NOTE,
                            noteId
                        )
                        val deleted = noteRepository.deleteNote(noteId)
                        onSetSlideOverStack(slideOverStack.pop())
                        if (deleted) {
                            snackbarHostState.showSnackbar("Note deleted")
                        }
                    }
                },
                onImportFilesForNote = { noteId, paths ->
                    importPathsForTarget(AttachmentTargetType.NOTE, noteId, paths)
                },
                onOpenLightbox = onOpenLightbox,
                onRemoveAttachment = { noteId, att ->
                    removeAttachmentFromTarget(AttachmentTargetType.NOTE, noteId, att)
                }
            )
        }
    }
}
