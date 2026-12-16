package com.boardbuddy.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.boardbuddy.data.AssignmentRepository
import com.boardbuddy.data.ScheduleRepository
import com.boardbuddy.data.SubjectRepository
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.ui.components.BlackboardNavigationRail
import com.boardbuddy.ui.deadlines.AssignmentDetailSlideOver
import com.boardbuddy.ui.deadlines.AssignmentFormSlideOver
import com.boardbuddy.ui.deadlines.DeadlinesScreen
import com.boardbuddy.ui.navigation.SlideOverHost
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.schedule.ScheduleBlockFormSlideOver
import com.boardbuddy.ui.schedule.ScheduleDetailSlideOver
import com.boardbuddy.ui.schedule.ScheduleOverrideFormSlideOver
import com.boardbuddy.ui.schedule.ScheduleScreen
import com.boardbuddy.ui.screens.MilestonePlaceholderScreen
import com.boardbuddy.ui.subjects.SubjectDetailSlideOver
import com.boardbuddy.ui.subjects.SubjectFormSlideOver
import com.boardbuddy.ui.subjects.SubjectsScreen
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import com.boardbuddy.ui.today.TodayScreen
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

sealed interface BoardBuddySlideOver {
    data class SubjectDetail(val subjectId: String) : BoardBuddySlideOver
    data class SubjectForm(val editingSubjectId: String? = null) : BoardBuddySlideOver
    data class ScheduleDetail(
        val blockId: String,
        val originalOccurrenceDate: LocalDate
    ) : BoardBuddySlideOver
    data class ScheduleBlockForm(
        val editingBlockId: String? = null,
        val initialSubjectId: String? = null,
        val initialDayOfWeek: Int? = null,
        val initialDate: LocalDate? = null,
        val initialStartMinute: Int? = null,
        val initialEndMinute: Int? = null
    ) : BoardBuddySlideOver
    data class ScheduleOverrideForm(
        val instance: ScheduleInstance
    ) : BoardBuddySlideOver
    data class AssignmentDetail(val assignmentId: String) : BoardBuddySlideOver
    data class AssignmentForm(
        val editingAssignmentId: String? = null,
        val initialSubjectId: String? = null,
        val initialDueDate: LocalDate? = null
    ) : BoardBuddySlideOver
}

/**
 * Root Compose UI shared across Desktop (v1) and Phase 2 Android targets.
 */
@Composable
fun BoardBuddyApp(
    subjectRepository: SubjectRepository,
    scheduleRepository: ScheduleRepository,
    assignmentRepository: AssignmentRepository
) {
    val subjectsWithStats by subjectRepository.observeSubjectsWithStats().collectAsState(initial = emptyList())
    val scheduleBlocks by scheduleRepository.observeAllBlocks().collectAsState(initial = emptyList())
    val scheduleOverrides by scheduleRepository.observeAllOverrides().collectAsState(initial = emptyList())
    val assignments by assignmentRepository.observeAllAssignments().collectAsState(initial = emptyList())

    val subjects = remember(subjectsWithStats) { subjectsWithStats.map { it.subject } }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedDestination by remember { mutableStateOf(NavDestination.TODAY) }
    var slideOverStack by remember { mutableStateOf(SlideOverStack<BoardBuddySlideOver>()) }
    var showQuickSearchPlaceholder by remember { mutableStateOf(false) }

    fun toggleAssignmentDone(assignment: Assignment) {
        coroutineScope.launch {
            val nextStatus = AssignmentEngine.toggleDoneStatus(assignment.status)
            assignmentRepository.updateAssignmentStatus(assignment.id, nextStatus)
        }
    }

    BoardBuddyTheme {
        Scaffold(
            containerColor = BoardBuddyColors.WorkspaceBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when {
                            keyEvent.key == Key.Escape && !slideOverStack.isEmpty -> {
                                slideOverStack = slideOverStack.pop()
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.K -> {
                                showQuickSearchPlaceholder = true
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                BlackboardNavigationRail(
                    selectedDestination = selectedDestination,
                    onSelectDestination = { destination ->
                        selectedDestination = destination
                        slideOverStack = slideOverStack.clear()
                    },
                    onQuickSearchClick = { showQuickSearchPlaceholder = true }
                )

                SlideOverHost(
                    stack = slideOverStack,
                    onDismissTop = { slideOverStack = slideOverStack.pop() },
                    modifier = Modifier.weight(1f),
                    mainContent = {
                        when (selectedDestination) {
                            NavDestination.TODAY -> TodayScreen(
                                blocks = scheduleBlocks,
                                overrides = scheduleOverrides,
                                assignments = assignments,
                                subjects = subjects,
                                onOpenScheduleInstance = { instance ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.ScheduleDetail(
                                                blockId = instance.blockId,
                                                originalOccurrenceDate = instance.originalOccurrenceDate
                                            )
                                        )
                                    )
                                },
                                onOpenAssignment = { assignmentId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(BoardBuddySlideOver.AssignmentDetail(assignmentId))
                                    )
                                },
                                onToggleAssignmentDone = ::toggleAssignmentDone,
                                onQuickAddAssignment = { dueDate ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.AssignmentForm(initialDueDate = dueDate)
                                        )
                                    )
                                },
                                onQuickAddScheduleBlock = { date ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.ScheduleBlockForm(
                                                initialDayOfWeek = ScheduleEngine.isoDayOfWeek(date),
                                                initialDate = date,
                                                initialStartMinute = 9 * 60,
                                                initialEndMinute = 10 * 60
                                            )
                                        )
                                    )
                                },
                                onQuickAddSubject = {
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(BoardBuddySlideOver.SubjectForm(editingSubjectId = null))
                                    )
                                },
                                onNavigateSchedule = {
                                    selectedDestination = NavDestination.SCHEDULE
                                    slideOverStack = slideOverStack.clear()
                                },
                                onNavigateDeadlines = {
                                    selectedDestination = NavDestination.DEADLINES
                                    slideOverStack = slideOverStack.clear()
                                }
                            )

                            NavDestination.SUBJECTS -> SubjectsScreen(
                                subjects = subjectsWithStats,
                                onOpenSubject = { subjectId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(BoardBuddySlideOver.SubjectDetail(subjectId))
                                    )
                                },
                                onCreateSubject = {
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(BoardBuddySlideOver.SubjectForm(editingSubjectId = null))
                                    )
                                }
                            )

                            NavDestination.SCHEDULE -> ScheduleScreen(
                                blocks = scheduleBlocks,
                                overrides = scheduleOverrides,
                                subjects = subjects,
                                onOpenInstance = { instance ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.ScheduleDetail(
                                                blockId = instance.blockId,
                                                originalOccurrenceDate = instance.originalOccurrenceDate
                                            )
                                        )
                                    )
                                },
                                onCreateFromSlot = { date, startMinute, preselectedSubjectId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.ScheduleBlockForm(
                                                initialSubjectId = preselectedSubjectId,
                                                initialDayOfWeek = ScheduleEngine.isoDayOfWeek(date),
                                                initialDate = date,
                                                initialStartMinute = startMinute,
                                                initialEndMinute = (startMinute + 60).coerceAtMost(1440)
                                            )
                                        )
                                    )
                                },
                                onRestoreOccurrence = { blockId, occurrenceDate ->
                                    coroutineScope.launch {
                                        val restored = scheduleRepository.restoreOccurrence(blockId, occurrenceDate)
                                        if (restored) {
                                            snackbarHostState.showSnackbar("Session restored")
                                        }
                                    }
                                }
                            )

                            NavDestination.DEADLINES -> DeadlinesScreen(
                                assignments = assignments,
                                subjects = subjects,
                                onOpenAssignment = { assignmentId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(BoardBuddySlideOver.AssignmentDetail(assignmentId))
                                    )
                                },
                                onCreateAssignment = { preselectedSubjectId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.AssignmentForm(initialSubjectId = preselectedSubjectId)
                                        )
                                    )
                                },
                                onToggleDone = ::toggleAssignmentDone
                            )

                            else -> MilestonePlaceholderScreen(
                                destination = selectedDestination,
                                onGoToSubjects = { selectedDestination = NavDestination.SUBJECTS }
                            )
                        }
                    },
                    panelContent = { layer, depthIndex ->
                        when (layer) {
                            is BoardBuddySlideOver.SubjectDetail -> {
                                val item = subjectsWithStats.firstOrNull { it.subject.id == layer.subjectId }
                                val subjectBlocks = scheduleBlocks.filter { it.subjectId == layer.subjectId }
                                val subjectAssignments = assignments.filter { it.subjectId == layer.subjectId }
                                SubjectDetailSlideOver(
                                    subjectWithStats = item,
                                    blocksForSubject = subjectBlocks,
                                    assignmentsForSubject = subjectAssignments,
                                    onClose = { slideOverStack = slideOverStack.pop() },
                                    onEdit = { subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.SubjectForm(editingSubjectId = subjectId)
                                        )
                                    },
                                    onDeleteConfirmed = { subjectId ->
                                        coroutineScope.launch {
                                            val deleted = subjectRepository.deleteSubject(subjectId)
                                            slideOverStack = slideOverStack.clear()
                                            if (deleted) {
                                                snackbarHostState.showSnackbar("Subject deleted")
                                            }
                                        }
                                    },
                                    onAddScheduleBlock = { subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.ScheduleBlockForm(initialSubjectId = subjectId)
                                        )
                                    },
                                    onEditScheduleBlock = { blockId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.ScheduleBlockForm(editingBlockId = blockId)
                                        )
                                    },
                                    onAddAssignment = { subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.AssignmentForm(initialSubjectId = subjectId)
                                        )
                                    },
                                    onOpenAssignment = { assignmentId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.AssignmentDetail(assignmentId)
                                        )
                                    },
                                    onToggleAssignmentDone = ::toggleAssignmentDone
                                )
                            }

                            is BoardBuddySlideOver.SubjectForm -> {
                                val editingSubject = layer.editingSubjectId?.let { id ->
                                    subjectsById[id]
                                }
                                SubjectFormSlideOver(
                                    existingSubject = editingSubject,
                                    isStackedLayer = depthIndex > 0,
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft ->
                                        coroutineScope.launch {
                                            if (layer.editingSubjectId == null) {
                                                val created = subjectRepository.createSubject(draft)
                                                slideOverStack = SlideOverStack(
                                                    layers = listOf(BoardBuddySlideOver.SubjectDetail(created.id))
                                                )
                                                snackbarHostState.showSnackbar("Created ${created.code}")
                                            } else {
                                                val updated = subjectRepository.updateSubject(
                                                    id = layer.editingSubjectId,
                                                    draft = draft
                                                )
                                                slideOverStack = slideOverStack.pop()
                                                if (updated != null) {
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
                                ScheduleDetailSlideOver(
                                    instance = resolvedInstance,
                                    subject = resolvedInstance?.subjectId?.let { subjectsById[it] },
                                    overlappingInstances = dayOverlaps,
                                    onClose = { slideOverStack = slideOverStack.pop() },
                                    onEditOccurrence = { inst ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.ScheduleOverrideForm(inst)
                                        )
                                    },
                                    onEditSeries = { blockId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.ScheduleBlockForm(editingBlockId = blockId)
                                        )
                                    },
                                    onCancelOccurrence = { blockId, occurrenceDate ->
                                        coroutineScope.launch {
                                            scheduleRepository.cancelOccurrence(blockId, occurrenceDate)
                                            slideOverStack = slideOverStack.clear()
                                            snackbarHostState.showSnackbar(
                                                "Canceled session on ${ScheduleEngine.formatShortDate(occurrenceDate)}"
                                            )
                                        }
                                    },
                                    onRestoreOccurrence = { blockId, occurrenceDate ->
                                        coroutineScope.launch {
                                            scheduleRepository.restoreOccurrence(blockId, occurrenceDate)
                                            snackbarHostState.showSnackbar("Reverted session to weekly series")
                                        }
                                    },
                                    onDeleteBlockConfirmed = { blockId ->
                                        coroutineScope.launch {
                                            val deleted = scheduleRepository.deleteBlock(blockId)
                                            slideOverStack = slideOverStack.clear()
                                            if (deleted) {
                                                snackbarHostState.showSnackbar("Schedule block deleted")
                                            }
                                        }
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
                                    isStackedLayer = depthIndex > 0,
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft ->
                                        coroutineScope.launch {
                                            if (layer.editingBlockId == null) {
                                                val created = scheduleRepository.createBlock(draft)
                                                slideOverStack = slideOverStack.pop()
                                                snackbarHostState.showSnackbar("Added ${created.title}")
                                            } else {
                                                val updated = scheduleRepository.updateBlock(
                                                    id = layer.editingBlockId,
                                                    draft = draft
                                                )
                                                slideOverStack = slideOverStack.pop()
                                                if (updated != null) {
                                                    snackbarHostState.showSnackbar("Updated ${updated.title}")
                                                }
                                            }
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
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onRevertToSeries = {
                                        coroutineScope.launch {
                                            scheduleRepository.restoreOccurrence(
                                                blockId = layer.instance.blockId,
                                                occurrenceDate = layer.instance.originalOccurrenceDate
                                            )
                                            slideOverStack = slideOverStack.pop()
                                            snackbarHostState.showSnackbar("Reverted session to weekly series")
                                        }
                                    },
                                    onSave = { draft ->
                                        coroutineScope.launch {
                                            scheduleRepository.saveOccurrenceOverride(
                                                blockId = layer.instance.blockId,
                                                occurrenceDate = layer.instance.originalOccurrenceDate,
                                                draft = draft
                                            )
                                            slideOverStack = slideOverStack.pop()
                                            snackbarHostState.showSnackbar(
                                                "Updated ${ScheduleEngine.formatShortDate(layer.instance.originalOccurrenceDate)} session"
                                            )
                                        }
                                    }
                                )
                            }

                            is BoardBuddySlideOver.AssignmentDetail -> {
                                val assignment = assignments.firstOrNull { it.id == layer.assignmentId }
                                AssignmentDetailSlideOver(
                                    assignment = assignment,
                                    subject = assignment?.subjectId?.let { subjectsById[it] },
                                    isStackedLayer = depthIndex > 0,
                                    onClose = { slideOverStack = slideOverStack.pop() },
                                    onEdit = { id ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.AssignmentForm(editingAssignmentId = id)
                                        )
                                    },
                                    onChangeStatus = { id, newStatus ->
                                        coroutineScope.launch {
                                            assignmentRepository.updateAssignmentStatus(id, newStatus)
                                            snackbarHostState.showSnackbar("Marked ${newStatus.label}")
                                        }
                                    },
                                    onDeleteConfirmed = { id ->
                                        coroutineScope.launch {
                                            val deleted = assignmentRepository.deleteAssignment(id)
                                            slideOverStack = slideOverStack.pop()
                                            if (deleted) {
                                                snackbarHostState.showSnackbar("Assignment deleted")
                                            }
                                        }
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
                                    isStackedLayer = depthIndex > 0,
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft ->
                                        coroutineScope.launch {
                                            if (layer.editingAssignmentId == null) {
                                                val created = assignmentRepository.createAssignment(draft)
                                                slideOverStack = slideOverStack.pop()
                                                snackbarHostState.showSnackbar("Created ${created.title}")
                                            } else {
                                                val updated = assignmentRepository.updateAssignment(
                                                    id = layer.editingAssignmentId,
                                                    draft = draft
                                                )
                                                slideOverStack = slideOverStack.pop()
                                                if (updated != null) {
                                                    snackbarHostState.showSnackbar("Updated ${updated.title}")
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }

        if (showQuickSearchPlaceholder) {
            AlertDialog(
                onDismissRequest = { showQuickSearchPlaceholder = false },
                title = { Text("Quick Search (Ctrl+K)") },
                text = {
                    Text("Global instant search across subjects, deadlines, notes, and saved filenames arrives in Milestone 4.")
                },
                confirmButton = {
                    TextButton(onClick = { showQuickSearchPlaceholder = false }) {
                        Text("Got it")
                    }
                }
            )
        }
    }
}
