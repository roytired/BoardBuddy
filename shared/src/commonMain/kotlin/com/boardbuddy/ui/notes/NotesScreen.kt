package com.boardbuddy.ui.notes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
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
import com.boardbuddy.model.AttachmentLink
import com.boardbuddy.model.AttachmentTargetType
import com.boardbuddy.model.MarkdownEngine
import com.boardbuddy.model.Note
import com.boardbuddy.model.ScheduleBlock
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize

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
    attachmentLinks: List<AttachmentLink>,
    onOpenNote: (String) -> Unit,
    onCreateNote: (preselectedSubjectId: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var scopeFilter by rememberSaveable(
        stateSaver = Saver(
            save = { it.ordinal },
            restore = { ord -> NoteScopeFilter.entries.getOrElse(ord) { NoteScopeFilter.ALL } }
        )
    ) {
        mutableStateOf(NoteScopeFilter.ALL)
    }
    var selectedSubjectId by rememberSaveable { mutableStateOf<String?>(null) }

    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }
    val assignmentsById = remember(assignments) { assignments.associateBy { it.id } }
    val blocksById = remember(scheduleBlocks) { scheduleBlocks.associateBy { it.id } }
    val attachmentCountByNoteId = remember(attachmentLinks) {
        attachmentLinks
            .filter { it.targetType == AttachmentTargetType.NOTE }
            .groupingBy { it.targetId }
            .eachCount()
    }

    val filteredNotes = remember(notes, searchQuery, scopeFilter, selectedSubjectId, subjectsById) {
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

            if (selectedSubjectId != null && note.subjectId != selectedSubjectId) {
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
        if (isCompact) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.headlineSmall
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

                    Button(
                        onClick = { onCreateNote(selectedSubjectId) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BoardBuddyColors.BrandPrimary,
                            contentColor = BoardBuddyColors.OnBrandPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Note", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                if (notes.isNotEmpty()) {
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
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BoardBuddyColors.SurfaceCard,
                            unfocusedContainerColor = BoardBuddyColors.SurfaceCard,
                            focusedBorderColor = BoardBuddyColors.BrandPrimary,
                            unfocusedBorderColor = BoardBuddyColors.BorderSubtle
                        )
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.headlineMedium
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
                            modifier = Modifier.widthIn(min = 230.dp, max = 290.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BoardBuddyColors.SurfaceCard,
                                unfocusedContainerColor = BoardBuddyColors.SurfaceCard,
                                focusedBorderColor = BoardBuddyColors.BrandPrimary,
                                unfocusedBorderColor = BoardBuddyColors.BorderSubtle
                            )
                        )
                    }

                    Button(
                        onClick = { onCreateNote(selectedSubjectId) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BoardBuddyColors.BrandPrimary,
                            contentColor = BoardBuddyColors.OnBrandPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("New Note", fontWeight = FontWeight.SemiBold)
                    }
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
                    FilterChip(
                        selected = scopeFilter == sf,
                        onClick = {
                            scopeFilter = sf
                            if (sf == NoteScopeFilter.STANDALONE) selectedSubjectId = null
                        },
                        label = { Text(sf.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }

                subjects.forEach { subj ->
                    val selected = selectedSubjectId == subj.id
                    val swatch = SubjectColorPalette.parseHexColor(subj.colorHex)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedSubjectId = if (selected) null else subj.id
                            if (selectedSubjectId != null && scopeFilter == NoteScopeFilter.STANDALONE) {
                                scopeFilter = NoteScopeFilter.ALL
                            }
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                            )
                        },
                        label = { Text(subj.code, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = swatch.copy(alpha = 0.14f),
                            selectedLabelColor = BoardBuddyColors.TextPrimary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 20.dp))

        when {
            notes.isEmpty() -> {
                EmptyNotesState(
                    onCreateNote = { onCreateNote(null) },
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
                        OutlinedButton(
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
                            attachmentCount = attachmentCountByNoteId[note.id] ?: 0,
                            onClick = { onOpenNote(note.id) }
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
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

@Composable
private fun EmptyNotesState(
    onCreateNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BoardBuddyColors.BrandPrimarySoft,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = BoardBuddyIcons.Notes,
                            contentDescription = null,
                            tint = BoardBuddyColors.BrandPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text("Capture your study notes", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Create standalone Markdown notes or attach lecture notes, checklists, images, and PDFs directly to subjects, classes, and deadlines.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onCreateNote,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BoardBuddyColors.BrandPrimary,
                        contentColor = BoardBuddyColors.OnBrandPrimary
                    )
                ) {
                    Icon(
                        imageVector = BoardBuddyIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Note", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
