package com.boardbuddy.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.boardbuddy.data.AssignmentRepository
import com.boardbuddy.data.AttachmentRepository
import com.boardbuddy.data.NoteRepository
import com.boardbuddy.data.ScheduleRepository
import com.boardbuddy.data.SettingsRepository
import com.boardbuddy.data.SubjectRepository
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ScheduleEngine
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.SearchResultKind
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.WhiteboardReducer
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.platform.PlatformBackHandler
import com.boardbuddy.platform.PlatformFiles
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.attachments.ImageLightboxDialog
import com.boardbuddy.ui.components.BlackboardNavigationRail
import com.boardbuddy.ui.components.MobileBottomNavBar
import com.boardbuddy.ui.components.MobileTopAppBar
import com.boardbuddy.ui.deadlines.AssignmentDetailSlideOver
import com.boardbuddy.ui.deadlines.AssignmentFormSlideOver
import com.boardbuddy.ui.deadlines.DeadlinesScreen
import com.boardbuddy.ui.navigation.SlideOverHost
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.notes.NoteEditorSlideOver
import com.boardbuddy.ui.notes.NotesScreen
import com.boardbuddy.ui.schedule.ScheduleBlockFormSlideOver
import com.boardbuddy.ui.schedule.ScheduleDetailSlideOver
import com.boardbuddy.ui.schedule.ScheduleOverrideFormSlideOver
import com.boardbuddy.ui.schedule.ScheduleScreen
import com.boardbuddy.ui.search.QuickSearchDialog
import com.boardbuddy.ui.settings.SettingsScreen
import com.boardbuddy.ui.subjects.SubjectDetailSlideOver
import com.boardbuddy.ui.subjects.SubjectFormSlideOver
import com.boardbuddy.ui.subjects.SubjectsScreen
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalPlatformCapabilities
import com.boardbuddy.ui.theme.resolveWindowSize
import com.boardbuddy.ui.today.TodayScreen
import com.boardbuddy.ui.whiteboard.WhiteboardScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
    data class NoteEditor(
        val noteId: String? = null,
        val initialSubjectId: String? = null,
        val initialScheduleBlockId: String? = null,
        val initialAssignmentId: String? = null
    ) : BoardBuddySlideOver
}

sealed interface BoardBuddyDeepLink {
    data class OpenScheduleBlock(
        val blockId: String,
        val originalOccurrenceDate: LocalDate
    ) : BoardBuddyDeepLink

    data class OpenAssignment(val assignmentId: String) : BoardBuddyDeepLink

    data class OpenDestination(val destination: NavDestination) : BoardBuddyDeepLink
}

/**
 * Root Compose UI shared across Desktop (v1) and Phase 2 Android targets.
 */
@Composable
fun BoardBuddyApp(
    subjectRepository: SubjectRepository,
    scheduleRepository: ScheduleRepository,
    assignmentRepository: AssignmentRepository,
    noteRepository: NoteRepository,
    attachmentRepository: AttachmentRepository,
    settingsRepository: SettingsRepository,
    platformCapabilities: PlatformCapabilities = PlatformCapabilities(),
    initialSettings: AppSettings = AppSettings(),
    initialBannerMessage: String? = null,
    onConsumeInitialBannerMessage: () -> Unit = {},
    pendingDeepLink: BoardBuddyDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    onReminderDataChanged: () -> Unit = {},
    onRegisterShortcuts: (
        toggleQuickSearch: () -> Unit,
        handleEscape: () -> Boolean,
        handleWhiteboardUndoRedo: (isRedo: Boolean) -> Boolean
    ) -> Unit = { _, _, _ -> },
    onSendTestNotification: () -> String? = { "Test notification sent" },
    onToggleWindowsStartup: suspend (Boolean) -> Result<Unit> = { Result.success(Unit) },
    onRequestNotificationPermission: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onTopBarIsDarkChanged: (Boolean) -> Unit = {},
    onExportBackup: suspend (String) -> BackupExportResult = {
        BackupExportResult.Failure("Backup export is not supported on this platform.")
    },
    onRestoreBackup: suspend (String) -> BackupRestoreResult = {
        BackupRestoreResult.Failure("Backup restore is not supported on this platform.")
    }
) {
    val subjectsWithStats by subjectRepository.observeSubjectsWithStats().collectAsState(initial = emptyList())
    val scheduleBlocks by scheduleRepository.observeAllBlocks().collectAsState(initial = emptyList())
    val scheduleOverrides by scheduleRepository.observeAllOverrides().collectAsState(initial = emptyList())
    val assignments by assignmentRepository.observeAllAssignments().collectAsState(initial = emptyList())
    val notes by noteRepository.observeAllNotes().collectAsState(initial = emptyList())
    val attachments by attachmentRepository.observeAllAttachments().collectAsState(initial = emptyList())
    val attachmentLinks by attachmentRepository.observeAllLinks().collectAsState(initial = emptyList())
    val appSettings by settingsRepository.observeSettings().collectAsState(initial = initialSettings)

    val subjects = remember(subjectsWithStats) { subjectsWithStats.map { it.subject } }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }
    val attachmentsById = remember(attachments) { attachments.associateBy { it.id } }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var today by remember {
        mutableStateOf(PlatformUtil.currentDateAndMinute().first)
    }
    var currentMinute by remember {
        mutableStateOf(PlatformUtil.currentDateAndMinute().second)
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(30_000L)
            val (nowDate, nowMinute) = PlatformUtil.currentDateAndMinute()
            today = nowDate
            currentMinute = nowMinute
        }
    }

    LaunchedEffect(initialBannerMessage) {
        val msg = initialBannerMessage
        if (msg != null) {
            onConsumeInitialBannerMessage()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    var selectedDestination by rememberSaveable(
        stateSaver = Saver(
            save = { it.name },
            restore = { savedName ->
                NavDestination.entries.firstOrNull { it.name == savedName } ?: NavDestination.TODAY
            }
        )
    ) {
        mutableStateOf(NavDestination.TODAY)
    }
    var slideOverStack by remember { mutableStateOf(SlideOverStack<BoardBuddySlideOver>()) }
    var showQuickSearch by remember { mutableStateOf(false) }
    var lightboxAttachment by remember { mutableStateOf<Attachment?>(null) }
    var whiteboardState by remember { mutableStateOf(WhiteboardState()) }

    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        onConsumeDeepLink()
        lightboxAttachment = null
        showQuickSearch = false
        when (link) {
            is BoardBuddyDeepLink.OpenScheduleBlock -> {
                selectedDestination = NavDestination.SCHEDULE
                slideOverStack = SlideOverStack(
                    layers = listOf(
                        BoardBuddySlideOver.ScheduleDetail(
                            blockId = link.blockId,
                            originalOccurrenceDate = link.originalOccurrenceDate
                        )
                    )
                )
            }
            is BoardBuddyDeepLink.OpenAssignment -> {
                selectedDestination = NavDestination.DEADLINES
                slideOverStack = SlideOverStack(
                    layers = listOf(BoardBuddySlideOver.AssignmentDetail(link.assignmentId))
                )
            }
            is BoardBuddyDeepLink.OpenDestination -> {
                selectedDestination = link.destination
                slideOverStack = slideOverStack.clear()
            }
        }
    }

    fun handleWhiteboardUndoRedo(isRedo: Boolean): Boolean {
        val isWhiteboardFocused = selectedDestination == NavDestination.WHITEBOARD &&
            !showQuickSearch &&
            lightboxAttachment == null &&
            slideOverStack.isEmpty &&
            whiteboardState.activeStroke == null
        if (!isWhiteboardFocused) return false
        return if (isRedo) {
            if (whiteboardState.canRedo) {
                whiteboardState = WhiteboardReducer.redo(whiteboardState)
                true
            } else {
                false
            }
        } else {
            if (whiteboardState.canUndo) {
                whiteboardState = WhiteboardReducer.undo(whiteboardState)
                true
            } else {
                false
            }
        }
    }

    SideEffect {
        onRegisterShortcuts(
            { showQuickSearch = !showQuickSearch },
            {
                when {
                    lightboxAttachment != null -> {
                        lightboxAttachment = null
                        true
                    }
                    showQuickSearch -> {
                        showQuickSearch = false
                        true
                    }
                    !slideOverStack.isEmpty -> {
                        slideOverStack = slideOverStack.pop()
                        true
                    }
                    else -> false
                }
            },
            ::handleWhiteboardUndoRedo
        )
    }

    fun toggleAssignmentDone(assignment: Assignment) {
        coroutineScope.launch {
            val nextStatus = AssignmentEngine.toggleDoneStatus(assignment.status)
            assignmentRepository.updateAssignmentStatus(assignment.id, nextStatus)
            onReminderDataChanged()
        }
    }

    fun attachmentsForTarget(targetType: AttachmentTargetType, targetId: String): List<Attachment> {
        val ids = attachmentLinks
            .filter { it.targetType == targetType && it.targetId == targetId }
            .map { it.attachmentId }
            .toSet()
        return attachments.filter { it.id in ids }
    }

    suspend fun importPathsForTarget(
        targetType: AttachmentTargetType,
        targetId: String,
        paths: List<String>
    ): List<AttachmentImportOutcome> {
        return paths.map { path ->
            attachmentRepository.importAndLinkFile(
                sourcePath = path,
                targetType = targetType,
                targetId = targetId
            )
        }
    }

    fun removeAttachmentFromTarget(
        targetType: AttachmentTargetType,
        targetId: String,
        attachment: Attachment
    ) {
        coroutineScope.launch {
            attachmentRepository.unlinkAttachment(attachment.id, targetType, targetId)
            snackbarHostState.showSnackbar("Removed ${attachment.originalName}")
        }
    }

    BoardBuddyTheme(
        themeMode = appSettings.themeMode,
        themePreset = appSettings.themePreset
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowSize = resolveWindowSize(maxWidth)
            val topBarIsDark = when {
                windowSize != BoardBuddyWindowSize.EXPANDED && slideOverStack.isEmpty -> true
                else -> appSettings.themeMode == ThemeMode.DARK
            }
            LaunchedEffect(topBarIsDark) {
                onTopBarIsDarkChanged(topBarIsDark)
            }

            val shouldInterceptBack = lightboxAttachment != null ||
                showQuickSearch ||
                !slideOverStack.isEmpty ||
                (windowSize != BoardBuddyWindowSize.EXPANDED && selectedDestination != NavDestination.TODAY)

            PlatformBackHandler(enabled = shouldInterceptBack) {
                when {
                    lightboxAttachment != null -> lightboxAttachment = null
                    showQuickSearch -> showQuickSearch = false
                    !slideOverStack.isEmpty -> slideOverStack = slideOverStack.pop()
                    windowSize != BoardBuddyWindowSize.EXPANDED && selectedDestination != NavDestination.TODAY ->
                        selectedDestination = NavDestination.TODAY
                }
            }

            CompositionLocalProvider(
                LocalPlatformCapabilities provides platformCapabilities,
                LocalBoardBuddyWindowSize provides windowSize
            ) {
                val shortcutModifier = Modifier
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            when {
                                keyEvent.key == Key.Escape && lightboxAttachment != null -> {
                                    lightboxAttachment = null
                                    true
                                }
                                keyEvent.key == Key.Escape && showQuickSearch -> {
                                    showQuickSearch = false
                                    true
                                }
                                keyEvent.key == Key.Escape && !slideOverStack.isEmpty -> {
                                    slideOverStack = slideOverStack.pop()
                                    true
                                }
                                keyEvent.isCtrlPressed && keyEvent.key == Key.K -> {
                                    showQuickSearch = !showQuickSearch
                                    true
                                }
                                else -> false
                            }
                        } else {
                            false
                        }
                    }
                    .onKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            keyEvent.isCtrlPressed &&
                            !keyEvent.isAltPressed
                        ) {
                            when {
                                keyEvent.key == Key.Z -> handleWhiteboardUndoRedo(keyEvent.isShiftPressed)
                                keyEvent.key == Key.Y && !keyEvent.isShiftPressed -> handleWhiteboardUndoRedo(true)
                                else -> false
                            }
                        } else {
                            false
                        }
                    }

                val snackbarContent: @Composable (androidx.compose.material3.SnackbarData) -> Unit = { data ->
                    Snackbar(
                        modifier = Modifier.padding(12.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        actionContentColor = MaterialTheme.colorScheme.inversePrimary,
                        action = data.visuals.actionLabel?.let { actionLabel ->
                            {
                                TextButton(onClick = { data.performAction() }) {
                                    Text(
                                        text = actionLabel,
                                        color = MaterialTheme.colorScheme.inversePrimary
                                    )
                                }
                            }
                        }
                    ) {
                        Text(
                            text = data.visuals.message,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                val mainWorkspaceContent: @Composable () -> Unit = {
                    when (selectedDestination) {
                            NavDestination.TODAY -> TodayScreen(
                                blocks = scheduleBlocks,
                                overrides = scheduleOverrides,
                                assignments = assignments,
                                subjects = subjects,
                                today = today,
                                currentMinute = currentMinute,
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
                                today = today,
                                currentMinute = currentMinute,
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

                            NavDestination.NOTES -> NotesScreen(
                                notes = notes,
                                subjects = subjects,
                                assignments = assignments,
                                scheduleBlocks = scheduleBlocks,
                                attachmentLinks = attachmentLinks,
                                onOpenNote = { noteId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(BoardBuddySlideOver.NoteEditor(noteId = noteId))
                                    )
                                },
                                onCreateNote = { preselectedSubjectId ->
                                    slideOverStack = SlideOverStack(
                                        layers = listOf(
                                            BoardBuddySlideOver.NoteEditor(initialSubjectId = preselectedSubjectId)
                                        )
                                    )
                                }
                            )

                            NavDestination.WHITEBOARD -> WhiteboardScreen(
                                state = whiteboardState,
                                isOverlayOpen = showQuickSearch || lightboxAttachment != null || !slideOverStack.isEmpty,
                                onSelectTool = { tool ->
                                    whiteboardState = WhiteboardReducer.selectTool(whiteboardState, tool)
                                },
                                onSelectInk = { ink ->
                                    whiteboardState = WhiteboardReducer.selectInk(whiteboardState, ink)
                                },
                                onSelectBrushSize = { size ->
                                    whiteboardState = WhiteboardReducer.selectBrushSize(whiteboardState, size)
                                },
                                onBeginStroke = { point ->
                                    whiteboardState = WhiteboardReducer.beginStroke(whiteboardState, point)
                                },
                                onAppendPoint = { point ->
                                    whiteboardState = WhiteboardReducer.appendPoint(whiteboardState, point)
                                },
                                onCommitStroke = {
                                    whiteboardState = WhiteboardReducer.commitStroke(whiteboardState)
                                },
                                onUndo = {
                                    whiteboardState = WhiteboardReducer.undo(whiteboardState)
                                },
                                onRedo = {
                                    whiteboardState = WhiteboardReducer.redo(whiteboardState)
                                },
                                onClear = {
                                    whiteboardState = WhiteboardReducer.clear(whiteboardState)
                                }
                            )

                            NavDestination.SETTINGS -> SettingsScreen(
                                settings = appSettings,
                                platformCapabilities = platformCapabilities,
                                onUpdateSettings = { transform ->
                                    coroutineScope.launch {
                                        settingsRepository.updateSettings(transform)
                                        onReminderDataChanged()
                                    }
                                },
                                onToggleWindowsStartup = onToggleWindowsStartup,
                                onSendTestNotification = {
                                    val feedback = onSendTestNotification()
                                    if (feedback != null) {
                                        coroutineScope.launch {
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

                val slideOverPanelContent: @Composable (BoardBuddySlideOver, Int) -> Unit = { layer, depthIndex ->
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
                                    onClose = { slideOverStack = slideOverStack.pop() },
                                    onEdit = { subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.SubjectForm(editingSubjectId = subjectId)
                                        )
                                    },
                                    onDeleteConfirmed = { subjectId ->
                                        coroutineScope.launch {
                                            attachmentRepository.cleanupLinksForDeletedTarget(
                                                AttachmentTargetType.SUBJECT,
                                                subjectId
                                            )
                                            val deleted = subjectRepository.deleteSubject(subjectId)
                                            slideOverStack = slideOverStack.clear()
                                            if (deleted) {
                                                onReminderDataChanged()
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
                                    onToggleAssignmentDone = ::toggleAssignmentDone,
                                    onAddNote = { subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.NoteEditor(initialSubjectId = subjectId)
                                        )
                                    },
                                    onOpenNote = { noteId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                                        )
                                    },
                                    onImportFilesForSubject = { subjectId, paths ->
                                        importPathsForTarget(AttachmentTargetType.SUBJECT, subjectId, paths)
                                    },
                                    onOpenLightbox = { lightboxAttachment = it },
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
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft ->
                                        if (layer.editingSubjectId == null) {
                                            val created = subjectRepository.createSubject(draft)
                                            slideOverStack = SlideOverStack(
                                                layers = listOf(BoardBuddySlideOver.SubjectDetail(created.id))
                                            )
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Created ${created.code}")
                                            }
                                        } else {
                                            val updated = subjectRepository.updateSubject(
                                                id = layer.editingSubjectId,
                                                draft = draft
                                            )
                                            slideOverStack = slideOverStack.pop()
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
                                            onReminderDataChanged()
                                            slideOverStack = slideOverStack.clear()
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
                                            slideOverStack = slideOverStack.clear()
                                            if (deleted) {
                                                onReminderDataChanged()
                                                snackbarHostState.showSnackbar("Schedule block deleted")
                                            }
                                        }
                                    },
                                    onAddNote = { blockId, subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.NoteEditor(
                                                initialSubjectId = subjectId,
                                                initialScheduleBlockId = blockId
                                            )
                                        )
                                    },
                                    onOpenNote = { noteId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                                        )
                                    },
                                    onImportFiles = { blockId, paths ->
                                        importPathsForTarget(AttachmentTargetType.SCHEDULE_BLOCK, blockId, paths)
                                    },
                                    onOpenLightbox = { lightboxAttachment = it },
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
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft ->
                                        if (layer.editingBlockId == null) {
                                            val created = scheduleRepository.createBlock(draft)
                                            onReminderDataChanged()
                                            slideOverStack = slideOverStack.pop()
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
                                            slideOverStack = nextStack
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
                                            onReminderDataChanged()
                                            slideOverStack = slideOverStack.pop()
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
                                        slideOverStack = slideOverStack.pop()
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
                                    onClose = { slideOverStack = slideOverStack.pop() },
                                    onEdit = { id ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.AssignmentForm(editingAssignmentId = id)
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
                                            slideOverStack = slideOverStack.pop()
                                            if (deleted) {
                                                onReminderDataChanged()
                                                snackbarHostState.showSnackbar("Assignment deleted")
                                            }
                                        }
                                    },
                                    onAddNote = { assignmentId, subjectId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.NoteEditor(
                                                initialSubjectId = subjectId,
                                                initialAssignmentId = assignmentId
                                            )
                                        )
                                    },
                                    onOpenNote = { noteId ->
                                        slideOverStack = slideOverStack.push(
                                            BoardBuddySlideOver.NoteEditor(noteId = noteId)
                                        )
                                    },
                                    onImportFiles = { assignmentId, paths ->
                                        importPathsForTarget(AttachmentTargetType.ASSIGNMENT, assignmentId, paths)
                                    },
                                    onOpenLightbox = { lightboxAttachment = it },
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
                                    onCancel = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft ->
                                        if (layer.editingAssignmentId == null) {
                                            val created = assignmentRepository.createAssignment(draft)
                                            onReminderDataChanged()
                                            slideOverStack = slideOverStack.pop()
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Created ${created.title}")
                                            }
                                        } else {
                                            val updated = assignmentRepository.updateAssignment(
                                                id = layer.editingAssignmentId,
                                                draft = draft
                                            )
                                            slideOverStack = slideOverStack.pop()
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
                                    onClose = { slideOverStack = slideOverStack.pop() },
                                    onSave = { draft, closeAfterSave ->
                                        if (layer.noteId == null) {
                                            val created = noteRepository.createNote(draft)
                                            if (closeAfterSave) {
                                                slideOverStack = slideOverStack.pop()
                                            } else {
                                                slideOverStack = slideOverStack.replaceTop(
                                                    BoardBuddySlideOver.NoteEditor(noteId = created.id)
                                                )
                                            }
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Saved ${created.title}")
                                            }
                                        } else {
                                            val updated = noteRepository.updateNote(layer.noteId, draft)
                                            if (closeAfterSave) {
                                                slideOverStack = slideOverStack.pop()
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
                                            slideOverStack = slideOverStack.pop()
                                            if (deleted) {
                                                snackbarHostState.showSnackbar("Note deleted")
                                            }
                                        }
                                    },
                                    onImportFilesForNote = { noteId, paths ->
                                        importPathsForTarget(AttachmentTargetType.NOTE, noteId, paths)
                                    },
                                    onOpenLightbox = { lightboxAttachment = it },
                                    onRemoveAttachment = { noteId, att ->
                                        removeAttachmentFromTarget(AttachmentTargetType.NOTE, noteId, att)
                                    }
                                )
                            }
                        }
                }

                if (windowSize == BoardBuddyWindowSize.EXPANDED) {
                    Scaffold(
                        containerColor = BoardBuddyColors.WorkspaceBg,
                        snackbarHost = {
                            SnackbarHost(hostState = snackbarHostState, snackbar = snackbarContent)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .then(shortcutModifier)
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                        ) {
                            BlackboardNavigationRail(
                                selectedDestination = selectedDestination,
                                onSelectDestination = { destination ->
                                    selectedDestination = destination
                                    slideOverStack = slideOverStack.clear()
                                },
                                onQuickSearchClick = { showQuickSearch = true },
                                themeMode = appSettings.themeMode,
                                onToggleThemeMode = {
                                    coroutineScope.launch {
                                        settingsRepository.updateSettings {
                                            it.copy(themeMode = it.themeMode.toggled())
                                        }
                                    }
                                }
                            )

                            SlideOverHost(
                                stack = slideOverStack,
                                onDismissTop = { slideOverStack = slideOverStack.pop() },
                                modifier = Modifier.weight(1f),
                                mainContent = mainWorkspaceContent,
                                panelContent = slideOverPanelContent
                            )
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = BoardBuddyColors.WorkspaceBg,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.windowInsetsPadding(
                                    WindowInsets.navigationBars.union(WindowInsets.ime)
                                ),
                                snackbar = snackbarContent
                            )
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .then(shortcutModifier)
                    ) { _ ->
                        SlideOverHost(
                            stack = slideOverStack,
                            onDismissTop = { slideOverStack = slideOverStack.pop() },
                            modifier = Modifier.fillMaxSize(),
                            mainContent = {
                                Scaffold(
                                    containerColor = BoardBuddyColors.WorkspaceBg,
                                    topBar = {
                                        MobileTopAppBar(
                                            selectedDestination = selectedDestination,
                                            onSelectDestination = { destination ->
                                                selectedDestination = destination
                                                slideOverStack = slideOverStack.clear()
                                            },
                                            onQuickSearchClick = { showQuickSearch = true },
                                            themeMode = appSettings.themeMode,
                                            onToggleThemeMode = {
                                                coroutineScope.launch {
                                                    settingsRepository.updateSettings {
                                                        it.copy(themeMode = it.themeMode.toggled())
                                                    }
                                                }
                                            }
                                        )
                                    },
                                    bottomBar = {
                                        MobileBottomNavBar(
                                            selectedDestination = selectedDestination,
                                            onSelectDestination = { destination ->
                                                selectedDestination = destination
                                                slideOverStack = slideOverStack.clear()
                                            }
                                        )
                                    }
                                ) { mobilePadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(mobilePadding)
                                            .consumeWindowInsets(mobilePadding)
                                            .imePadding()
                                    ) {
                                        mainWorkspaceContent()
                                    }
                                }
                            },
                            panelContent = slideOverPanelContent
                        )
                    }
                }

                if (showQuickSearch) {
            QuickSearchDialog(
                subjects = subjects,
                assignments = assignments,
                notes = notes,
                attachments = attachments,
                attachmentLinks = attachmentLinks,
                onDismiss = { showQuickSearch = false },
                onSelectResult = { result ->
                    showQuickSearch = false
                    when (result.kind) {
                        SearchResultKind.SUBJECT -> {
                            selectedDestination = NavDestination.SUBJECTS
                            slideOverStack = SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.SubjectDetail(result.id))
                            )
                        }
                        SearchResultKind.ASSIGNMENT -> {
                            selectedDestination = NavDestination.DEADLINES
                            slideOverStack = SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.AssignmentDetail(result.id))
                            )
                        }
                        SearchResultKind.NOTE -> {
                            selectedDestination = NavDestination.NOTES
                            slideOverStack = SlideOverStack(
                                layers = listOf(BoardBuddySlideOver.NoteEditor(noteId = result.id))
                            )
                        }
                        SearchResultKind.ATTACHMENT -> {
                            val att = attachmentsById[result.id]
                            if (att != null && att.isImage) {
                                lightboxAttachment = att
                            } else {
                                when (result.linkedTargetType) {
                                    AttachmentTargetType.SUBJECT -> if (result.linkedTargetId != null) {
                                        selectedDestination = NavDestination.SUBJECTS
                                        slideOverStack = SlideOverStack(
                                            layers = listOf(BoardBuddySlideOver.SubjectDetail(result.linkedTargetId))
                                        )
                                    }
                                    AttachmentTargetType.ASSIGNMENT -> if (result.linkedTargetId != null) {
                                        selectedDestination = NavDestination.DEADLINES
                                        slideOverStack = SlideOverStack(
                                            layers = listOf(BoardBuddySlideOver.AssignmentDetail(result.linkedTargetId))
                                        )
                                    }
                                    AttachmentTargetType.NOTE -> if (result.linkedTargetId != null) {
                                        selectedDestination = NavDestination.NOTES
                                        slideOverStack = SlideOverStack(
                                            layers = listOf(BoardBuddySlideOver.NoteEditor(noteId = result.linkedTargetId))
                                        )
                                    }
                                    AttachmentTargetType.SCHEDULE_BLOCK -> if (result.linkedTargetId != null) {
                                        selectedDestination = NavDestination.SCHEDULE
                                        val blk = scheduleBlocks.firstOrNull { it.id == result.linkedTargetId }
                                        val occDate = if (blk != null && !blk.isRecurring && blk.specificDate != null) {
                                            blk.specificDate
                                        } else if (blk != null && blk.dayOfWeek != null) {
                                            val weekDates = ScheduleEngine.weekDates(ScheduleEngine.weekStartMonday(today))
                                            weekDates.firstOrNull { ScheduleEngine.isoDayOfWeek(it) == blk.dayOfWeek } ?: today
                                        } else {
                                            today
                                        }
                                        slideOverStack = SlideOverStack(
                                            layers = listOf(
                                                BoardBuddySlideOver.ScheduleDetail(
                                                    blockId = result.linkedTargetId,
                                                    originalOccurrenceDate = occDate
                                                )
                                            )
                                        )
                                    }
                                    null -> if (att != null) {
                                        val opened = PlatformFiles.openInDefaultApp(attachmentRepository.resolveAttachmentPath(att))
                                        if (!opened) {
                                            coroutineScope.launch {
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
            )
        }

        lightboxAttachment?.let { att ->
            ImageLightboxDialog(
                attachment = att,
                path = attachmentRepository.resolveAttachmentPath(att),
                onDismiss = { lightboxAttachment = null }
            )
        }
            }
        }
    }
}
