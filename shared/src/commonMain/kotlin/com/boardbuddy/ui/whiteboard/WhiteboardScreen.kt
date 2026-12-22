package com.boardbuddy.ui.whiteboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardbuddy.model.StrokePoint
import com.boardbuddy.model.WhiteboardBrushSize
import com.boardbuddy.model.WhiteboardInk
import com.boardbuddy.model.WhiteboardState
import com.boardbuddy.model.WhiteboardStroke
import com.boardbuddy.model.WhiteboardTool
import com.boardbuddy.ui.icons.BoardBuddyIcons
import com.boardbuddy.ui.theme.BoardBuddyColors
import com.boardbuddy.ui.theme.BoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalBoardBuddyWindowSize
import com.boardbuddy.ui.theme.LocalPlatformCapabilities

/**
 * Lightweight session Whiteboard (Sketchpad) with freehand Pen, offscreen-composited Eraser,
 * Auto-contrast + 5 marker inks, S/M/L brush sizes, Undo/Redo, and undoable Clear.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WhiteboardScreen(
    state: WhiteboardState,
    onSelectTool: (WhiteboardTool) -> Unit,
    onSelectInk: (WhiteboardInk) -> Unit,
    onSelectBrushSize: (WhiteboardBrushSize) -> Unit,
    onBeginStroke: (StrokePoint) -> Unit,
    onAppendPoint: (StrokePoint) -> Unit,
    onCommitStroke: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    isOverlayOpen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val capabilities = LocalPlatformCapabilities.current
    val isCompact = LocalBoardBuddyWindowSize.current == BoardBuddyWindowSize.COMPACT
    val currentOnBeginStroke by rememberUpdatedState(onBeginStroke)
    val currentOnAppendPoint by rememberUpdatedState(onAppendPoint)
    val currentOnCommitStroke by rememberUpdatedState(onCommitStroke)
    val density = LocalDensity.current.density
    val currentDensity by rememberUpdatedState(density)
    val pathCache = remember(density) { WhiteboardPathCache() }

    // Ensure any active gesture never lingers non-null across tab switches or teardown
    DisposableEffect(Unit) {
        onDispose {
            currentOnCommitStroke()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBuddyColors.WorkspaceBg)
            .padding(
                horizontal = if (isCompact) 14.dp else 24.dp,
                vertical = if (isCompact) 12.dp else 20.dp
            ),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Whiteboard",
                    style = if (isCompact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Quick scratchpad for formulas, diagrams, and study ideas (kept for this session).",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (capabilities.supportsKeyboardShortcuts) {
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BoardBuddyColors.SurfaceCard,
                    border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle)
                ) {
                    Text(
                        text = "Ctrl+Z Undo  •  Ctrl+Y Redo",
                        color = BoardBuddyColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Toolbar Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = BoardBuddyColors.SurfaceCard,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                // Tool Selector: Pen / Eraser
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.selectedTool == WhiteboardTool.PEN,
                        onClick = { onSelectTool(WhiteboardTool.PEN) },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Pen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Pen") },
                        modifier = Modifier.heightIn(min = 40.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary,
                            selectedLeadingIconColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                    FilterChip(
                        selected = state.selectedTool == WhiteboardTool.ERASER,
                        onClick = { onSelectTool(WhiteboardTool.ERASER) },
                        leadingIcon = {
                            Icon(
                                imageVector = BoardBuddyIcons.Eraser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Eraser") },
                        modifier = Modifier.heightIn(min = 40.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BoardBuddyColors.BrandPrimarySoft,
                            selectedLabelColor = BoardBuddyColors.BrandPrimary,
                            selectedLeadingIconColor = BoardBuddyColors.BrandPrimary
                        )
                    )
                }

                if (!isCompact) {
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        color = BoardBuddyColors.BorderSubtle
                    )
                }

                // Ink Swatches: Auto-contrast + 5 markers
                val inksDimmed = state.selectedTool == WhiteboardTool.ERASER
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.alpha(if (inksDimmed) 0.55f else 1f)
                ) {
                    WhiteboardInk.entries.forEach { ink ->
                        val isSelected = state.selectedTool == WhiteboardTool.PEN && state.selectedInk == ink
                        InkSwatchButton(
                            ink = ink,
                            selected = isSelected,
                            defaultInkColor = BoardBuddyColors.WhiteboardDefaultInk,
                            onClick = { onSelectInk(ink) }
                        )
                    }
                }

                if (!isCompact) {
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        color = BoardBuddyColors.BorderSubtle
                    )
                }

                // Brush Size Selector (S / M / L)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WhiteboardBrushSize.entries.forEach { brushSize ->
                        val selected = state.selectedBrushSize == brushSize
                        val dotSizeDp = when (brushSize) {
                            WhiteboardBrushSize.SMALL -> 5.dp
                            WhiteboardBrushSize.MEDIUM -> 8.dp
                            WhiteboardBrushSize.LARGE -> 12.dp
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onSelectBrushSize(brushSize) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) BoardBuddyColors.BrandPrimarySoft else BoardBuddyColors.SurfaceMuted,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(dotSizeDp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) BoardBuddyColors.BrandPrimary
                                            else BoardBuddyColors.TextSecondary
                                        )
                                )
                                Text(
                                    text = brushSize.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                if (!isCompact) {
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        color = BoardBuddyColors.BorderSubtle
                    )
                }

                // History & Clear Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                        tooltip = {
                            PlainTooltip {
                                Text(
                                    text = if (capabilities.supportsKeyboardShortcuts) "Undo (Ctrl+Z)" else "Undo",
                                    color = MaterialTheme.colorScheme.inverseOnSurface
                                )
                            }
                        },
                        state = rememberTooltipState()
                    ) {
                        IconButton(
                            onClick = onUndo,
                            enabled = state.canUndo,
                            modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp),
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = BoardBuddyColors.TextPrimary,
                                disabledContentColor = BoardBuddyColors.TextMuted.copy(alpha = 0.45f)
                            )
                        ) {
                            Icon(
                                imageVector = BoardBuddyIcons.Undo,
                                contentDescription = "Undo",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
                        tooltip = {
                            PlainTooltip {
                                Text(
                                    text = if (capabilities.supportsKeyboardShortcuts) "Redo (Ctrl+Y)" else "Redo",
                                    color = MaterialTheme.colorScheme.inverseOnSurface
                                )
                            }
                        },
                        state = rememberTooltipState()
                    ) {
                        IconButton(
                            onClick = onRedo,
                            enabled = state.canRedo,
                            modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 40.dp),
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = BoardBuddyColors.TextPrimary,
                                disabledContentColor = BoardBuddyColors.TextMuted.copy(alpha = 0.45f)
                            )
                        ) {
                            Icon(
                                imageVector = BoardBuddyIcons.Redo,
                                contentDescription = "Redo",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onClear,
                        enabled = state.canClear,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = BoardBuddyIcons.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear")
                    }
                }
            }
        }

        // Drawing Canvas Surface
        val defaultInkColor = BoardBuddyColors.WhiteboardDefaultInk
        val canvasBgColor = BoardBuddyColors.WhiteboardCanvasBg
        val gridDotColor = BoardBuddyColors.WhiteboardGridDot

        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = canvasBgColor,
            border = BorderStroke(1.dp, BoardBuddyColors.BorderSubtle),
            shadowElevation = 1.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                // Layer 1: Theme-aware dot-grid background (untouched by BlendMode.Clear eraser)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                ) {
                    val spacingPx = 24.dp.toPx()
                    val dotRadius = 1.2.dp.toPx()
                    if (spacingPx > 0f) {
                        var y = spacingPx / 2f
                        while (y < size.height) {
                            var x = spacingPx / 2f
                            while (x < size.width) {
                                drawCircle(
                                    color = gridDotColor,
                                    radius = dotRadius,
                                    center = Offset(x, y)
                                )
                                x += spacingPx
                            }
                            y += spacingPx
                        }
                    }
                }

                // Layer 2: Offscreen-composited ink & BlendMode.Clear eraser layer
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .pointerInput(isOverlayOpen) {
                            if (isOverlayOpen) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) {
                                    return@awaitEachGesture
                                }
                                val primaryId = down.id
                                down.consume()
                                val scale = currentDensity.coerceAtLeast(0.5f)
                                currentOnBeginStroke(StrokePoint(down.position.x / scale, down.position.y / scale))
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (down.type == PointerType.Mouse && !event.buttons.isPrimaryPressed) {
                                            break
                                        }
                                        event.changes.forEach { if (it.id != primaryId) it.consume() }
                                        val change = event.changes.firstOrNull { it.id == primaryId }
                                            ?: break
                                        if (change.pressed) {
                                            val moveScale = currentDensity.coerceAtLeast(0.5f)
                                            currentOnAppendPoint(
                                                StrokePoint(change.position.x / moveScale, change.position.y / moveScale)
                                            )
                                            change.consume()
                                        } else {
                                            change.consume()
                                            break
                                        }
                                    }
                                } finally {
                                    currentOnCommitStroke()
                                }
                            }
                        }
                ) {
                    pathCache.pruneIfNeeded(state.strokes)
                    state.strokes.forEach { stroke ->
                        val cachedPath = if (stroke.points.size >= 2) {
                            pathCache.getOrBuild(stroke, this.density)
                        } else {
                            null
                        }
                        drawWhiteboardStroke(stroke, defaultInkColor, this.density, cachedPath)
                    }
                    state.activeStroke?.let { stroke ->
                        drawWhiteboardStroke(stroke, defaultInkColor, this.density, cachedPath = null)
                    }
                }

                if (state.strokes.isEmpty() && state.activeStroke == null) {
                    Text(
                        text = if (capabilities.supportsKeyboardShortcuts) {
                            "Click or drag anywhere to sketch"
                        } else {
                            "Draw anywhere to sketch"
                        },
                        color = BoardBuddyColors.TextMuted.copy(alpha = 0.6f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InkSwatchButton(
    ink: WhiteboardInk,
    selected: Boolean,
    defaultInkColor: Color,
    onClick: () -> Unit
) {
    val swatchColor = ink.argb?.let { Color(it) } ?: defaultInkColor
    val label = if (ink == WhiteboardInk.AUTO) "Auto-contrast ink" else "${ink.label} marker"

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = {
            PlainTooltip {
                Text(label, color = MaterialTheme.colorScheme.inverseOnSurface)
            }
        },
        state = rememberTooltipState()
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .semantics { contentDescription = label }
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 2.2.dp else 1.dp,
                        color = if (selected) BoardBuddyColors.BrandPrimary else BoardBuddyColors.BorderStrong,
                        shape = CircleShape
                    )
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(swatchColor),
                contentAlignment = Alignment.Center
            ) {
                if (ink == WhiteboardInk.AUTO) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(BoardBuddyColors.WhiteboardCanvasBg)
                    )
                }
            }
        }
    }
}

private class WhiteboardPathCache {
    private val pathsById = HashMap<Long, Path>()
    private var lastStrokesRef: List<WhiteboardStroke>? = null

    fun pruneIfNeeded(strokes: List<WhiteboardStroke>) {
        if (strokes === lastStrokesRef) return
        lastStrokesRef = strokes
        if (strokes.isEmpty()) {
            pathsById.clear()
            return
        }
        val activeIds = HashSet<Long>(strokes.size)
        for (stroke in strokes) {
            activeIds.add(stroke.id)
        }
        val iterator = pathsById.keys.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() !in activeIds) {
                iterator.remove()
            }
        }
    }

    fun getOrBuild(stroke: WhiteboardStroke, density: Float): Path {
        return pathsById.getOrPut(stroke.id) {
            buildWhiteboardStrokePath(stroke.points, density)
        }
    }
}

private fun buildWhiteboardStrokePath(points: List<StrokePoint>, density: Float): Path {
    return Path().apply {
        val first = points[0]
        moveTo(first.x * density, first.y * density)
        for (i in 1 until points.size - 1) {
            val prev = points[i]
            val next = points[i + 1]
            val midX = ((prev.x + next.x) / 2f) * density
            val midY = ((prev.y + next.y) / 2f) * density
            quadraticTo(prev.x * density, prev.y * density, midX, midY)
        }
        val last = points.last()
        lineTo(last.x * density, last.y * density)
    }
}

private fun DrawScope.drawWhiteboardStroke(
    stroke: WhiteboardStroke,
    defaultInkColor: Color,
    density: Float,
    cachedPath: Path?
) {
    if (stroke.points.isEmpty()) return
    val widthPx = stroke.strokeWidthDp.dp.toPx()
    val isEraser = stroke.tool == WhiteboardTool.ERASER
    val strokeColor = if (isEraser) {
        Color.Transparent
    } else {
        stroke.ink.argb?.let { Color(it) } ?: defaultInkColor
    }
    val blendMode = if (isEraser) BlendMode.Clear else BlendMode.SrcOver

    if (stroke.points.size == 1) {
        val pt = stroke.points[0]
        drawCircle(
            color = strokeColor,
            radius = widthPx / 2f,
            center = Offset(pt.x * density, pt.y * density),
            blendMode = blendMode
        )
        return
    }

    val path = cachedPath ?: buildWhiteboardStrokePath(stroke.points, density)

    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(
            width = widthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        ),
        blendMode = blendMode
    )
}
