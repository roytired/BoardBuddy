package com.boardbuddy.ui.deadlines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import kotlinx.datetime.LocalDate

@Composable
internal fun BucketSectionHeader(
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
    today: LocalDate,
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
internal fun EmptyDeadlinesState(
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
