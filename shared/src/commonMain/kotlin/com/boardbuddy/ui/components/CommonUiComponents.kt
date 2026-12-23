package com.boardbuddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.Subject
import com.boardbuddy.model.SubjectColorPalette
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyMotion
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.animatePressScaleAsState
import kotlinx.datetime.LocalDate

@Composable
internal fun EmptyWorkspaceCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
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
                            imageVector = icon,
                            contentDescription = null,
                            tint = BoardBuddyColors.BrandPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = description, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(20.dp))
                BoardBuddyButton(
                    onClick = onAction,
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
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun SlideOverNotFoundState(
    message: String,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp)
    ) {
        BoardBuddyIconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Icon(
                imageVector = BoardBuddyIcons.Close,
                contentDescription = "Close panel",
                tint = BoardBuddyColors.TextSecondary
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(message, style = MaterialTheme.typography.bodyMedium)
            BoardBuddyOutlinedButton(onClick = onClose, shape = RoundedCornerShape(8.dp)) {
                Text("Close")
            }
        }
    }
}

@Composable
internal fun DetailKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = BoardBuddyColors.TextPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            BoardBuddyButton(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BoardBuddyColors.Danger,
                    contentColor = BoardBuddyColors.OnDanger
                )
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            BoardBuddyTextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun DismissibleStatusBanner(
    isError: Boolean,
    message: String,
    onDismiss: () -> Unit,
    fontSize: TextUnit = 13.sp,
    horizontalPadding: Dp = 14.dp,
    dismissFontSize: TextUnit = TextUnit.Unspecified
) {
    val bg = if (isError) BoardBuddyColors.DangerSoft else BoardBuddyColors.SuccessSoft
    val fg = if (isError) BoardBuddyColors.Danger else BoardBuddyColors.Success

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                color = fg,
                fontSize = fontSize,
                modifier = Modifier.weight(1f)
            )
            BoardBuddyTextButton(onClick = onDismiss) {
                Text("Dismiss", fontSize = dismissFontSize)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SubjectColorSwatchPicker(
    label: String,
    selectedHex: String,
    onSelectHex: (String) -> Unit,
    swatchSize: Dp = 34.dp,
    checkIconSize: Dp = 16.dp
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SubjectColorPalette.swatches.forEach { swatch ->
                val swatchColor = SubjectColorPalette.parseHexColor(swatch.hex)
                val selected = selectedHex.equals(swatch.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(swatchSize)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .then(
                            if (selected) {
                                Modifier.border(3.dp, BoardBuddyColors.TextPrimary, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectHex(swatch.hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = BoardBuddyIcons.Check,
                            contentDescription = swatch.name,
                            tint = Color.White,
                            modifier = Modifier.size(checkIconSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BoardBuddyFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    selectedContainerColor: Color = BoardBuddyColors.BrandPrimarySoft,
    selectedLabelColor: Color = BoardBuddyColors.BrandPrimary,
    selectedLeadingIconColor: Color = selectedLabelColor,
    hoverBorderAccent: Color = selectedLabelColor
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHighlighted = isHovered || isFocused || isPressed
    val isDark = BoardBuddyColors.IsDark
    val animSpec = BoardBuddyMotion.fastColorSpec<Color>()
    val scale by animatePressScaleAsState(
        interactionSource = interactionSource,
        pressedScale = BoardBuddyMotion.BUTTON_PRESSED_SCALE
    )

    val unselectedContainerColor by animateColorAsState(
        targetValue = when {
            isPressed -> BoardBuddyColors.BorderSubtle.copy(alpha = if (isDark) 0.35f else 0.45f)
                .compositeOver(BoardBuddyColors.SurfaceCard)
            isHighlighted -> BoardBuddyColors.SurfaceCard
            else -> Color.Transparent
        },
        animationSpec = animSpec,
        label = "chipContainerColor"
    )
    val animatedSelectedContainerColor by animateColorAsState(
        targetValue = if (isPressed) {
            (if (isDark) Color.White else Color.Black).copy(alpha = if (isDark) 0.08f else 0.06f)
                .compositeOver(selectedContainerColor)
        } else {
            selectedContainerColor
        },
        animationSpec = animSpec,
        label = "chipSelectedContainerColor"
    )
    val unselectedLabelColor by animateColorAsState(
        targetValue = if (isHighlighted) BoardBuddyColors.TextPrimary else BoardBuddyColors.TextSecondary,
        animationSpec = animSpec,
        label = "chipLabelColor"
    )
    val unselectedBorderColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            hoverBorderAccent.copy(alpha = if (isDark) 0.65f else 0.50f)
        } else {
            BoardBuddyColors.BorderSubtle
        },
        animationSpec = animSpec,
        label = "chipBorderColor"
    )
    val selectedBorderColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            hoverBorderAccent.copy(alpha = if (isDark) 0.65f else 0.45f)
        } else {
            Color.Transparent
        },
        animationSpec = animSpec,
        label = "chipSelectedBorderColor"
    )

    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        leadingIcon = leadingIcon,
        interactionSource = interactionSource,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = unselectedContainerColor,
            labelColor = unselectedLabelColor,
            iconColor = unselectedLabelColor,
            selectedContainerColor = animatedSelectedContainerColor,
            selectedLabelColor = selectedLabelColor,
            selectedLeadingIconColor = selectedLeadingIconColor
        ),
        elevation = FilterChipDefaults.filterChipElevation(
            elevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = unselectedBorderColor,
            selectedBorderColor = selectedBorderColor,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp
        )
    )
}

@Composable
internal fun SubjectChipSelector(
    subjects: List<Subject>,
    selectedSubjectId: String?,
    onSelectSubject: (Subject) -> Unit,
    nullOptionLabel: String? = null,
    onSelectNull: (() -> Unit)? = null,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    dotSize: Dp = 8.dp
) {
    if (nullOptionLabel != null && onSelectNull != null) {
        BoardBuddyFilterChip(
            selected = selectedSubjectId == null,
            onClick = onSelectNull,
            label = { Text(nullOptionLabel, fontSize = labelFontSize, maxLines = 1) }
        )
    }
    subjects.forEach { subject ->
        val selected = selectedSubjectId == subject.id
        val swatch = SubjectColorPalette.parseHexColor(subject.colorHex)
        BoardBuddyFilterChip(
            selected = selected,
            onClick = { onSelectSubject(subject) },
            leadingIcon = {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(swatch)
                )
            },
            label = { Text(subject.code, fontSize = labelFontSize, maxLines = 1) },
            selectedContainerColor = swatch.copy(alpha = 0.14f),
            selectedLabelColor = BoardBuddyColors.TextPrimary,
            hoverBorderAccent = swatch
        )
    }
}

internal inline fun <reified E : Enum<E>> enumOrdinalSaver(default: E): Saver<E, Int> = Saver(
    save = { it.ordinal },
    restore = { ord -> enumValues<E>().getOrElse(ord) { default } }
)

internal inline fun <reified E : Enum<E>> nullableEnumOrdinalSaver(): Saver<E?, Int> = Saver(
    save = { it?.ordinal ?: -1 },
    restore = { ord -> if (ord < 0) null else enumValues<E>().getOrNull(ord) }
)

internal fun localDateSaver(fallback: LocalDate): Saver<LocalDate, String> = Saver(
    save = { it.toString() },
    restore = { raw -> runCatching { LocalDate.parse(raw) }.getOrDefault(fallback) }
)

internal fun formatReminderOffsetsShort(offsets: List<Int>): String {
    if (offsets.isEmpty()) return "none"
    return offsets.joinToString(" + ") { mins ->
        when {
            mins == 0 -> "due"
            mins % 1440 == 0 -> "${mins / 1440}d"
            mins % 60 == 0 -> "${mins / 60}h"
            else -> "${mins}m"
        }
    }
}

internal fun formatReminderOffsetBefore(mins: Int): String = when {
    mins == 0 -> "At due time"
    mins % 1440 == 0 -> "${mins / 1440}d before"
    mins % 60 == 0 -> "${mins / 60}h before"
    else -> "${mins}m before"
}

@Composable
internal fun SlideOverFormScaffold(
    accentColor: Color,
    title: String,
    subtitle: String,
    showBackButton: Boolean,
    onClose: () -> Unit,
    saveLabel: String,
    saveEnabled: Boolean,
    onSave: () -> Unit,
    backContentDescription: String = "Back",
    closeContentDescription: String = "Close",
    footerLeadingContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val hPad = if (isCompact) 16.dp else 24.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(accentColor)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = if (isCompact) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (showBackButton) {
                    BoardBuddyIconButton(onClick = onClose) {
                        Icon(
                            imageVector = BoardBuddyIcons.ArrowBack,
                            contentDescription = backContentDescription
                        )
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            BoardBuddyIconButton(onClick = onClose) {
                Icon(
                    imageVector = BoardBuddyIcons.Close,
                    contentDescription = closeContentDescription
                )
            }
        }

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(hPad),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )

        HorizontalDivider(color = BoardBuddyColors.BorderSubtle)

        val actionButtons: @Composable () -> Unit = {
            BoardBuddyTextButton(onClick = onClose) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(10.dp))
            BoardBuddyButton(
                enabled = saveEnabled,
                onClick = onSave,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BoardBuddyColors.BrandPrimary,
                    contentColor = BoardBuddyColors.OnBrandPrimary
                )
            ) {
                Text(
                    text = saveLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = if (footerLeadingContent != null) Arrangement.SpaceBetween else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (footerLeadingContent != null) {
                footerLeadingContent()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    actionButtons()
                }
            } else {
                actionButtons()
            }
        }
    }
}
