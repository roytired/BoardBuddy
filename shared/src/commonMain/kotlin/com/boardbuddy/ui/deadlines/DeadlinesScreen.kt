package com.boardbuddy.ui.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.DeadlineBucket
import com.boardbuddy.model.DeadlineTimeFilter
import com.boardbuddy.model.Subject
import com.boardbuddy.model.resolveValidSubjectFilter
import com.boardbuddy.platform.PlatformUtil
import com.boardbuddy.ui.components.EmptyWorkspaceCard
import com.boardbuddy.ui.components.SubjectChipSelector
import com.boardbuddy.ui.components.enumOrdinalSaver
import com.boardbuddy.ui.components.nullableEnumOrdinalSaver
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import kotlinx.datetime.LocalDate

/**
 * Unified Deadlines & Assignments workspace with multi-facet filtering and urgency grouping.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeadlinesScreen(
    assignments: List<Assignment>,
    subjects: List<Subject>,
    onOpenAssignment: (String) -> Unit,
    onCreateAssignment: (preselectedSubjectId: String?) -> Unit,
    onToggleDone: (Assignment) -> Unit,
    subjectsLoaded: Boolean = true,
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    modifier: Modifier = Modifier
) {
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var timeFilter by rememberSaveable(stateSaver = enumOrdinalSaver(DeadlineTimeFilter.ALL)) {
        mutableStateOf(DeadlineTimeFilter.ALL)
    }
    var statusFilter by rememberSaveable(stateSaver = nullableEnumOrdinalSaver()) {
        mutableStateOf<AssignmentStatus?>(null)
    }
    var priorityFilter by rememberSaveable(stateSaver = nullableEnumOrdinalSaver()) {
        mutableStateOf<AssignmentPriority?>(null)
    }
    var subjectFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val effectiveSubjectFilter = remember(subjectFilter, subjects, subjectsLoaded) {
        if (subjectsLoaded) {
            resolveValidSubjectFilter(
                selectedSubjectId = subjectFilter,
                subjects = subjects,
                preserveValue = AssignmentEngine.STANDALONE_FILTER_KEY
            )
        } else {
            subjectFilter
        }
    }
    LaunchedEffect(subjectsLoaded, subjectFilter, effectiveSubjectFilter) {
        if (subjectsLoaded && subjectFilter != effectiveSubjectFilter) {
            subjectFilter = effectiveSubjectFilter
        }
    }

    val openCount = remember(assignments) {
        assignments.count { it.status != AssignmentStatus.DONE }
    }
    val overdueCount = remember(assignments, today, currentMinute) {
        assignments.count {
            AssignmentEngine.classifyBucket(it, today, currentMinute) == DeadlineBucket.OVERDUE
        }
    }

    val filtered = remember(
        assignments,
        subjectsById,
        today,
        currentMinute,
        effectiveSubjectFilter,
        statusFilter,
        priorityFilter,
        timeFilter,
        searchQuery
    ) {
        AssignmentEngine.filterAndSort(
            assignments = assignments,
            subjectsById = subjectsById,
            today = today,
            currentMinute = currentMinute,
            subjectFilter = effectiveSubjectFilter,
            statusFilter = statusFilter,
            priorityFilter = priorityFilter,
            timeFilter = timeFilter,
            searchQuery = searchQuery
        )
    }

    val grouped = remember(filtered, today, currentMinute) {
        filtered.groupBy { AssignmentEngine.classifyBucket(it, today, currentMinute) }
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
        val titleWithBadges: @Composable () -> Unit = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp)
            ) {
                Text(
                    text = "Deadlines",
                    style = if (isCompact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium
                )
                Surface(
                    color = BoardBuddyColors.BrandPrimarySoft,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "$openCount Open",
                        color = BoardBuddyColors.BrandPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = if (isCompact) 9.dp else 10.dp, vertical = 3.dp)
                    )
                }
                if (overdueCount > 0) {
                    Surface(
                        color = BoardBuddyColors.DangerSoft,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "$overdueCount Overdue",
                            color = BoardBuddyColors.Danger,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = if (isCompact) 9.dp else 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
        val filterField: @Composable (Modifier) -> Unit = { fieldModifier ->
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter deadlines...", fontSize = 13.sp) },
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
            Button(
                onClick = {
                    val preselect = effectiveSubjectFilter?.takeIf { it.isNotEmpty() }
                    onCreateAssignment(preselect)
                },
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
                Text("New Assignment", fontWeight = FontWeight.SemiBold, maxLines = 1)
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
                    titleWithBadges()
                    primaryAction()
                }

                if (assignments.isNotEmpty()) {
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
                    titleWithBadges()
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Track assignments, due dates, priority levels, and completion progress offline.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (assignments.isNotEmpty()) {
                        filterField(Modifier.widthIn(min = 230.dp, max = 290.dp))
                    }
                    primaryAction()
                }
            }
        }

        if (assignments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BoardBuddyColors.SurfaceCard,
                border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DeadlineTimeFilter.entries.forEach { tf ->
                            FilterChip(
                                selected = timeFilter == tf,
                                onClick = { timeFilter = tf },
                                label = { Text(tf.label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        AssignmentStatus.entries.forEach { st ->
                            val selected = statusFilter == st
                            FilterChip(
                                selected = selected,
                                onClick = { statusFilter = if (selected) null else st },
                                label = { Text(st.label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        AssignmentPriority.entries.forEach { pri ->
                            val selected = priorityFilter == pri
                            FilterChip(
                                selected = selected,
                                onClick = { priorityFilter = if (selected) null else pri },
                                label = { Text("${pri.label} Priority", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                        }
                    }

                    if (subjects.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = effectiveSubjectFilter == null,
                                onClick = { subjectFilter = null },
                                label = { Text("All Subjects", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                            FilterChip(
                                selected = effectiveSubjectFilter == AssignmentEngine.STANDALONE_FILTER_KEY,
                                onClick = {
                                    subjectFilter = if (effectiveSubjectFilter == AssignmentEngine.STANDALONE_FILTER_KEY) {
                                        null
                                    } else {
                                        AssignmentEngine.STANDALONE_FILTER_KEY
                                    }
                                },
                                label = { Text("Standalone", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                            SubjectChipSelector(
                                subjects = subjects,
                                selectedSubjectId = effectiveSubjectFilter,
                                onSelectSubject = { subj ->
                                    subjectFilter = if (effectiveSubjectFilter == subj.id) null else subj.id
                                },
                                labelFontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        when {
            assignments.isEmpty() -> {
                EmptyWorkspaceCard(
                    icon = BoardBuddyIcons.Deadlines,
                    title = "No deadlines yet",
                    description = "Add homework, exams, or personal tasks—linked to a subject or standalone—and stay ahead of every due date.",
                    actionLabel = "Create Assignment",
                    onAction = { onCreateAssignment(null) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            filtered.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No matching deadlines", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                searchQuery = ""
                                timeFilter = DeadlineTimeFilter.ALL
                                statusFilter = null
                                priorityFilter = null
                                subjectFilter = null
                            }
                        ) {
                            Text("Clear Filters")
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    val orderedBuckets = listOf(
                        DeadlineBucket.OVERDUE,
                        DeadlineBucket.DUE_TODAY,
                        DeadlineBucket.UPCOMING,
                        DeadlineBucket.COMPLETED
                    )
                    orderedBuckets.forEach { bucket ->
                        val bucketItems = grouped[bucket].orEmpty()
                        if (bucketItems.isNotEmpty()) {
                            item(key = "header_${bucket.name}") {
                                BucketSectionHeader(
                                    bucket = bucket,
                                    count = bucketItems.size
                                )
                            }
                            items(
                                items = bucketItems,
                                key = { it.id }
                            ) { assignment ->
                                val subject = assignment.subjectId?.let { subjectsById[it] }
                                AssignmentRowCard(
                                    assignment = assignment,
                                    subject = subject,
                                    today = today,
                                    currentMinute = currentMinute,
                                    onClick = { onOpenAssignment(assignment.id) },
                                    onToggleDone = { onToggleDone(assignment) }
                                )
                            }
                            item(key = "spacer_${bucket.name}") {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
