package com.boardbuddy.ui.notes

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.boardbuddy.ui.components.BoardBuddyButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.boardbuddy.ui.components.BoardBuddyOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.MarkdownEngine
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.model.resolveValidSubjectFilter
import com.boardbuddy.ui.components.BoardBuddyFilterChip
import com.boardbuddy.ui.components.EmptyWorkspaceCard
import com.boardbuddy.ui.components.SubjectChipSelector
import com.boardbuddy.ui.components.enumOrdinalSaver
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.boardBuddyCardPressScale

private enum class NoteScopeFilter(val label: String) {
    ALL("All Notes"),
    STANDALONE("Standalone"),
    ATTACHED_ITEMS("Attached to Classes / Deadlines")
}

/**
 * Blackboard Ultra Notes workspace displaying standalone, subject-linked,
 * and class/assignment-attached Markdown notes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    notes: List<Note>,
    subjects: List<Subject>,
    assignments: List<Assignment>,
    scheduleBlocks: List<ScheduleBlock>,
    noteAttachmentCountById: Map<String, Int>,
    onOpenNote: (String) -> Unit,
    onCreateNote: (preselectedSubjectId: String?) -> Unit,
    subjectsLoaded: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var scopeFilter by rememberSaveable(stateSaver = enumOrdinalSaver(NoteScopeFilter.ALL)) {
        mutableStateOf(NoteScopeFilter.ALL)
    }
    var selectedSubjectId by rememberSaveable { mutableStateOf<String?>(null) }
    val effectiveSubjectId = remember(selectedSubjectId, subjects, subjectsLoaded) {
        if (subjectsLoaded) resolveValidSubjectFilter(selectedSubjectId, subjects) else selectedSubjectId
    }
    LaunchedEffect(subjectsLoaded, selectedSubjectId, effectiveSubjectId) {
        if (subjectsLoaded && selectedSubjectId != effectiveSubjectId) {
            selectedSubjectId = effectiveSubjectId
        }
    }

    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }
    val assignmentsById = remember(assignments) { assignments.associateBy { it.id } }
    val blocksById = remember(scheduleBlocks) { scheduleBlocks.associateBy { it.id } }

    val filteredNotes = remember(notes, searchQuery, scopeFilter, effectiveSubjectId, subjectsById) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val matchesScope = when (scopeFilter) {
                NoteScopeFilter.ALL -> true
                NoteScopeFilter.STANDALONE ->
                    note.subjectId == null && note.scheduleBlockId == null && note.assignmentId == null
                NoteScopeFilter.ATTACHED_ITEMS ->
                    note.scheduleBlockId != null || note.assignmentId != null
            }
            if (!matchesScope) return@filter false

            if (effectiveSubjectId != null && note.subjectId != effectiveSubjectId) {
                return@filter false
            }

            if (q.isNotEmpty()) {
                val subj = note.subjectId?.let { subjectsById[it] }
                val matchesQuery = note.title.lowercase().contains(q) ||
                    note.contentMarkdown.lowercase().contains(q) ||
                    (subj?.code?.lowercase()?.contains(q) == true) ||
                    (subj?.name?.lowercase()?.contains(q) == true)
                if (!matchesQuery) return@filter false
            }
            true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBuddyColors.WorkspaceBg)
            .padding(
                horizontal = if (isCompact) 16.dp else 32.dp,
                vertical = if (isCompact) 16.dp else 26.dp
            )
    ) {
        val titleWithBadge: @Composable () -> Unit = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
            ) {
                Text(
                    text = "Notes",
                    style = if (isCompact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium
                )
                Surface(
                    color = BoardBuddyColors.BrandPrimarySoft,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "${notes.size}",
                        color = BoardBuddyColors.BrandPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }
        val filterField: @Composable (Modifier) -> Unit = { fieldModifier ->
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter notes...", fontSize = 13.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = BoardBuddyIcons.Search,
                        contentDescription = null,
                        tint = BoardBuddyColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                modifier = fieldModifier,
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BoardBuddyColors.SurfaceCard,
                    unfocusedContainerColor = BoardBuddyColors.SurfaceCard,
                    focusedBorderColor = BoardBuddyColors.BrandPrimary,
                    unfocusedBorderColor = BoardBuddyColors.BorderSubtle
                )
            )
        }
        val primaryAction: @Composable () -> Unit = {
            BoardBuddyButton(
                onClick = { onCreateNote(effectiveSubjectId) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BoardBuddyColors.BrandPrimary,
                    contentColor = BoardBuddyColors.OnBrandPrimary
                ),
                contentPadding = if (isCompact) {
                    PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                } else {
                    PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                },
                modifier = if (isCompact) Modifier.heightIn(min = 44.dp) else Modifier
            ) {
                Icon(
                    imageVector = BoardBuddyIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCompact) 16.dp else 18.dp)
                )
                Spacer(modifier = Modifier.width(if (isCompact) 6.dp else 8.dp))
                Text("New Note", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    titleWithBadge()
                    primaryAction()
                }

                if (notes.isNotEmpty()) {
                    filterField(Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    titleWithBadge()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Write Markdown notes with interactive checklists and attach offline images or study files.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (notes.isNotEmpty()) {
                        filterField(Modifier.widthIn(min = 230.dp, max = 290.dp))
                    }
                    primaryAction()
                }
            }
        }

        if (notes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NoteScopeFilter.entries.forEach { sf ->
                    BoardBuddyFilterChip(
                        selected = scopeFilter == sf,
                        onClick = {
                            scopeFilter = sf
                            if (sf == NoteScopeFilter.STANDALONE) selectedSubjectId = null
                        },
                        label = { Text(sf.label, fontSize = 12.sp) }
                    )
                }

                SubjectChipSelector(
                    subjects = subjects,
                    selectedSubjectId = effectiveSubjectId,
                    onSelectSubject = { subj ->
                        selectedSubjectId = if (effectiveSubjectId == subj.id) null else subj.id
                        if (selectedSubjectId != null && scopeFilter == NoteScopeFilter.STANDALONE) {
                            scopeFilter = NoteScopeFilter.ALL
                        }
                    },
                    labelFontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 20.dp))

        when {
            notes.isEmpty() -> {
                EmptyWorkspaceCard(
                    icon = BoardBuddyIcons.Notes,
                    title = "Capture your study notes",
                    description = "Create standalone Markdown notes or attach lecture notes, checklists, images, and PDFs directly to subjects, classes, and deadlines.",
                    actionLabel = "Create Note",
                    onAction = { onCreateNote(null) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            filteredNotes.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No matching notes", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        BoardBuddyOutlinedButton(
                            onClick = {
                                searchQuery = ""
                                scopeFilter = NoteScopeFilter.ALL
                                selectedSubjectId = null
                            }
                        ) {
                            Text("Clear Filters")
                        }
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isCompact) 260.dp else 310.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 18.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = filteredNotes,
                        key = { it.id }
                    ) { note ->
                        val subject = note.subjectId?.let { subjectsById[it] }
                        val contextBadge = when {
                            note.assignmentId != null -> assignmentsById[note.assignmentId]?.title?.let { "Deadline: $it" } ?: "Deadline Note"
                            note.scheduleBlockId != null -> blocksById[note.scheduleBlockId]?.title?.let { "Class: $it" } ?: "Class Note"
                            else -> null
                        }
                        NoteSummaryCard(
                            note = note,
                            subject = subject,
                            contextLabel = contextBadge,
                            attachmentCount = noteAttachmentCountById[note.id] ?: 0,
                            onClick = { onOpenNote(note.id) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = BoardBuddyMotion.itemFadeInSpec(),
                                placementSpec = BoardBuddyMotion.itemPlacementSpec(),
                                fadeOutSpec = BoardBuddyMotion.itemFadeOutSpec()
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable Blackboard Ultra note card for the Notes workspace, Subject detail, Assignment detail, and Schedule detail.
 */
@Composable
fun NoteSummaryCard(
    note: Note,
    subject: Subject?,
    contextLabel: String?,
    attachmentCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = subject?.let { SubjectColorPalette.parseHexColor(it.colorHex) }
        ?: BoardBuddyColors.BrandPrimary
    val snippet = remember(note.contentMarkdown) {
        MarkdownEngine.plainPreviewSnippet(note.contentMarkdown, maxChars = 110)
    }
    val (checked, total) = remember(note.contentMarkdown) {
        MarkdownEngine.checklistProgress(note.contentMarkdown)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (isHovered || isFocused) {
            accent.copy(alpha = if (BoardBuddyColors.IsDark) 0.55f else 0.45f)
        } else {
            BoardBuddyColors.BorderSubtle
        },
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "noteCardBorder"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .boardBuddyCardPressScale(interactionSource)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = BoardBuddyMotion.tintOnlyIndication(BoardBuddyColors.IsDark),
                onClick = onClick
            ),
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = if (subject != null) accent else BoardBuddyColors.SurfaceMuted,
                            shape = RoundedCornerShape(5.dp),
                            border = if (subject == null) BorderStroke(1.dp, BoardBuddyColors.BorderSubtle) else null
                        ) {
                            Text(
                                text = subject?.code ?: "Standalone",
                                color = if (subject != null) Color.White else BoardBuddyColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (contextLabel != null) {
                            Surface(
                                color = BoardBuddyColors.BrandPrimarySoft,
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = contextLabel,
                                    color = BoardBuddyColors.BrandPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = BoardBuddyIcons.ChevronRight,
                        contentDescription = "Open note",
                        tint = BoardBuddyColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = snippet.ifBlank { "Empty note — click to start writing." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (snippet.isBlank()) BoardBuddyColors.TextMuted else BoardBuddyColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (total > 0 || attachmentCount > 0) {
                    HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (total > 0) {
                            Text(
                                text = "$checked/$total tasks",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (checked == total) BoardBuddyColors.Success else BoardBuddyColors.BrandPrimary
                            )
                        }
                        if (attachmentCount > 0) {
                            Text(
                                text = "$attachmentCount file(s)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = BoardBuddyColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
