package com.boardbuddy.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.boardbuddy.data.BoardBuddyRepositories
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.ui.components.SlideOverNotFoundState
import com.boardbuddy.ui.deadlines.AssignmentDetailSlideOver
import com.boardbuddy.ui.deadlines.AssignmentFormSlideOver
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.notes.NoteEditorSlideOver
import com.boardbuddy.ui.schedule.ScheduleBlockFormSlideOver
import com.boardbuddy.ui.schedule.ScheduleDetailSlideOver
import com.boardbuddy.ui.schedule.ScheduleOverrideFormSlideOver
import com.boardbuddy.ui.subjects.SubjectDetailSlideOver
import com.boardbuddy.ui.subjects.SubjectFormSlideOver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

internal suspend fun executeFormSaveSafely(
    errorPrefix: String,
    onError: (String) -> Unit,
    block: suspend () -> Unit
) {
    try {
        block()
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        onError("$errorPrefix: ${t.message ?: "Unexpected error"}")
    }
}

@Composable
internal fun BoardBuddySlideOverContent(
    layer: BoardBuddySlideOver,
    depthIndex: Int,
    workspace: WorkspaceSnapshot,
    today: LocalDate,
    currentMinute: Int,
    repositories: BoardBuddyRepositories,
    coroutineScope: CoroutineScope,
    actionQueue: SequentialActionQueue,
    snackbarHostState: SnackbarHostState,
    importPathsForTarget: suspend (AttachmentTargetType, String, List<String>) -> List<AttachmentImportOutcome>,
    removeAttachmentFromTarget: (AttachmentTargetType, String, Attachment) -> Unit,
    onToggleAssignmentDone: (Assignment) -> Unit,
    onUpdateSlideOverStack: ((SlideOverStack<BoardBuddySlideOver>) -> SlideOverStack<BoardBuddySlideOver>) -> Unit,
    onOpenLightbox: (Attachment) -> Unit,
    onReminderDataChanged: () -> Unit
) {
    fun popIfTopMatches() {
        onUpdateSlideOverStack { current ->
            if (current.top == layer) current.pop() else current
        }
    }

    fun clearIfTopMatches() {
        onUpdateSlideOverStack { current ->
            if (current.top == layer) current.clear() else current
        }
    }

    suspend fun runFormSave(errorPrefix: String, block: suspend () -> Unit) {
        executeFormSaveSafely(
            errorPrefix = errorPrefix,
            onError = { message ->
                coroutineScope.launchSafely {
                    snackbarHostState.showSnackbar(message)
                }
            },
            block = block
        )
    }

    fun deleteEntityAndCleanup(
        errorPrefix: String,
        targetType: AttachmentTargetType,
        targetId: String,
        clearStack: Boolean,
        notifyReminders: Boolean,
        deletedMessage: String,
        deleteAction: suspend () -> Boolean
    ) {
        coroutineScope.launchSafely(snackbarHostState, errorPrefix) {
            val deleted = deleteAction()
            if (deleted) {
                withContext(NonCancellable) {
                    repositories.attachments.cleanupLinksForDeletedTarget(targetType, targetId)
                }
            }
            if (clearStack) clearIfTopMatches() else popIfTopMatches()
            if (deleted) {
                if (notifyReminders) onReminderDataChanged()
                snackbarHostState.showSnackbar(deletedMessage)
            }
        }
    }

    when (layer) {
        is BoardBuddySlideOver.SubjectDetail -> {
            val item = workspace.subjectsWithStats.firstOrNull { it.subject.id == layer.subjectId }
            val subjectBlocks = remember(workspace.scheduleBlocks, layer.subjectId) {
                workspace.scheduleBlocks.filter { it.subjectId == layer.subjectId }
            }
            val subjectAssignments = remember(workspace.assignments, layer.subjectId) {
                workspace.assignments.filter { it.subjectId == layer.subjectId }
            }
            val subjectNotes = remember(workspace.notes, layer.subjectId) {
                workspace.notes.filter { it.subjectId == layer.subjectId }
            }
            val subjectAttachments = workspace.attachmentsForTarget(AttachmentTargetType.SUBJECT, layer.subjectId)

            SubjectDetailSlideOver(
                subjectWithStats = item,
                blocksForSubject = subjectBlocks,
                assignmentsForSubject = subjectAssignments,
                notesForSubject = subjectNotes,
                attachmentsForSubject = subjectAttachments,
                noteAttachmentCountById = workspace.noteAttachmentCountById,
                today = today,
                currentMinute = currentMinute,
                resolveAttachmentPath = repositories.attachments::resolveAttachmentPath,
                onClose = ::popIfTopMatches,
                onEdit = { subjectId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.SubjectForm(editingSubjectId = subjectId)
                        )
                    }
                },
                onDeleteConfirmed = { subjectId ->
                    deleteEntityAndCleanup(
                        errorPrefix = "Failed to delete subject",
                        targetType = AttachmentTargetType.SUBJECT,
                        targetId = subjectId,
                        clearStack = true,
                        notifyReminders = true,
                        deletedMessage = "Subject deleted",
                        deleteAction = { repositories.subjects.deleteSubject(subjectId) }
                    )
                },
                onAddScheduleBlock = { subjectId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.ScheduleBlockForm(initialSubjectId = subjectId)
                        )
                    }
                },
                onEditScheduleBlock = { blockId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.ScheduleBlockForm(editingBlockId = blockId)
                        )
                    }
                },
                onAddAssignment = { subjectId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.AssignmentForm(initialSubjectId = subjectId)
                        )
                    }
                },
                onOpenAssignment = { assignmentId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.AssignmentDetail(assignmentId)
                        )
                    }
                },
                onToggleAssignmentDone = onToggleAssignmentDone,
                onAddNote = { subjectId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.NoteEditor(initialSubjectId = subjectId)
                        )
                    }
                },
                onOpenNote = { noteId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                        )
                    }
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
                workspace.subjectsById[id]
            }
            if (layer.editingSubjectId != null && editingSubject == null) {
                SlideOverNotFoundState(
                    message = "Subject not found.",
                    onClose = ::popIfTopMatches
                )
            } else {
                SubjectFormSlideOver(
                    existingSubject = editingSubject,
                    isStackedLayer = depthIndex > 0,
                    onCancel = ::popIfTopMatches,
                    onSave = { draft ->
                        runFormSave("Failed to save subject") {
                            if (layer.editingSubjectId == null) {
                                val created = repositories.subjects.createSubject(draft)
                                onUpdateSlideOverStack {
                                    SlideOverStack.single(BoardBuddySlideOver.SubjectDetail(created.id))
                                }
                                coroutineScope.launchSafely {
                                    snackbarHostState.showSnackbar("Created ${created.code}")
                                }
                            } else {
                                val updated = repositories.subjects.updateSubject(
                                    id = layer.editingSubjectId,
                                    draft = draft
                                )
                                popIfTopMatches()
                                if (updated != null) {
                                    onReminderDataChanged()
                                    coroutineScope.launchSafely {
                                        snackbarHostState.showSnackbar("Updated ${updated.code}")
                                    }
                                } else {
                                    coroutineScope.launchSafely {
                                        snackbarHostState.showSnackbar(
                                            "Could not save changes because this item no longer exists."
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }

        is BoardBuddySlideOver.ScheduleDetail -> {
            val block = workspace.scheduleBlocks.firstOrNull { it.id == layer.blockId }
            val resolvedInstance = remember(
                block,
                workspace.scheduleOverrides,
                workspace.subjectsById,
                layer.originalOccurrenceDate
            ) {
                block?.let { blk ->
                    val matchingOverride = workspace.scheduleOverrides.firstOrNull {
                        it.blockId == blk.id && it.occurrenceDate == layer.originalOccurrenceDate
                    }
                    val targetDate = matchingOverride?.overrideDate ?: layer.originalOccurrenceDate
                    ScheduleEngine.expandRange(
                        blocks = listOf(blk),
                        overrides = workspace.scheduleOverrides,
                        subjectsById = workspace.subjectsById,
                        startDate = targetDate,
                        endDate = targetDate
                    ).firstOrNull {
                        it.blockId == blk.id && it.originalOccurrenceDate == layer.originalOccurrenceDate
                    }
                }
            }
            val dayOverlaps = remember(
                resolvedInstance,
                workspace.scheduleBlocks,
                workspace.scheduleOverrides,
                workspace.subjectsById
            ) {
                if (resolvedInstance != null) {
                    val dayInstances = ScheduleEngine.expandRange(
                        blocks = workspace.scheduleBlocks,
                        overrides = workspace.scheduleOverrides,
                        subjectsById = workspace.subjectsById,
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
            }
            val blockNotes = remember(workspace.notes, layer.blockId) {
                workspace.notes.filter { it.scheduleBlockId == layer.blockId }
            }
            val blockAttachments = workspace.attachmentsForTarget(AttachmentTargetType.SCHEDULE_BLOCK, layer.blockId)

            ScheduleDetailSlideOver(
                instance = resolvedInstance,
                subject = resolvedInstance?.subjectId?.let { workspace.subjectsById[it] },
                overlappingInstances = dayOverlaps,
                attachedNotes = blockNotes,
                attachments = blockAttachments,
                noteAttachmentCountById = workspace.noteAttachmentCountById,
                defaultClassReminderMinutes = workspace.appSettings.defaultClassReminderMinutes,
                resolveAttachmentPath = repositories.attachments::resolveAttachmentPath,
                onClose = ::popIfTopMatches,
                onEditOccurrence = { inst ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.ScheduleOverrideForm(inst)
                        )
                    }
                },
                onEditSeries = { blockId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.ScheduleBlockForm(editingBlockId = blockId)
                        )
                    }
                },
                onCancelOccurrence = { blockId, occurrenceDate ->
                    coroutineScope.launchSafely(snackbarHostState, "Failed to cancel session") {
                        repositories.schedule.cancelOccurrence(blockId, occurrenceDate)
                        onReminderDataChanged()
                        clearIfTopMatches()
                        snackbarHostState.showSnackbar(
                            "Canceled session on ${ScheduleEngine.formatShortDate(occurrenceDate)}"
                        )
                    }
                },
                onRestoreOccurrence = { blockId, occurrenceDate ->
                    coroutineScope.launchSafely(snackbarHostState, "Failed to revert session") {
                        repositories.schedule.restoreOccurrence(blockId, occurrenceDate)
                        onReminderDataChanged()
                        snackbarHostState.showSnackbar("Reverted session to weekly series")
                    }
                },
                onDeleteBlockConfirmed = { blockId ->
                    deleteEntityAndCleanup(
                        errorPrefix = "Failed to delete schedule block",
                        targetType = AttachmentTargetType.SCHEDULE_BLOCK,
                        targetId = blockId,
                        clearStack = true,
                        notifyReminders = true,
                        deletedMessage = "Schedule block deleted",
                        deleteAction = { repositories.schedule.deleteBlock(blockId) }
                    )
                },
                onAddNote = { blockId, subjectId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.NoteEditor(
                                initialSubjectId = subjectId,
                                initialScheduleBlockId = blockId
                            )
                        )
                    }
                },
                onOpenNote = { noteId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                        )
                    }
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
                workspace.scheduleBlocks.firstOrNull { it.id == id }
            }
            if (layer.editingBlockId != null && editingBlock == null) {
                SlideOverNotFoundState(
                    message = "Schedule block not found.",
                    onClose = ::popIfTopMatches
                )
            } else {
                ScheduleBlockFormSlideOver(
                    existingBlock = editingBlock,
                    subjects = workspace.subjects,
                    allBlocks = workspace.scheduleBlocks,
                    allOverrides = workspace.scheduleOverrides,
                    initialSubjectId = layer.initialSubjectId,
                    initialDayOfWeek = layer.initialDayOfWeek,
                    initialDate = layer.initialDate,
                    initialStartMinute = layer.initialStartMinute,
                    initialEndMinute = layer.initialEndMinute,
                    defaultClassReminderMinutes = workspace.appSettings.defaultClassReminderMinutes,
                    isStackedLayer = depthIndex > 0,
                    today = today,
                    onCancel = ::popIfTopMatches,
                    onSave = { draft ->
                        runFormSave("Failed to save schedule block") {
                            if (layer.editingBlockId == null) {
                                val created = repositories.schedule.createBlock(draft)
                                onReminderDataChanged()
                                popIfTopMatches()
                                coroutineScope.launchSafely {
                                    snackbarHostState.showSnackbar("Added ${created.title}")
                                }
                            } else {
                                val updated = repositories.schedule.updateBlock(
                                    id = layer.editingBlockId,
                                    draft = draft
                                )
                                if (updated != null) {
                                    onReminderDataChanged()
                                }
                                onUpdateSlideOverStack { current ->
                                    if (current.top != layer) return@onUpdateSlideOverStack current
                                    var nextStack = current.pop()
                                    if (updated != null) {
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
                                    }
                                    nextStack
                                }
                                coroutineScope.launchSafely {
                                    snackbarHostState.showSnackbar(
                                        if (updated != null) {
                                            "Updated ${updated.title}"
                                        } else {
                                            "Could not save changes because this item no longer exists."
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }

        is BoardBuddySlideOver.ScheduleOverrideForm -> {
            ScheduleOverrideFormSlideOver(
                instance = layer.instance,
                allBlocks = workspace.scheduleBlocks,
                allOverrides = workspace.scheduleOverrides,
                subjects = workspace.subjects,
                today = today,
                onCancel = ::popIfTopMatches,
                onRevertToSeries = {
                    runFormSave("Failed to revert session") {
                        repositories.schedule.restoreOccurrence(
                            blockId = layer.instance.blockId,
                            occurrenceDate = layer.instance.originalOccurrenceDate
                        )
                        onReminderDataChanged()
                        popIfTopMatches()
                        coroutineScope.launchSafely {
                            snackbarHostState.showSnackbar("Reverted session to weekly series")
                        }
                    }
                },
                onSave = { draft ->
                    runFormSave("Failed to update session") {
                        repositories.schedule.saveOccurrenceOverride(
                            blockId = layer.instance.blockId,
                            occurrenceDate = layer.instance.originalOccurrenceDate,
                            draft = draft
                        )
                        onReminderDataChanged()
                        popIfTopMatches()
                        coroutineScope.launchSafely {
                            snackbarHostState.showSnackbar(
                                "Updated ${ScheduleEngine.formatShortDate(layer.instance.originalOccurrenceDate)} session"
                            )
                        }
                    }
                }
            )
        }

        is BoardBuddySlideOver.AssignmentDetail -> {
            val assignment = workspace.assignments.firstOrNull { it.id == layer.assignmentId }
            val assignmentNotes = remember(workspace.notes, layer.assignmentId) {
                workspace.notes.filter { it.assignmentId == layer.assignmentId }
            }
            val assignmentAttachments = workspace.attachmentsForTarget(AttachmentTargetType.ASSIGNMENT, layer.assignmentId)

            AssignmentDetailSlideOver(
                assignment = assignment,
                subject = assignment?.subjectId?.let { workspace.subjectsById[it] },
                attachedNotes = assignmentNotes,
                attachments = assignmentAttachments,
                noteAttachmentCountById = workspace.noteAttachmentCountById,
                today = today,
                currentMinute = currentMinute,
                defaultAssignmentReminderOffsets = workspace.appSettings.defaultAssignmentReminderOffsets,
                resolveAttachmentPath = repositories.attachments::resolveAttachmentPath,
                isStackedLayer = depthIndex > 0,
                onClose = ::popIfTopMatches,
                onEdit = { id ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.AssignmentForm(editingAssignmentId = id)
                        )
                    }
                },
                onChangeStatus = { id, newStatus ->
                    actionQueue.enqueue("Failed to update assignment") {
                        repositories.assignments.updateAssignmentStatus(id, newStatus)
                        onReminderDataChanged()
                        snackbarHostState.showSnackbar("Marked ${newStatus.label}")
                    }
                },
                onDeleteConfirmed = { id ->
                    deleteEntityAndCleanup(
                        errorPrefix = "Failed to delete assignment",
                        targetType = AttachmentTargetType.ASSIGNMENT,
                        targetId = id,
                        clearStack = false,
                        notifyReminders = true,
                        deletedMessage = "Assignment deleted",
                        deleteAction = { repositories.assignments.deleteAssignment(id) }
                    )
                },
                onAddNote = { assignmentId, subjectId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.NoteEditor(
                                initialSubjectId = subjectId,
                                initialAssignmentId = assignmentId
                            )
                        )
                    }
                },
                onOpenNote = { noteId ->
                    onUpdateSlideOverStack { current ->
                        current.push(
                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                        )
                    }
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
                workspace.assignments.firstOrNull { it.id == id }
            }
            if (layer.editingAssignmentId != null && editingAssignment == null) {
                SlideOverNotFoundState(
                    message = "Assignment not found.",
                    onClose = ::popIfTopMatches
                )
            } else {
                AssignmentFormSlideOver(
                    existingAssignment = editingAssignment,
                    subjects = workspace.subjects,
                    initialSubjectId = layer.initialSubjectId,
                    initialDueDate = layer.initialDueDate,
                    defaultAssignmentReminderOffsets = workspace.appSettings.defaultAssignmentReminderOffsets,
                    isStackedLayer = depthIndex > 0,
                    today = today,
                    onCancel = ::popIfTopMatches,
                    onSave = { draft ->
                        runFormSave("Failed to save assignment") {
                            if (layer.editingAssignmentId == null) {
                                val created = repositories.assignments.createAssignment(draft)
                                onReminderDataChanged()
                                popIfTopMatches()
                                coroutineScope.launchSafely {
                                    snackbarHostState.showSnackbar("Created ${created.title}")
                                }
                            } else {
                                val updated = repositories.assignments.updateAssignment(
                                    id = layer.editingAssignmentId,
                                    draft = draft
                                )
                                popIfTopMatches()
                                if (updated != null) {
                                    onReminderDataChanged()
                                    coroutineScope.launchSafely {
                                        snackbarHostState.showSnackbar("Updated ${updated.title}")
                                    }
                                } else {
                                    coroutineScope.launchSafely {
                                        snackbarHostState.showSnackbar(
                                            "Could not save changes because this item no longer exists."
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }

        is BoardBuddySlideOver.NoteEditor -> {
            val existingNote = layer.noteId?.let { id ->
                workspace.notes.firstOrNull { it.id == id }
                    ?: layer.fallbackNote?.takeIf { it.id == id }
            }
            if (layer.noteId != null && existingNote == null) {
                SlideOverNotFoundState(
                    message = "Note not found.",
                    onClose = ::popIfTopMatches
                )
            } else {
                val linkedBlockId = existingNote?.scheduleBlockId ?: layer.initialScheduleBlockId
                val linkedAssignmentId = existingNote?.assignmentId ?: layer.initialAssignmentId
                val noteAttachments = layer.noteId?.let { id ->
                    workspace.attachmentsForTarget(AttachmentTargetType.NOTE, id)
                }.orEmpty()

                NoteEditorSlideOver(
                    existingNote = existingNote,
                    subjects = workspace.subjects,
                    linkedScheduleBlock = linkedBlockId?.let { id ->
                        workspace.scheduleBlocks.firstOrNull { it.id == id }
                    },
                    linkedAssignment = linkedAssignmentId?.let { id ->
                        workspace.assignments.firstOrNull { it.id == id }
                    },
                    attachmentsForNote = noteAttachments,
                    resolveAttachmentPath = repositories.attachments::resolveAttachmentPath,
                    initialSubjectId = layer.initialSubjectId,
                    initialScheduleBlockId = layer.initialScheduleBlockId,
                    initialAssignmentId = layer.initialAssignmentId,
                    isStackedLayer = depthIndex > 0,
                    onClose = ::popIfTopMatches,
                    onSave = { draft, closeAfterSave ->
                        runFormSave("Failed to save note") {
                            if (layer.noteId == null) {
                                val created = repositories.notes.createNote(draft)
                                if (closeAfterSave) {
                                    popIfTopMatches()
                                } else {
                                    onUpdateSlideOverStack { current ->
                                        if (current.top == layer) {
                                            current.replaceTop(
                                                BoardBuddySlideOver.NoteEditor(
                                                    noteId = created.id,
                                                    fallbackNote = created
                                                )
                                            )
                                        } else {
                                            current
                                        }
                                    }
                                }
                                coroutineScope.launchSafely {
                                    snackbarHostState.showSnackbar("Saved ${created.title}")
                                }
                            } else {
                                val updated = repositories.notes.updateNote(layer.noteId, draft)
                                if (closeAfterSave) {
                                    popIfTopMatches()
                                }
                                coroutineScope.launchSafely {
                                    snackbarHostState.showSnackbar(
                                        if (updated != null) {
                                            "Updated ${updated.title}"
                                        } else {
                                            "Could not save changes because this note no longer exists."
                                        }
                                    )
                                }
                            }
                        }
                    },
                    onTogglePreviewCheckboxPersist = { noteId, draft ->
                        actionQueue.enqueue("Failed to update note") {
                            repositories.notes.updateNote(noteId, draft)
                        }
                    },
                    onDeleteConfirmed = { noteId ->
                        deleteEntityAndCleanup(
                            errorPrefix = "Failed to delete note",
                            targetType = AttachmentTargetType.NOTE,
                            targetId = noteId,
                            clearStack = false,
                            notifyReminders = false,
                            deletedMessage = "Note deleted",
                            deleteAction = { repositories.notes.deleteNote(noteId) }
                        )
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
}
