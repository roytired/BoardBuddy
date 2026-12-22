package com.boardbuddy.ui.subjects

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.model.SubjectWithStats
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize

/**
 * Blackboard Ultra-inspired Subjects workspace with course cards, live search filter,
 * and quick creation CTA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectsScreen(
    subjects: List<SubjectWithStats>,
    onOpenSubject: (String) -> Unit,
    onCreateSubject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filteredSubjects = remember(subjects, searchQuery) {
        val query = searchQuery.trim().lowercase()
        if (query.isEmpty()) {
            subjects
        } else {
            subjects.filter { item ->
                val s = item.subject
                s.code.lowercase().contains(query) ||
                    s.name.lowercase().contains(query) ||
                    s.instructor.lowercase().contains(query) ||
                    s.room.lowercase().contains(query)
            }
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
        // Header Row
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
                            text = "Subjects",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Surface(
                            color = BoardBuddyColors.BrandPrimarySoft,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${subjects.size}",
                                color = BoardBuddyColors.BrandPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onCreateSubject,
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
                        Text("New Subject", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                if (subjects.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter subjects...", fontSize = 13.sp) },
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
                            text = "Subjects",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Surface(
                            color = BoardBuddyColors.BrandPrimarySoft,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${subjects.size}",
                                color = BoardBuddyColors.BrandPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Manage your courses, instructors, rooms, and linked coursework offline.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (subjects.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter subjects...", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = BoardBuddyIcons.Search,
                                    contentDescription = null,
                                    tint = BoardBuddyColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.widthIn(min = 240.dp, max = 300.dp),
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
                        onClick = onCreateSubject,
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
                        Text("New Subject", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 24.dp))

        when {
            subjects.isEmpty() -> {
                EmptySubjectsState(
                    onCreateSubject = onCreateSubject,
                    modifier = Modifier.fillMaxSize()
                )
            }
            filteredSubjects.isEmpty() -> {
                NoMatchingSubjectsState(
                    query = searchQuery,
                    onClearFilter = { searchQuery = "" },
                    modifier = Modifier.fillMaxSize()
                )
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
                        items = filteredSubjects,
                        key = { it.subject.id }
                    ) { item ->
                        SubjectCard(
                            item = item,
                            onClick = { onOpenSubject(item.subject.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectCard(
    item: SubjectWithStats,
    onClick: () -> Unit
) {
    val subject = item.subject
    val accentColor = SubjectColorPalette.parseHexColor(subject.colorHex)

    Surface(
        modifier = Modifier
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
            // Left Blackboard Ultra course accent strip
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = accentColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = subject.code,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Icon(
                        imageVector = BoardBuddyIcons.ChevronRight,
                        contentDescription = "Open subject",
                        tint = BoardBuddyColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = subject.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MetaInfoRow(
                        icon = BoardBuddyIcons.Person,
                        text = subject.instructor.ifBlank { "No instructor set" },
                        muted = subject.instructor.isBlank()
                    )
                    MetaInfoRow(
                        icon = BoardBuddyIcons.Location,
                        text = subject.room.ifBlank { "No room set" },
                        muted = subject.room.isBlank()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = BoardBuddyColors.BorderSubtle)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    StatChip(label = "${item.scheduleCount} Classes")
                    StatChip(label = "${item.openAssignmentCount} Due")
                    StatChip(label = "${item.noteCount} Notes")
                }
            }
        }
    }
}

@Composable
private fun MetaInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    muted: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (muted) BoardBuddyColors.TextMuted else BoardBuddyColors.TextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            color = if (muted) BoardBuddyColors.TextMuted else BoardBuddyColors.TextSecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatChip(label: String) {
    Text(
        text = label,
        color = BoardBuddyColors.TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun EmptySubjectsState(
    onCreateSubject: () -> Unit,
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
                            imageVector = BoardBuddyIcons.Subjects,
                            contentDescription = null,
                            tint = BoardBuddyColors.BrandPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Add your first subject",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Organize your semester courses with color-coded cards. Once added, you can attach schedules, deadlines, notes, and study files to each subject.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onCreateSubject,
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
                    Text("Create Subject", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun NoMatchingSubjectsState(
    query: String,
    onClearFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No subjects match \"$query\"",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onClearFilter) {
                Text("Clear Filter")
            }
        }
    }
}
