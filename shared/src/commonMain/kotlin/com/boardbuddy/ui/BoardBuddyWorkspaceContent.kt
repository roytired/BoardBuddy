package com.boardbuddy.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.boardbuddy.data.BoardBuddyRepositories
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.QuickSearchResult
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.SearchResultKind
import com.boardbuddy.model.WhiteboardReducer
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.ui.deadlines.DeadlinesScreen
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.notes.NotesScreen
import com.boardbuddy.ui.schedule.ScheduleScreen
import com.boardbuddy.ui.settings.SettingsScreen
import com.boardbuddy.ui.subjects.SubjectsScreen
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.today.TodayScreen
import com.boardbuddy.ui.whiteboard.WhiteboardScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.datetime.LocalDate

@Composable
internal fun BoardBuddyWorkspaceContent(
    selectedDestination: NavDestination,
    workspace: WorkspaceSnapshot,
    platformCapabilities: PlatformCapabilities,
    today: LocalDate,
    currentMinute: Int,
    whiteboardState: WhiteboardState,
    isOverlayOpen: Boolean,
    repositories: BoardBuddyRepositories,
    coroutineScope: CoroutineScope,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (NavDestination) -> Unit,
    onSetSlideOverStack: (SlideOverStack<BoardBuddySlideOver>) -> Unit,
    onToggleAssignmentDone: (Assignment) -> Unit,
    onUpdateWhiteboardState: ((WhiteboardState) -> WhiteboardState) -> Unit,
    onReminderDataChanged: () -> Unit,
    onToggleWindowsStartup: suspend (Boolean) -> Result<Unit>,
    onSendTestNotification: () -> String?,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onExportBackup: suspend (String) -> BackupExportResult,
    onRestoreBackup: suspend (String) -> BackupRestoreResult,
    externalPendingRestoreTarget: Pair<String, String>? = null,
    onConsumeExternalPendingRestoreTarget: () -> Unit = {}
) {
    AnimatedContent(
        targetState = selectedDestination,
        transitionSpec = {
            (fadeIn(
                tween(
                    durationMillis = BoardBuddyMotion.DURATION_SCREEN,
                    easing = BoardBuddyMotion.EmphasizedDecelerate
                )
            ) + slideInVertically(
                tween(
                    durationMillis = BoardBuddyMotion.DURATION_SCREEN,
                    easing = BoardBuddyMotion.EmphasizedDecelerate
                )
            ) { (it * 0.012f).toInt().coerceIn(4, 10) })
                .togetherWith(
                    fadeOut(
                        tween(
                            durationMillis = 110,
                            easing = BoardBuddyMotion.StandardEasing
                        )
                    )
                )
                .using(SizeTransform(clip = false))
        },
        label = "workspaceDestinationTransition"
    ) { destination ->
        when (destination) {
        NavDestination.TODAY -> TodayScreen(
            blocks = workspace.scheduleBlocks,
            overrides = workspace.scheduleOverrides,
            assignments = workspace.assignments,
            subjects = workspace.subjects,
            today = today,
            currentMinute = currentMinute,
            onOpenScheduleInstance = { instance ->
                onSetSlideOverStack(
                    SlideOverStack.single(
                        BoardBuddySlideOver.ScheduleDetail(
                            blockId = instance.blockId,
                            originalOccurrenceDate = instance.originalOccurrenceDate
                        )
                    )
                )
            },
            onOpenAssignment = { assignmentId ->
                onSetSlideOverStack(
                    SlideOverStack.single(BoardBuddySlideOver.AssignmentDetail(assignmentId))
                )
            },
            onToggleAssignmentDone = onToggleAssignmentDone,
            onQuickAddAssignment = { dueDate ->
                onSetSlideOverStack(
                    SlideOverStack.single(
                        BoardBuddySlideOver.AssignmentForm(initialDueDate = dueDate)
                    )
                )
            },
            onQuickAddScheduleBlock = { date ->
                onSetSlideOverStack(
                    SlideOverStack.single(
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
                onSetSlideOverStack(
                    SlideOverStack.single(BoardBuddySlideOver.SubjectForm(editingSubjectId = null))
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
            subjects = workspace.subjectsWithStats,
            onOpenSubject = { subjectId ->
                onSetSlideOverStack(
                    SlideOverStack.single(BoardBuddySlideOver.SubjectDetail(subjectId))
                )
            },
            onCreateSubject = {
                onSetSlideOverStack(
                    SlideOverStack.single(BoardBuddySlideOver.SubjectForm(editingSubjectId = null))
                )
            }
        )

        NavDestination.SCHEDULE -> ScheduleScreen(
            blocks = workspace.scheduleBlocks,
            overrides = workspace.scheduleOverrides,
            subjects = workspace.subjects,
            subjectsLoaded = workspace.subjectsLoaded,
            today = today,
            currentMinute = currentMinute,
            onOpenInstance = { instance ->
                onSetSlideOverStack(
                    SlideOverStack.single(
                        BoardBuddySlideOver.ScheduleDetail(
                            blockId = instance.blockId,
                            originalOccurrenceDate = instance.originalOccurrenceDate
                        )
                    )
                )
            },
            onCreateFromSlot = { date, startMinute, preselectedSubjectId ->
                onSetSlideOverStack(
                    SlideOverStack.single(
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
                coroutineScope.launchSafely(snackbarHostState, "Failed to restore session") {
                    val restored = repositories.schedule.restoreOccurrence(blockId, occurrenceDate)
                    if (restored) {
                        onReminderDataChanged()
                        snackbarHostState.showSnackbar("Session restored")
                    }
                }
            }
        )

        NavDestination.DEADLINES -> DeadlinesScreen(
            assignments = workspace.assignments,
            subjects = workspace.subjects,
            subjectsLoaded = workspace.subjectsLoaded,
            today = today,
            currentMinute = currentMinute,
            onOpenAssignment = { assignmentId ->
                onSetSlideOverStack(
                    SlideOverStack.single(BoardBuddySlideOver.AssignmentDetail(assignmentId))
                )
            },
            onCreateAssignment = { preselectedSubjectId ->
                onSetSlideOverStack(
                    SlideOverStack.single(
                        BoardBuddySlideOver.AssignmentForm(initialSubjectId = preselectedSubjectId)
                    )
                )
            },
            onToggleDone = onToggleAssignmentDone
        )

        NavDestination.NOTES -> NotesScreen(
            notes = workspace.notes,
            subjects = workspace.subjects,
            subjectsLoaded = workspace.subjectsLoaded,
            assignments = workspace.assignments,
            scheduleBlocks = workspace.scheduleBlocks,
            noteAttachmentCountById = workspace.noteAttachmentCountById,
            onOpenNote = { noteId ->
                onSetSlideOverStack(
                    SlideOverStack.single(BoardBuddySlideOver.NoteEditor(noteId = noteId))
                )
            },
            onCreateNote = { preselectedSubjectId ->
                onSetSlideOverStack(
                    SlideOverStack.single(
                        BoardBuddySlideOver.NoteEditor(initialSubjectId = preselectedSubjectId)
                    )
                )
            }
        )

        NavDestination.WHITEBOARD -> WhiteboardScreen(
            state = whiteboardState,
            isOverlayOpen = isOverlayOpen,
            onSelectTool = { tool ->
                onUpdateWhiteboardState { WhiteboardReducer.selectTool(it, tool) }
            },
            onSelectInk = { ink ->
                onUpdateWhiteboardState { WhiteboardReducer.selectInk(it, ink) }
            },
            onSelectBrushSize = { size ->
                onUpdateWhiteboardState { WhiteboardReducer.selectBrushSize(it, size) }
            },
            onBeginStroke = { point ->
                onUpdateWhiteboardState { WhiteboardReducer.beginStroke(it, point) }
            },
            onAppendPoint = { point ->
                onUpdateWhiteboardState { WhiteboardReducer.appendPoint(it, point) }
            },
            onCommitStroke = {
                onUpdateWhiteboardState { WhiteboardReducer.commitStroke(it) }
            },
            onUndo = {
                onUpdateWhiteboardState { WhiteboardReducer.undo(it) }
            },
            onRedo = {
                onUpdateWhiteboardState { WhiteboardReducer.redo(it) }
            },
            onClear = {
                onUpdateWhiteboardState { WhiteboardReducer.clear(it) }
            }
        )

        NavDestination.SETTINGS -> SettingsScreen(
            settings = workspace.appSettings,
            platformCapabilities = platformCapabilities,
            onUpdateSettings = { transform ->
                coroutineScope.launchSafely(snackbarHostState, "Failed to update settings") {
                    repositories.settings.updateSettings(transform)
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
            onRestoreBackup = onRestoreBackup,
            externalPendingRestoreTarget = externalPendingRestoreTarget,
            onConsumeExternalPendingRestoreTarget = onConsumeExternalPendingRestoreTarget
        )
        }
    }
}

internal fun handleQuickSearchResult(
    result: QuickSearchResult,
    workspace: WorkspaceSnapshot,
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
            onSetSlideOverStack(SlideOverStack.single(BoardBuddySlideOver.SubjectDetail(result.id)))
        }
        SearchResultKind.ASSIGNMENT -> {
            onSelectDestination(NavDestination.DEADLINES)
            onSetSlideOverStack(SlideOverStack.single(BoardBuddySlideOver.AssignmentDetail(result.id)))
        }
        SearchResultKind.NOTE -> {
            onSelectDestination(NavDestination.NOTES)
            onSetSlideOverStack(SlideOverStack.single(BoardBuddySlideOver.NoteEditor(noteId = result.id)))
        }
        SearchResultKind.ATTACHMENT -> {
            val att = workspace.attachmentsById[result.id]
            fun openAttachmentDirectly() {
                if (att != null) {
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
            if (att != null && att.isImage) {
                onOpenLightbox(att)
            } else {
                when (result.linkedTargetType) {
                    AttachmentTargetType.SUBJECT -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.SUBJECTS)
                        onSetSlideOverStack(SlideOverStack.single(BoardBuddySlideOver.SubjectDetail(result.linkedTargetId)))
                    }
                    AttachmentTargetType.ASSIGNMENT -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.DEADLINES)
                        onSetSlideOverStack(SlideOverStack.single(BoardBuddySlideOver.AssignmentDetail(result.linkedTargetId)))
                    }
                    AttachmentTargetType.NOTE -> if (result.linkedTargetId != null) {
                        onSelectDestination(NavDestination.NOTES)
                        onSetSlideOverStack(SlideOverStack.single(BoardBuddySlideOver.NoteEditor(noteId = result.linkedTargetId)))
                    }
                    AttachmentTargetType.SCHEDULE_BLOCK -> {
                        val blk = result.linkedTargetId?.let { targetId ->
                            workspace.scheduleBlocks.firstOrNull { it.id == targetId }
                        }
                        val occDate = blk?.let {
                            ScheduleEngine.findActiveOccurrenceDateForBlock(
                                block = it,
                                overrides = workspace.scheduleOverrides,
                                today = today,
                                maxWeeks = 52
                            )
                        }
                        if (blk != null && occDate != null) {
                            onSelectDestination(NavDestination.SCHEDULE)
                            onSetSlideOverStack(
                                SlideOverStack.single(
                                    BoardBuddySlideOver.ScheduleDetail(
                                        blockId = blk.id,
                                        originalOccurrenceDate = occDate
                                    )
                                )
                            )
                        } else {
                            openAttachmentDirectly()
                        }
                    }
                    null -> openAttachmentDirectly()
                }
            }
        }
    }
}
