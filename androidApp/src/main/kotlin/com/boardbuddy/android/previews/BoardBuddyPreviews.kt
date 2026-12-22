package com.boardbuddy.android.previews

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.boardbuddy.model.AppSettings
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.BackupExportResult
import com.boardbuddy.model.BackupRestoreResult
import com.boardbuddy.model.NavDestination
import com.boardbuddy.model.Note
import com.boardbuddy.model.NotificationPermissionStatus
import com.boardbuddy.model.PlatformCapabilities
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.StrokePoint
import com.boardbuddy.model.Subject
import com.boardbuddy.model.ThemeMode
import com.boardbuddy.model.ThemePreset
import com.boardbuddy.model.WhiteboardBrushSize
import com.boardbuddy.model.WhiteboardInk
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.model.WhiteboardStroke
import com.boardbuddy.model.WhiteboardTool
import com.boardbuddy.ui.components.BlackboardNavigationRail
import com.boardbuddy.ui.components.MobileBottomNavBar
import com.boardbuddy.ui.components.MobileTopAppBar
import com.boardbuddy.ui.notes.NoteEditorSlideOver
import com.boardbuddy.ui.schedule.ScheduleScreen
import com.boardbuddy.ui.settings.SettingsScreen
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalPlatformCapabilities
import com.boardbuddy.ui.theme.resolveWindowSize
import com.boardbuddy.ui.today.TodayScreen
import com.boardbuddy.ui.whiteboard.WhiteboardScreen
import kotlinx.datetime.LocalDate

private val previewToday = LocalDate(2026, 12, 18)
private const val PREVIEW_MINUTE = 10 * 60 + 15

private val previewAndroidCapabilities = PlatformCapabilities(
    platformName = "Android",
    showAndroidNotificationCard = true,
    notificationPermissionStatus = NotificationPermissionStatus.GRANTED
)

private val sampleSubjects = listOf(
    Subject(
        id = "subj-1",
        code = "CS 301",
        name = "Operating Systems",
        instructor = "Dr. Lin",
        room = "ENG 204",
        colorHex = "#2563EB",
        description = "Kernel design and concurrency.",
        createdAt = 1L,
        updatedAt = 1L
    ),
    Subject(
        id = "subj-2",
        code = "MATH 240",
        name = "Linear Algebra",
        instructor = "Prof. Rivera",
        room = "SCI 112",
        colorHex = "#059669",
        description = "Eigenvalues and vector spaces.",
        createdAt = 1L,
        updatedAt = 1L
    )
)

private val sampleBlocks = listOf(
    ScheduleBlock(
        id = "blk-1",
        subjectId = "subj-1",
        title = "OS Lecture",
        location = "ENG 204",
        isRecurring = true,
        dayOfWeek = 5, // Friday (2026-12-18)
        specificDate = null,
        startMinute = 9 * 60,
        endMinute = 10 * 60 + 30,
        colorHex = "#2563EB",
        reminderMinutesBefore = 15,
        reminderMuted = false,
        createdAt = 1L,
        updatedAt = 1L
    ),
    ScheduleBlock(
        id = "blk-2",
        subjectId = "subj-2",
        title = "Linear Algebra Seminar",
        location = "SCI 112",
        isRecurring = true,
        dayOfWeek = 5,
        specificDate = null,
        startMinute = 13 * 60,
        endMinute = 14 * 60 + 15,
        colorHex = "#059669",
        reminderMinutesBefore = 15,
        reminderMuted = false,
        createdAt = 1L,
        updatedAt = 1L
    )
)

private val sampleAssignments = listOf(
    Assignment(
        id = "asg-1",
        subjectId = "subj-1",
        title = "Scheduler Lab Milestone",
        description = "Implement priority scheduling and tests.",
        dueDate = previewToday,
        dueMinute = 23 * 60 + 59,
        status = AssignmentStatus.IN_PROGRESS,
        priority = AssignmentPriority.HIGH,
        reminderOffsetsMinutes = listOf(1440, 60),
        reminderMuted = false,
        completedAt = null,
        createdAt = 1L,
        updatedAt = 1L
    ),
    Assignment(
        id = "asg-2",
        subjectId = "subj-2",
        title = "Problem Set 6",
        description = "Orthogonal projections.",
        dueDate = LocalDate(2026, 12, 20),
        dueMinute = 18 * 60,
        status = AssignmentStatus.TODO,
        priority = AssignmentPriority.MEDIUM,
        reminderOffsetsMinutes = null,
        reminderMuted = false,
        completedAt = null,
        createdAt = 1L,
        updatedAt = 1L
    )
)

private val sampleNote = Note(
    id = "note-1",
    title = "Week 12 Kernel Review",
    contentMarkdown = "# Threading & Locks\n- **Mutex** guards critical sections\n- [ ] Review deadlock avoidance",
    subjectId = "subj-1",
    scheduleBlockId = null,
    assignmentId = null,
    createdAt = 1L,
    updatedAt = 1L
)

private val sampleWhiteboardState = WhiteboardState(
    strokes = listOf(
        WhiteboardStroke(
            id = 1L,
            tool = WhiteboardTool.PEN,
            ink = WhiteboardInk.COBALT,
            strokeWidthDp = WhiteboardBrushSize.MEDIUM.penWidthDp,
            points = listOf(
                StrokePoint(36f, 64f),
                StrokePoint(110f, 92f),
                StrokePoint(180f, 52f),
                StrokePoint(240f, 120f)
            )
        )
    ),
    undoStack = listOf(emptyList()),
    selectedTool = WhiteboardTool.PEN,
    selectedInk = WhiteboardInk.COBALT,
    selectedBrushSize = WhiteboardBrushSize.MEDIUM,
    nextStrokeId = 2L
)

@Composable
private fun PreviewEnvironment(
    themeMode: ThemeMode = if (isSystemInDarkTheme()) ThemeMode.DARK else ThemeMode.LIGHT,
    capabilities: PlatformCapabilities = previewAndroidCapabilities,
    content: @Composable () -> Unit
) {
    BoardBuddyTheme(themeMode = themeMode, themePreset = ThemePreset.SLATE) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val windowSize = resolveWindowSize(maxWidth)
            CompositionLocalProvider(
                LocalPlatformCapabilities provides capabilities,
                LocalBoardBuddyWindowSize provides windowSize
            ) {
                content()
            }
        }
    }
}

@Composable
private fun MobileShellScaffoldPreview(
    destination: NavDestination,
    content: @Composable () -> Unit
) {
    val themeMode = if (isSystemInDarkTheme()) ThemeMode.DARK else ThemeMode.LIGHT
    PreviewEnvironment(themeMode = themeMode) {
        Scaffold(
            containerColor = BoardBuddyColors.WorkspaceBg,
            topBar = {
                MobileTopAppBar(
                    selectedDestination = destination,
                    onSelectDestination = {},
                    onQuickSearchClick = {},
                    themeMode = themeMode,
                    onToggleThemeMode = {}
                )
            },
            bottomBar = {
                MobileBottomNavBar(
                    selectedDestination = destination,
                    onSelectDestination = {}
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                content()
            }
        }
    }
}

@Preview(name = "Today 320dp 2x", widthDp = 320, heightDp = 760, fontScale = 2.0f, showBackground = true)
@Composable
fun TodayPhoneNarrowLargeFontPreview() {
    MobileShellScaffoldPreview(destination = NavDestination.TODAY) {
        TodayScreen(
            blocks = sampleBlocks,
            overrides = emptyList(),
            assignments = sampleAssignments,
            subjects = sampleSubjects,
            today = previewToday,
            currentMinute = PREVIEW_MINUTE,
            onOpenScheduleInstance = {},
            onOpenAssignment = {},
            onToggleAssignmentDone = {},
            onQuickAddAssignment = {},
            onQuickAddScheduleBlock = {},
            onQuickAddSubject = {},
            onNavigateSchedule = {},
            onNavigateDeadlines = {}
        )
    }
}

@Preview(name = "Today 411dp Light", widthDp = 411, heightDp = 891, showBackground = true)
@Preview(
    name = "Today 411dp Dark",
    widthDp = 411,
    heightDp = 891,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true
)
@Composable
fun TodayPhoneStandardPreview() {
    MobileShellScaffoldPreview(destination = NavDestination.TODAY) {
        TodayScreen(
            blocks = sampleBlocks,
            overrides = emptyList(),
            assignments = sampleAssignments,
            subjects = sampleSubjects,
            today = previewToday,
            currentMinute = PREVIEW_MINUTE,
            onOpenScheduleInstance = {},
            onOpenAssignment = {},
            onToggleAssignmentDone = {},
            onQuickAddAssignment = {},
            onQuickAddScheduleBlock = {},
            onQuickAddSubject = {},
            onNavigateSchedule = {},
            onNavigateDeadlines = {}
        )
    }
}

@Preview(name = "Schedule 320dp 2x", widthDp = 320, heightDp = 760, fontScale = 2.0f, showBackground = true)
@Preview(name = "Schedule 411dp", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
fun SchedulePhoneCompactPreview() {
    MobileShellScaffoldPreview(destination = NavDestination.SCHEDULE) {
        ScheduleScreen(
            blocks = sampleBlocks,
            overrides = emptyList(),
            subjects = sampleSubjects,
            today = previewToday,
            currentMinute = PREVIEW_MINUTE,
            onOpenInstance = {},
            onCreateFromSlot = { _, _, _ -> },
            onRestoreOccurrence = { _, _ -> }
        )
    }
}

@Preview(name = "Whiteboard 320dp 2x", widthDp = 320, heightDp = 760, fontScale = 2.0f, showBackground = true)
@Preview(name = "Whiteboard 411dp", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
fun WhiteboardPhonePreview() {
    MobileShellScaffoldPreview(destination = NavDestination.WHITEBOARD) {
        WhiteboardScreen(
            state = sampleWhiteboardState,
            onSelectTool = {},
            onSelectInk = {},
            onSelectBrushSize = {},
            onBeginStroke = {},
            onAppendPoint = {},
            onCommitStroke = {},
            onUndo = {},
            onRedo = {},
            onClear = {}
        )
    }
}

@Preview(name = "NoteEditor 411dp", widthDp = 411, heightDp = 891, showBackground = true)
@Composable
fun NoteEditorPhonePreview() {
    PreviewEnvironment(themeMode = ThemeMode.LIGHT) {
        Surface(color = BoardBuddyColors.SurfaceCard, modifier = Modifier.fillMaxSize()) {
            NoteEditorSlideOver(
                existingNote = sampleNote,
                subjects = sampleSubjects,
                linkedScheduleBlock = null,
                linkedAssignment = null,
                attachmentsForNote = emptyList(),
                resolveAttachmentPath = { "" },
                initialSubjectId = null,
                initialScheduleBlockId = null,
                initialAssignmentId = null,
                isStackedLayer = false,
                onClose = {},
                onSave = { _, _ -> },
                onTogglePreviewCheckboxPersist = { _, _, _ -> },
                onDeleteConfirmed = {},
                onImportFilesForNote = { _, _ -> emptyList() },
                onOpenLightbox = {},
                onRemoveAttachment = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Settings 320dp 2x", widthDp = 320, heightDp = 960, fontScale = 2.0f, showBackground = true)
@Preview(name = "Settings 411dp", widthDp = 411, heightDp = 960, showBackground = true)
@Composable
fun SettingsPhonePreview() {
    MobileShellScaffoldPreview(destination = NavDestination.SETTINGS) {
        SettingsScreen(
            settings = AppSettings(),
            platformCapabilities = previewAndroidCapabilities,
            onUpdateSettings = {},
            onToggleWindowsStartup = { Result.success(Unit) },
            onSendTestNotification = {},
            onExportBackup = { BackupExportResult.Failure("Preview") },
            onRestoreBackup = { BackupRestoreResult.Failure("Preview") }
        )
    }
}

@Preview(name = "Tablet 900dp Schedule", widthDp = 900, heightDp = 640, showBackground = true)
@Composable
fun TabletExpandedSchedulePreview() {
    PreviewEnvironment(themeMode = ThemeMode.LIGHT) {
        Row(modifier = Modifier.fillMaxSize()) {
            BlackboardNavigationRail(
                selectedDestination = NavDestination.SCHEDULE,
                onSelectDestination = {},
                onQuickSearchClick = {},
                themeMode = ThemeMode.LIGHT,
                onToggleThemeMode = {}
            )
            ScheduleScreen(
                blocks = sampleBlocks,
                overrides = emptyList(),
                subjects = sampleSubjects,
                today = previewToday,
                currentMinute = PREVIEW_MINUTE,
                onOpenInstance = {},
                onCreateFromSlot = { _, _, _ -> },
                onRestoreOccurrence = { _, _ -> },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
