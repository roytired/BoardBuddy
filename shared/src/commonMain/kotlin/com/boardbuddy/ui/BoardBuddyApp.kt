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
import com.boardbuddy.data.SubjectRepository
import com.boardbuddy.model.NavDestination
import com.boardbuddy.ui.components.BlackboardNavigationRail
import com.boardbuddy.ui.navigation.SlideOverHost
import com.boardbuddy.ui.navigation.SlideOverStack
import com.boardbuddy.ui.screens.MilestonePlaceholderScreen
import com.boardbuddy.ui.subjects.SubjectDetailSlideOver
import com.boardbuddy.ui.subjects.SubjectFormSlideOver
import com.boardbuddy.ui.subjects.SubjectsScreen
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyTheme
import kotlinx.coroutines.launch

sealed interface BoardBuddySlideOver {
    data class SubjectDetail(val subjectId: String) : BoardBuddySlideOver
    data class SubjectForm(val editingSubjectId: String? = null) : BoardBuddySlideOver
}

/**
 * Root Compose UI shared across Desktop (v1) and Phase 2 Android targets.
 */
@Composable
fun BoardBuddyApp(
    subjectRepository: SubjectRepository
) {
    val subjects by subjectRepository.observeSubjectsWithStats().collectAsState(initial = emptyList())
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedDestination by remember { mutableStateOf(NavDestination.SUBJECTS) }
    var slideOverStack by remember { mutableStateOf(SlideOverStack<BoardBuddySlideOver>()) }
    var showQuickSearchPlaceholder by remember { mutableStateOf(false) }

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
                            NavDestination.SUBJECTS -> SubjectsScreen(
                                subjects = subjects,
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
                            else -> MilestonePlaceholderScreen(
                                destination = selectedDestination,
                                onGoToSubjects = { selectedDestination = NavDestination.SUBJECTS }
                            )
                        }
                    },
                    panelContent = { layer, depthIndex ->
                        when (layer) {
                            is BoardBuddySlideOver.SubjectDetail -> {
                                val item = subjects.firstOrNull { it.subject.id == layer.subjectId }
                                SubjectDetailSlideOver(
                                    subjectWithStats = item,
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
                                    }
                                )
                            }

                            is BoardBuddySlideOver.SubjectForm -> {
                                val editingSubject = layer.editingSubjectId?.let { id ->
                                    subjects.firstOrNull { it.subject.id == id }?.subject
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
