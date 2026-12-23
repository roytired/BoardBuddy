package com.boardbuddy.ui.deadlines

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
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
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.animatePressScaleAsState
import com.boardbuddy.ui.theme.boardBuddyCardPressScale
import kotlinx.datetime.LocalDate

@Composable
internal fun BucketSectionHeader(
    bucket: DeadlineBucket,
    count: Int,
    modifier: Modifier = Modifier
) {
    val accent = when (bucket) {
        DeadlineBucket.OVERDUE -> BoardBuddyColors.Danger
        DeadlineBucket.DUE_TODAY -> BoardBuddyColors.BrandPrimary
        DeadlineBucket.UPCOMING -> BoardBuddyColors.TextSecondary
        DeadlineBucket.COMPLETED -> BoardBuddyColors.Success
    }
    Row(
        modifier = modifier.padding(top = 4.dp, bottom = 2.dp),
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
    val cardInteraction = remember { MutableInteractionSource() }
    val isCardHovered by cardInteraction.collectIsHoveredAsState()
    val isCardFocused by cardInteraction.collectIsFocusedAsState()
    val baseBorder = if (bucket == DeadlineBucket.OVERDUE) {
        BoardBuddyColors.Danger.copy(alpha = 0.35f)
    } else {
        BoardBuddyColors.BorderSubtle
    }
    val hoverBorder = if (bucket == DeadlineBucket.OVERDUE) {
        BoardBuddyColors.Danger.copy(alpha = 0.6f)
    } else {
        accentColor.copy(alpha = if (BoardBuddyColors.IsDark) 0.55f else 0.45f)
    }
    val cardBorderColor by animateColorAsState(
        targetValue = if (isCardHovered || isCardFocused) hoverBorder else baseBorder,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "assignmentCardBorder"
    )

    val checkboxInteraction = remember { MutableInteractionSource() }
    val checkboxScale by animatePressScaleAsState(
        interactionSource = checkboxInteraction,
        pressedScale = 0.92f
    )
    val checkboxBg by animateColorAsState(
        targetValue = if (isDone) BoardBuddyColors.Success else Color.Transparent,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "assignmentCheckBg"
    )
    val checkboxBorder by animateColorAsState(
        targetValue = if (isDone) BoardBuddyColors.Success else BoardBuddyColors.BorderStrong,
        animationSpec = BoardBuddyMotion.fastColorSpec(),
        label = "assignmentCheckBorder"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .boardBuddyCardPressScale(cardInteraction)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = BoardBuddyMotion.tintOnlyIndication(BoardBuddyColors.IsDark),
                onClick = onClick
            ),
        shape = RoundedCornerShape(10.dp),
        color = BoardBuddyColors.SurfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = cardBorderColor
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
                    .padding(start = 7.dp, end = 16.dp, top = 13.dp, bottom = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 1-click Done toggle button with 40.dp touch target preserving desktop visual alignment
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .graphicsLayer {
                            scaleX = checkboxScale
                            scaleY = checkboxScale
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = checkboxInteraction,
                            indication = BoardBuddyMotion.tintOnlyIndication(BoardBuddyColors.IsDark),
                            role = Role.Checkbox,
                            onClick = onToggleDone
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(checkboxBg)
                            .border(
                                width = 1.8.dp,
                                color = checkboxBorder,
                                shape = RoundedCornerShape(6.dp)
                            ),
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
                }

                Column(
                    modifier = Modifier.weight(1f).padding(end = 9.dp),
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
