package com.boardbuddy.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.boardbuddy.data.ScheduleRepository
import com.boardbuddy.data.SettingsRepository
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.Note
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.QuickSearchResult
import com.boardbuddy.model.SearchResultKind
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.model.WhiteboardReducer
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.ui.deadlines.DeadlinesScreen
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.notes.NotesScreen
import com.boardbuddy.ui.schedule.ScheduleScreen
import com.boardbuddy.ui.settings.SettingsScreen
import com.boardbuddy.ui.subjects.SubjectsScreen
import com.boardbuddy.ui.today.TodayScreen
import com.boardbuddy.ui.whiteboard.WhiteboardScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.LocalDate

@Composable
internal fun BoardBuddyWorkspaceContent(
    selectedDestination: NavDestination,
    subjectsWithStats: List<SubjectWithStats>,
    subjects: List<Subject>,
    scheduleBlocks: List<ScheduleBlock>,
    scheduleOverrides: List<ScheduleOverride>,
    assignments: List<Assignment>,
    notes: List<Note>,
    attachmentLinks: List<AttachmentLink>,
    appSettings: AppSettings,
    platformCapabilities: PlatformCapabilities,
    today: LocalDate,
    currentMinute: Int,
    whiteboardState: WhiteboardState,
    isOverlayOpen: Boolean,
    scheduleRepository: ScheduleRepository,
    settingsRepository: SettingsRepository,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (NavDestination) -> Unit,
    onSetSlideOverStack: (SlideOverStack<BoardBuddySlideOver>) -> Unit,
    onToggleAssignmentDone: (Assignment) -> Unit,
    onUpdateWhiteboardState: (WhiteboardState) -> Unit,
    onReminderDataChanged: () -> Unit,
    onToggleWindowsStartup: suspend (Boolean) -> Result<Unit>,
    onSendTestNotification: () -> String?,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onExportBackup: suspend (String) -> BackupExportResult,
    onRestoreBackup: suspend (String) -> BackupRestoreResult
) {
    when (selectedDestination) {
        NavDestination.TODAY -> TodayScreen(
            blocks = scheduleBlocks,
            overrides = scheduleOverrides,
            assignments = assignments,
            subjects = subjects,
            today = today,
            currentMinute = currentMinute,
            onOpenScheduleInstance = { instance ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(
                            BoardBuddySlideOver.ScheduleDetail(
                                blockId = instance.blockId,
                                originalOccurrenceDate = instance.originalOccurrenceDate
                            )
                        )
                    )
                )
            },
            onOpenAssignment = { assignmentId ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(BoardBuddySlideOver.AssignmentDetail(assignmentId))
                    )
                )
            },
            onToggleAssignmentDone = onToggleAssignmentDone,
            onQuickAddAssignment = { dueDate ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(
                            BoardBuddySlideOver.AssignmentForm(initialDueDate = dueDate)
                        )
                    )
                )
            },
            onQuickAddScheduleBlock = { date ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(
                            BoardBuddySlideOver.ScheduleBlockForm(
                                initialDayOfWeek = ScheduleEngine.isoDayOfWeek(date),
                                initialDate = date,
                                initialStartMinute = 9 * 60,
                                initialEndMinute = 10 * 60
                            )
                        )
                    )
                )
            },
            onQuickAddSubject = {
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(BoardBuddySlideOver.SubjectForm(editingSubjectId = null))
                    )
                )
            },
            onNavigateSchedule = {
                onSelectDestination(NavDestination.SCHEDULE)
                onSetSlideOverStack(SlideOverStack())
            },
            onNavigateDeadlines = {
                onSelectDestination(NavDestination.DEADLINES)
                onSetSlideOverStack(SlideOverStack())
            }
        )

        NavDestination.SUBJECTS -> SubjectsScreen(
            subjects = subjectsWithStats,
            onOpenSubject = { subjectId ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(BoardBuddySlideOver.SubjectDetail(subjectId))
                    )
                )
            },
            onCreateSubject = {
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(BoardBuddySlideOver.SubjectForm(editingSubjectId = null))
                    )
                )
            }
        )

        NavDestination.SCHEDULE -> ScheduleScreen(
            blocks = scheduleBlocks,
            overrides = scheduleOverrides,
            subjects = subjects,
            today = today,
            currentMinute = currentMinute,
            onOpenInstance = { instance ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(
                            BoardBuddySlideOver.ScheduleDetail(
                                blockId = instance.blockId,
                                originalOccurrenceDate = instance.originalOccurrenceDate
                            )
                        )
                    )
                )
            },
            onCreateFromSlot = { date, startMinute, preselectedSubjectId ->
                onSetSlideOverStack(
                    SlideOverStack(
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
                )
            },
            onRestoreOccurrence = { blockId, occurrenceDate ->
                coroutineScope.launchSafely(snackbarHostState, "Failed to restore session") {
                    val restored = scheduleRepository.restoreOccurrence(blockId, occurrenceDate)
                    if (restored) {
                        onReminderDataChanged()
                        snackbarHostState.showSnackbar("Session restored")
                    }
                }
            }
        )

        NavDestination.DEADLINES -> DeadlinesScreen(
            assignments = assignments,
            subjects = subjects,
            today = today,
            currentMinute = currentMinute,
            onOpenAssignment = { assignmentId ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(BoardBuddySlideOver.AssignmentDetail(assignmentId))
                    )
                )
            },
            onCreateAssignment = { preselectedSubjectId ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(
                            BoardBuddySlideOver.AssignmentForm(initialSubjectId = preselectedSubjectId)
                        )
                    )
                )
            },
            onToggleDone = onToggleAssignmentDone
        )

        NavDestination.NOTES -> NotesScreen(
            notes = notes,
            subjects = subjects,
            assignments = assignments,
            scheduleBlocks = scheduleBlocks,
            attachmentLinks = attachmentLinks,
            onOpenNote = { noteId ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(BoardBuddySlideOver.NoteEditor(noteId = noteId))
                    )
                )
            },
            onCreateNote = { preselectedSubjectId ->
                onSetSlideOverStack(
                    SlideOverStack(
                        layers = listOf(
                            BoardBuddySlideOver.NoteEditor(initialSubjectId = preselectedSubjectId)
                        )
                    )
                )
            }
        )

        NavDestination.WHITEBOARD -> WhiteboardScreen(
            state = whiteboardState,
            isOverlayOpen = isOverlayOpen,
            onSelectTool = { tool ->
                onUpdateWhiteboardState(WhiteboardReducer.selectTool(whiteboardState, tool))
            },
            onSelectInk = { ink ->
                onUpdateWhiteboardState(WhiteboardReducer.selectInk(whiteboardState, ink))
            },
            onSelectBrushSize = { size ->
                onUpdateWhiteboardState(WhiteboardReducer.selectBrushSize(whiteboardState, size))
            },
            onBeginStroke = { point ->
                onUpdateWhiteboardState(WhiteboardReducer.beginStroke(whiteboardState, point))
            },
            onAppendPoint = { point ->
                onUpdateWhiteboardState(WhiteboardReducer.appendPoint(whiteboardState, point))
            },
            onCommitStroke = {
                onUpdateWhiteboardState(WhiteboardReducer.commitStroke(whiteboardState))
            },
            onUndo = {
                onUpdateWhiteboardState(WhiteboardReducer.undo(whiteboardState))
            },
            onRedo = {
                onUpdateWhiteboardState(WhiteboardReducer.redo(whiteboardState))
            },
            onClear = {
                onUpdateWhiteboardState(WhiteboardReducer.clear(whiteboardState))
            }
        )

        NavDestination.SETTINGS -> SettingsScreen(
            settings = appSettings,
            platformCapabilities = platformCapabilities,
            onUpdateSettings = { transform ->
                coroutineScope.launchSafely(snackbarHostState, "Failed to update settings") {
                    settingsRepository.updateSettings(transform)
                    onReminderDataChanged()
                }
            },
            onToggleWindowsStartup = onToggleWindowsStartup,
            onSendTestNotification = {
                val feedback = onSendTestNotification()
                if (feedback != null) {
                    coroutineScope.launchSafely {
                        snackbarHostState.showSnackbar(feedback)
                    }
                }
            },
            onRequestNotificationPermission = onRequestNotificationPermission,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onExportBackup = onExportBackup,
            onRestoreBackup = onRestoreBackup
        )
    }
}

internal fun handleQuickSearchResult(
    result: QuickSearchResult,
    attachmentsById: Map<String, Attachment>,
    scheduleBlocks: List<ScheduleBlock>,
    today: LocalDate,
    resolveAttachmentPath: (Attachment) -> String,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (NavDestination) -> Unit,
    onSetSlideOverStack: (SlideOverStack<BoardBuddySlideOver>) -> Unit,
    onOpenLightbox: (Attachment) -> Unit
) {
    when (result.kind) {
        SearchResultKind.SUBJECT -> {
            onSelectDestination(NavDestination.SUBJECTS)
            onSetSlideOverStack(
                SlideOverStack(
                    layers = listOf(BoardBuddySlideOver.SubjectDetail(result.id))
                )
            )
        }
        SearchResultKind.ASSIGNMENT -> {
            onSelectDestination(NavDestination.DEADLINES)
            onSetSlideOverStack(
                SlideOverStack(
                    layers = listOf(BoardBuddySlideOver.AssignmentDetail(result.id))
                )
            )
        }
        SearchResultKind.NOTE -> {
            onSelectDestination(NavDestination.NOTES)
            onSetSlideOverStack(
                SlideOverStack(
                    layers = listOf(BoardBuddySlideOver.NoteEditor(noteId = result.id))
                )
            )
        }
        SearchResultKind.ATTACHMENT -> {
            val att = attachmentsById[result.id]
            if (att != null && att.isImage) {
                onOpenLightbox(att)
            } else {
                when (result.linkedTargetType) {
                    AttachmentTargetType.SUBJECT -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.SUBJECTS)
                        onSetSlideOverStack(
                            SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.SubjectDetail(result.linkedTargetId))
                            )
                        )
                    }
                    AttachmentTargetType.ASSIGNMENT -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.DEADLINES)
                        onSetSlideOverStack(
                            SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.AssignmentDetail(result.linkedTargetId))
                            )
                        )
                    }
                    AttachmentTargetType.NOTE -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.NOTES)
                        onSetSlideOverStack(
                            SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.NoteEditor(noteId = result.linkedTargetId))
                            )
                        )
                    }
                    AttachmentTargetType.SCHEDULE_BLOCK -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.SCHEDULE)
                        val blk = scheduleBlocks.firstOrNull { it.id == result.linkedTargetId }
                        val occDate = if (blk != null && !blk.isRecurring && blk.specificDate != null) {
                            blk.specificDate
                        } else if (blk != null && blk.dayOfWeek != null) {
                            val weekDates = ScheduleEngine.weekDates(ScheduleEngine.weekStartMonday(today))
                            weekDates.firstOrNull { ScheduleEngine.isoDayOfWeek(it) == blk.dayOfWeek } ?: today
                        } else {
                            today
                        }
                        onSetSlideOverStack(
                            SlideOverStack(
                                layers = listOf(
                                    BoardBuddySlideOver.ScheduleDetail(
                                        blockId = result.linkedTargetId,
                                        originalOccurrenceDate = occDate
                                    )
                                )
                            )
                        )
                    }
                    null -> if (att != null) {
                        val opened = PlatformFiles.openInDefaultApp(resolveAttachmentPath(att))
                        if (!opened) {
                            coroutineScope.launchSafely {
                                snackbarHostState.showSnackbar(
                                    "Could not open ${att.originalName}. The file may have been moved or deleted."
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
