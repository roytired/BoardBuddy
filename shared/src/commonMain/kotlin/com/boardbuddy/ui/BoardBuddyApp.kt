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
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.boardbuddy.ui.components.BoardBuddyTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import com.boardbuddy.data.BoardBuddyRepositories
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.Attachment
import com.boardbuddy.model.AttachmentImportOutcome
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.Note
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.ScheduleInstance
import com.boardbuddy.model.ScheduleOverride
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.WhiteboardReducer
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.platform.PlatformBackHandler
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.attachments.ImageLightboxDialog
import com.boardbuddy.ui.components.BlackboardNavigationRail
import com.boardbuddy.ui.components.MobileBottomNavBar
import com.boardbuddy.ui.components.MobileTopAppBar
import com.boardbuddy.ui.navigation.SlideOverHost
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.search.QuickSearchDialog
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalPlatformCapabilities
import com.boardbuddy.ui.theme.resolveWindowSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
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
        val initialAssignmentId: String? = null,
        val fallbackNote: Note? = null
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

@Immutable
internal data class WorkspaceSnapshot(
    val subjectsWithStats: List<SubjectWithStats>,
    val subjects: List<Subject>,
    val subjectsById: Map<String, Subject>,
    val subjectsLoaded: Boolean = true,
    val scheduleBlocks: List<ScheduleBlock>,
    val scheduleOverrides: List<ScheduleOverride>,
    val assignments: List<Assignment>,
    val notes: List<Note>,
    val attachments: List<Attachment>,
    val attachmentLinks: List<AttachmentLink>,
    val attachmentsById: Map<String, Attachment>,
    val attachmentsByTarget: Map<Pair<AttachmentTargetType, String>, List<Attachment>>,
    val noteAttachmentCountById: Map<String, Int>,
    val appSettings: AppSettings
) {
    fun attachmentsForTarget(targetType: AttachmentTargetType, targetId: String): List<Attachment> =
        attachmentsByTarget[targetType to targetId].orEmpty()
}

/**
 * Root Compose UI shared across Desktop (v1) and Phase 2 Android targets.
 */
@Composable
fun BoardBuddyApp(
    repositories: BoardBuddyRepositories,
    platformCapabilities: PlatformCapabilities = PlatformCapabilities(),
    initialSettings: AppSettings = AppSettings(),
    initialBannerMessage: String? = null,
    onConsumeInitialBannerMessage: () -> Unit = {},
    pendingDeepLink: BoardBuddyDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    pendingRestoreTarget: Pair<String, String>? = null,
    onConsumePendingRestoreTarget: () -> Unit = {},
    onActiveAttachmentTargetChanged: ((Pair<AttachmentTargetType, String>?) -> Unit)? = null,
    clockRefreshTrigger: Int = 0,
    externalWhiteboardState: WhiteboardState? = null,
    onExternalWhiteboardStateChange: (((WhiteboardState) -> WhiteboardState) -> Unit)? = null,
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
    val subjectsWithStatsState by repositories.subjects.observeSubjectsWithStats().collectAsState(initial = null)
    val subjectsLoaded = subjectsWithStatsState != null
    val subjectsWithStats = subjectsWithStatsState.orEmpty()
    val scheduleBlocks by repositories.schedule.observeAllBlocks().collectAsState(initial = emptyList())
    val scheduleOverrides by repositories.schedule.observeAllOverrides().collectAsState(initial = emptyList())
    val assignments by repositories.assignments.observeAllAssignments().collectAsState(initial = emptyList())
    val notes by repositories.notes.observeAllNotes().collectAsState(initial = emptyList())
    val attachments by repositories.attachments.observeAllAttachments().collectAsState(initial = emptyList())
    val attachmentLinks by repositories.attachments.observeAllLinks().collectAsState(initial = emptyList())
    val appSettings by repositories.settings.observeSettings().collectAsState(initial = initialSettings)

    val subjects = remember(subjectsWithStats) { subjectsWithStats.map { it.subject } }
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }
    val attachmentsById = remember(attachments) { attachments.associateBy { it.id } }
    val attachmentsByTarget = remember(attachments, attachmentLinks) {
        val targetsByAttId = HashMap<String, MutableList<Pair<AttachmentTargetType, String>>>()
        for (link in attachmentLinks) {
            targetsByAttId.getOrPut(link.attachmentId) { mutableListOf() }
                .add(link.targetType to link.targetId)
        }
        val result = HashMap<Pair<AttachmentTargetType, String>, MutableList<Attachment>>()
        for (att in attachments) {
            val targets = targetsByAttId[att.id] ?: continue
            val seenTargets = HashSet<Pair<AttachmentTargetType, String>>()
            for (target in targets) {
                if (seenTargets.add(target)) {
                    result.getOrPut(target) { mutableListOf() }.add(att)
                }
            }
        }
        result
    }
    val noteAttachmentCountById = remember(attachmentLinks) {
        attachmentLinks
            .filter { it.targetType == AttachmentTargetType.NOTE }
            .groupingBy { it.targetId }
            .eachCount()
    }
    val workspace = remember(
        subjectsWithStats,
        subjects,
        subjectsById,
        subjectsLoaded,
        scheduleBlocks,
        scheduleOverrides,
        assignments,
        notes,
        attachments,
        attachmentLinks,
        attachmentsById,
        attachmentsByTarget,
        noteAttachmentCountById,
        appSettings
    ) {
        WorkspaceSnapshot(
            subjectsWithStats = subjectsWithStats,
            subjects = subjects,
            subjectsById = subjectsById,
            subjectsLoaded = subjectsLoaded,
            scheduleBlocks = scheduleBlocks,
            scheduleOverrides = scheduleOverrides,
            assignments = assignments,
            notes = notes,
            attachments = attachments,
            attachmentLinks = attachmentLinks,
            attachmentsById = attachmentsById,
            attachmentsByTarget = attachmentsByTarget,
            noteAttachmentCountById = noteAttachmentCountById,
            appSettings = appSettings
        )
    }

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val actionQueue = remember(coroutineScope, snackbarHostState) {
        SequentialActionQueue(
            scope = coroutineScope,
            onError = { errorPrefix, throwable ->
                coroutineScope.launch {
                    runCatching {
                        snackbarHostState.showSnackbar(
                            "$errorPrefix: ${throwable.message ?: "Unexpected error"}"
                        )
                    }
                }
            }
        )
    }
    DisposableEffect(actionQueue) {
        onDispose { actionQueue.close() }
    }

    val initialNow = remember { PlatformUtil.currentDateAndMinute() }
    var today by remember { mutableStateOf(initialNow.first) }
    var currentMinute by remember { mutableStateOf(initialNow.second) }

    LaunchedEffect(clockRefreshTrigger) {
        if (clockRefreshTrigger > 0) {
            val (nowDate, nowMinute) = PlatformUtil.currentDateAndMinute()
            today = nowDate
            currentMinute = nowMinute
        }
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
            coroutineScope.launchSafely { snackbarHostState.showSnackbar(msg) }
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
    val localWhiteboardState = remember { mutableStateOf(WhiteboardState()) }
    val whiteboardState = externalWhiteboardState ?: localWhiteboardState.value
    val currentExternalWhiteboardUpdater by rememberUpdatedState(onExternalWhiteboardStateChange)
    val updateWhiteboardState: ((WhiteboardState) -> WhiteboardState) -> Unit = remember {
        { transform ->
            val externalUpdater = currentExternalWhiteboardUpdater
            if (externalUpdater != null) {
                externalUpdater(transform)
            } else {
                localWhiteboardState.value = transform(localWhiteboardState.value)
            }
        }
    }

    val currentActiveTargetCallback by rememberUpdatedState(onActiveAttachmentTargetChanged)
    LaunchedEffect(slideOverStack.top) {
        val activeTarget = when (val top = slideOverStack.top) {
            is BoardBuddySlideOver.SubjectDetail -> AttachmentTargetType.SUBJECT to top.subjectId
            is BoardBuddySlideOver.ScheduleDetail -> AttachmentTargetType.SCHEDULE_BLOCK to top.blockId
            is BoardBuddySlideOver.AssignmentDetail -> AttachmentTargetType.ASSIGNMENT to top.assignmentId
            is BoardBuddySlideOver.NoteEditor -> top.noteId?.let { AttachmentTargetType.NOTE to it }
            else -> null
        }
        currentActiveTargetCallback?.invoke(activeTarget)
    }

    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        onConsumeDeepLink()
        lightboxAttachment = null
        showQuickSearch = false
        when (link) {
            is BoardBuddyDeepLink.OpenScheduleBlock -> {
                selectedDestination = NavDestination.SCHEDULE
                slideOverStack = SlideOverStack.single(
                    BoardBuddySlideOver.ScheduleDetail(
                        blockId = link.blockId,
                        originalOccurrenceDate = link.originalOccurrenceDate
                    )
                )
            }
            is BoardBuddyDeepLink.OpenAssignment -> {
                selectedDestination = NavDestination.DEADLINES
                slideOverStack = SlideOverStack.single(
                    BoardBuddySlideOver.AssignmentDetail(link.assignmentId)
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
            slideOverStack.isEmpty
        if (!isWhiteboardFocused) return false
        var handled = false
        updateWhiteboardState { current ->
            handled = false
            if (current.activeStroke != null) {
                current
            } else if (isRedo && current.canRedo) {
                handled = true
                WhiteboardReducer.redo(current)
            } else if (!isRedo && current.canUndo) {
                handled = true
                WhiteboardReducer.undo(current)
            } else {
                current
            }
        }
        return handled
    }

    fun dismissTopOverlay(): Boolean = when {
        lightboxAttachment != null -> { lightboxAttachment = null; true }
        showQuickSearch -> { showQuickSearch = false; true }
        !slideOverStack.isEmpty -> { slideOverStack = slideOverStack.pop(); true }
        else -> false
    }

    SideEffect {
        onRegisterShortcuts(
            { showQuickSearch = !showQuickSearch },
            ::dismissTopOverlay,
            ::handleWhiteboardUndoRedo
        )
    }

    fun toggleAssignmentDone(assignment: Assignment) {
        actionQueue.enqueue("Failed to update assignment") {
            val nextStatus = AssignmentEngine.toggleDoneStatus(assignment.status)
            repositories.assignments.updateAssignmentStatus(assignment.id, nextStatus)
            onReminderDataChanged()
        }
    }

    suspend fun importPathsForTarget(
        targetType: AttachmentTargetType,
        targetId: String,
        paths: List<String>
    ): List<AttachmentImportOutcome> = paths.map { path ->
        repositories.attachments.importAndLinkFile(
            sourcePath = path,
            targetType = targetType,
            targetId = targetId
        )
    }

    fun removeAttachmentFromTarget(
        targetType: AttachmentTargetType,
        targetId: String,
        attachment: Attachment
    ) {
        coroutineScope.launchSafely(snackbarHostState, "Failed to remove attachment") {
            repositories.attachments.unlinkAttachment(attachment.id, targetType, targetId)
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
                if (!dismissTopOverlay() &&
                    windowSize != BoardBuddyWindowSize.EXPANDED &&
                    selectedDestination != NavDestination.TODAY
                ) {
                    selectedDestination = NavDestination.TODAY
                }
            }

            CompositionLocalProvider(
                LocalPlatformCapabilities provides platformCapabilities,
                LocalBoardBuddyWindowSize provides windowSize
            ) {
                val shortcutModifier = Modifier
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            keyEvent.isCtrlPressed &&
                            !keyEvent.isAltPressed &&
                            keyEvent.key == Key.K
                        ) {
                            showQuickSearch = !showQuickSearch
                            true
                        } else false
                    }
                    .onKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            when {
                                keyEvent.key == Key.Escape -> dismissTopOverlay()
                                keyEvent.isCtrlPressed && !keyEvent.isAltPressed && keyEvent.key == Key.Z ->
                                    handleWhiteboardUndoRedo(keyEvent.isShiftPressed)
                                keyEvent.isCtrlPressed && !keyEvent.isAltPressed && !keyEvent.isShiftPressed && keyEvent.key == Key.Y ->
                                    handleWhiteboardUndoRedo(true)
                                else -> false
                            }
                        } else false
                    }

                val snackbarContent: @Composable (SnackbarData) -> Unit = { data ->
                    Snackbar(
                        modifier = Modifier.padding(12.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        actionContentColor = MaterialTheme.colorScheme.inversePrimary,
                        action = data.visuals.actionLabel?.let { actionLabel ->
                            {
                                BoardBuddyTextButton(onClick = { data.performAction() }) {
                                    Text(text = actionLabel, color = MaterialTheme.colorScheme.inversePrimary)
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

                val toggleThemeMode: () -> Unit = {
                    coroutineScope.launchSafely(snackbarHostState, "Failed to update theme") {
                        repositories.settings.updateSettings { it.copy(themeMode = it.themeMode.toggled()) }
                    }
                }

                val mainWorkspaceContent: @Composable () -> Unit = {
                    BoardBuddyWorkspaceContent(
                        selectedDestination = selectedDestination,
                        workspace = workspace,
                        platformCapabilities = platformCapabilities,
                        today = today,
                        currentMinute = currentMinute,
                        whiteboardState = whiteboardState,
                        isOverlayOpen = showQuickSearch || lightboxAttachment != null || !slideOverStack.isEmpty,
                        repositories = repositories,
                        coroutineScope = coroutineScope,
                        snackbarHostState = snackbarHostState,
                        onSelectDestination = { selectedDestination = it },
                        onSetSlideOverStack = { slideOverStack = it },
                        onToggleAssignmentDone = ::toggleAssignmentDone,
                        onUpdateWhiteboardState = updateWhiteboardState,
                        onReminderDataChanged = onReminderDataChanged,
                        onToggleWindowsStartup = onToggleWindowsStartup,
                        onSendTestNotification = onSendTestNotification,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onExportBackup = onExportBackup,
                        onRestoreBackup = onRestoreBackup,
                        externalPendingRestoreTarget = pendingRestoreTarget,
                        onConsumeExternalPendingRestoreTarget = onConsumePendingRestoreTarget
                    )
                }

                val slideOverPanelContent: @Composable (BoardBuddySlideOver, Int) -> Unit = { layer, depthIndex ->
                    BoardBuddySlideOverContent(
                        layer = layer,
                        depthIndex = depthIndex,
                        workspace = workspace,
                        today = today,
                        currentMinute = currentMinute,
                        repositories = repositories,
                        coroutineScope = coroutineScope,
                        actionQueue = actionQueue,
                        snackbarHostState = snackbarHostState,
                        importPathsForTarget = ::importPathsForTarget,
                        removeAttachmentFromTarget = ::removeAttachmentFromTarget,
                        onToggleAssignmentDone = ::toggleAssignmentDone,
                        onUpdateSlideOverStack = { transform -> slideOverStack = transform(slideOverStack) },
                        onOpenLightbox = { lightboxAttachment = it },
                        onReminderDataChanged = onReminderDataChanged
                    )
                }

                if (windowSize == BoardBuddyWindowSize.EXPANDED) {
                    Scaffold(
                        containerColor = BoardBuddyColors.WorkspaceBg,
                        snackbarHost = {
                            SnackbarHost(hostState = snackbarHostState, snackbar = snackbarContent)
                        },
                        modifier = Modifier.fillMaxSize().then(shortcutModifier)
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
                                onToggleThemeMode = toggleThemeMode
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
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                                    .padding(bottom = if (slideOverStack.isEmpty) 84.dp else 0.dp),
                                snackbar = snackbarContent
                            )
                        },
                        modifier = Modifier.fillMaxSize().then(shortcutModifier)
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
                                            onToggleThemeMode = toggleThemeMode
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
                            handleQuickSearchResult(
                                result = result,
                                workspace = workspace,
                                today = today,
                                resolveAttachmentPath = repositories.attachments::resolveAttachmentPath,
                                coroutineScope = coroutineScope,
                                snackbarHostState = snackbarHostState,
                                onSelectDestination = { selectedDestination = it },
                                onSetSlideOverStack = { slideOverStack = it },
                                onOpenLightbox = { lightboxAttachment = it }
                            )
                        }
                    )
                }

                lightboxAttachment?.let { att ->
                    ImageLightboxDialog(
                        attachment = att,
                        path = repositories.attachments.resolveAttachmentPath(att),
                        onDismiss = { lightboxAttachment = null }
                    )
                }
            }
        }
    }
}

internal class SequentialActionQueue(
    scope: CoroutineScope,
    private val onError: (errorPrefix: String, throwable: Throwable) -> Unit
) {
    private data class QueuedAction(
        val errorPrefix: String,
        val block: suspend () -> Unit
    )

    private val channel = Channel<QueuedAction>(capacity = Channel.UNLIMITED)

    init {
        scope.launch {
            for (action in channel) {
                try {
                    action.block()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    onError(action.errorPrefix, t)
                }
            }
        }
    }

    fun enqueue(errorPrefix: String, block: suspend () -> Unit): Boolean =
        channel.trySend(QueuedAction(errorPrefix, block)).isSuccess

    fun close() {
        channel.close()
    }
}

internal fun CoroutineScope.launchSafely(
    snackbarHostState: SnackbarHostState? = null,
    errorPrefix: String? = null,
    block: suspend CoroutineScope.() -> Unit
) = launch {
    try {
        block()
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        if (snackbarHostState != null && errorPrefix != null) {
            runCatching {
                snackbarHostState.showSnackbar("$errorPrefix: ${t.message ?: "Unexpected error"}")
            }
        }
    }
}
