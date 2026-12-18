package com.boardbuddy.ui.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Assignment
import com.boardbuddy.model.AssignmentEngine
import com.boardbuddy.model.AssignmentPriority
import com.boardbuddy.model.AssignmentStatus
import com.boardbuddy.model.DeadlineBucket
import com.boardbuddy.model.DeadlineTimeFilter
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.platform.PlatformUtil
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
    today: LocalDate = PlatformUtil.todayLocalDate(),
    currentMinute: Int = PlatformUtil.currentMinuteOfDay(),
    modifier: Modifier = Modifier
) {
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val subjectsById = remember(subjects) { subjects.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var timeFilter by remember { mutableStateOf(DeadlineTimeFilter.ALL) }
    var statusFilter by remember { mutableStateOf<AssignmentStatus?>(null) }
    var priorityFilter by remember { mutableStateOf<AssignmentPriority?>(null) }
    var subjectFilter by remember { mutableStateOf<String?>(null) }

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
        subjectFilter,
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
            subjectFilter = subjectFilter,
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
                            text = "Deadlines",
                            style = MaterialTheme.typography.headlineSmall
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
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val preselect = subjectFilter?.takeIf { it.isNotEmpty() }
                            onCreateAssignment(preselect)
                        },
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
                        Text("New Assignment", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }

                if (assignments.isNotEmpty()) {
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
                            text = "Deadlines",
                            style = MaterialTheme.typography.headlineMedium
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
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
                        onClick = {
                            val preselect = subjectFilter?.takeIf { it.isNotEmpty() }
                            onCreateAssignment(preselect)
                        },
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
                        Text("New Assignment", fontWeight = FontWeight.SemiBold)
                    }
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
                                selected = subjectFilter == null,
                                onClick = { subjectFilter = null },
                                label = { Text("All Subjects", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                                    selectedLabelColor = BoardBuddyColors.BrandPrimary
                                )
                            )
                            FilterChip(
                                selected = subjectFilter == AssignmentEngine.STANDALONE_FILTER_KEY,
                                onClick = {
                                    subjectFilter = if (subjectFilter == AssignmentEngine.STANDALONE_FILTER_KEY) {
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
                            subjects.forEach { subj ->
                                val selected = subjectFilter == subj.id
                                val swatch = SubjectColorPalette.parseHexColor(subj.colorHex)
                                FilterChip(
                                    selected = selected,
                                    onClick = { subjectFilter = if (selected) null else subj.id },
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
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        when {
            assignments.isEmpty() -> {
                EmptyDeadlinesState(
                    onCreateAssignment = { onCreateAssignment(null) },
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

@Composable
private fun BucketSectionHeader(
    bucket: DeadlineBucket,
    count: Int
) {
    val accent = when (bucket) {
        DeadlineBucket.OVERDUE -> BoardBuddyColors.Danger
        DeadlineBucket.DUE_TODAY -> BoardBuddyColors.BrandPrimary
        DeadlineBucket.UPCOMING -> BoardBuddyColors.TextSecondary
        DeadlineBucket.COMPLETED -> BoardBuddyColors.Success
    }
    Row(
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = "${bucket.label} ($count)",
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Reusable Blackboard Ultra assignment row card shared across Deadlines, Today, and Subject tabs.
 */
@Composable
fun AssignmentRowCard(
    assignment: Assignment,
    subject: Subject?,
    today: kotlinx.datetime.LocalDate,
    currentMinute: Int,
    onClick: () -> Unit,
    onToggleDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDone = assignment.status == AssignmentStatus.DONE
    val bucket = AssignmentEngine.classifyBucket(assignment, today, currentMinute)
    val accentColor = subject?.let { SubjectColorPalette.parseHexColor(it.colorHex) }
        ?: BoardBuddyColors.AttachmentTag

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (bucket == DeadlineBucket.OVERDUE) {
                BoardBuddyColors.Danger.copy(alpha = 0.35f)
            } else {
                BoardBuddyColors.BorderSubtle
            }
        ),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(if (isDone) BoardBuddyColors.BorderStrong else accentColor)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1-click Done toggle button
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isDone) BoardBuddyColors.Success else Color.Transparent
                        )
                        .border(
                            width = 1.8.dp,
                            color = if (isDone) BoardBuddyColors.Success else BoardBuddyColors.BorderStrong,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onToggleDone),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        Icon(
                            imageVector = BoardBuddyIcons.Check,
                            contentDescription = "Completed",
                            tint = BoardBuddyColors.OnSuccess,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = if (subject != null) accentColor else BoardBuddyColors.SurfaceMuted,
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

                        PriorityBadge(priority = assignment.priority)
                        StatusBadge(status = assignment.status)
                    }

                    Text(
                        text = assignment.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (isDone) BoardBuddyColors.TextMuted else BoardBuddyColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val dueColor = when (bucket) {
                        DeadlineBucket.OVERDUE -> BoardBuddyColors.Danger
                        DeadlineBucket.DUE_TODAY -> BoardBuddyColors.BrandPrimary
                        DeadlineBucket.UPCOMING -> BoardBuddyColors.TextSecondary
                        DeadlineBucket.COMPLETED -> BoardBuddyColors.Success
                    }
                    Text(
                        text = AssignmentEngine.relativeDueLabel(assignment, today, currentMinute),
                        color = dueColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Icon(
                    imageVector = BoardBuddyIcons.ChevronRight,
                    contentDescription = "Open assignment",
                    tint = BoardBuddyColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun PriorityBadge(priority: AssignmentPriority) {
    val (bg, fg) = when (priority) {
        AssignmentPriority.HIGH -> BoardBuddyColors.DangerSoft to BoardBuddyColors.Danger
        AssignmentPriority.MEDIUM -> BoardBuddyColors.WarningSoft to BoardBuddyColors.Warning
        AssignmentPriority.LOW -> BoardBuddyColors.SurfaceMuted to BoardBuddyColors.TextSecondary
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(5.dp)
    ) {
        Text(
            text = priority.label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun StatusBadge(status: AssignmentStatus) {
    val (bg, fg) = when (status) {
        AssignmentStatus.TODO -> BoardBuddyColors.SurfaceMuted to BoardBuddyColors.TextSecondary
        AssignmentStatus.IN_PROGRESS -> BoardBuddyColors.BrandPrimarySoft to BoardBuddyColors.BrandPrimary
        AssignmentStatus.DONE -> BoardBuddyColors.SuccessSoft to BoardBuddyColors.Success
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(5.dp)
    ) {
        Text(
            text = status.label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EmptyDeadlinesState(
    onCreateAssignment: () -> Unit,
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
                            imageVector = BoardBuddyIcons.Deadlines,
                            contentDescription = null,
                            tint = BoardBuddyColors.BrandPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text("No deadlines yet", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Add homework, exams, or personal tasks—linked to a subject or standalone—and stay ahead of every due date.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onCreateAssignment,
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
                    Text("Create Assignment", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
