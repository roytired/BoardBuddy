package com.boardbuddy.model

import kotlin.math.hypot

/**
 * Drawing tools available in the lightweight Whiteboard sketchpad.
 */
enum class WhiteboardTool {
    PEN,
    ERASER
}

/**
 * Brush thickness presets; the Eraser uses ~2.5x the pen width for comfortable erasing.
 */
enum class WhiteboardBrushSize(
    val label: String,
    val penWidthDp: Float,
    val eraserWidthDp: Float
) {
    SMALL("S", penWidthDp = 3f, eraserWidthDp = 7.5f),
    MEDIUM("M", penWidthDp = 6f, eraserWidthDp = 15f),
    LARGE("L", penWidthDp = 12f, eraserWidthDp = 30f);

    fun effectiveWidthDp(tool: WhiteboardTool): Float =
        if (tool == WhiteboardTool.ERASER) eraserWidthDp else penWidthDp
}

/**
 * Ink presets for Whiteboard strokes. [AUTO] adapts dynamically to Light/Dark mode contrast.
 */
enum class WhiteboardInk(
    val label: String,
    val argb: Long?
) {
    AUTO("Auto", null),
    COBALT("Blue", 0xFF3B82F6L),
    CRIMSON("Red", 0xFFEF4444L),
    EMERALD("Green", 0xFF10B981L),
    AMBER("Amber", 0xFFF59E0BL),
    VIOLET("Purple", 0xFF8B5CF6L)
}

/**
 * Pure-Kotlin density-independent (`dp`) canvas coordinate for a stroke vertex.
 */
data class StrokePoint(
    val x: Float,
    val y: Float
)

/**
 * An immutable committed or active Whiteboard stroke.
 */
data class WhiteboardStroke(
    val id: Long,
    val tool: WhiteboardTool,
    val ink: WhiteboardInk,
    val strokeWidthDp: Float,
    val points: List<StrokePoint>
)

/**
 * Hoisted session state for the Lightweight Whiteboard, kept in pure Kotlin so
 * `:shared:jvmTest` can verify history and gesture reductions without Skiko.
 */
data class WhiteboardState(
    val strokes: List<WhiteboardStroke> = emptyList(),
    val activeStroke: WhiteboardStroke? = null,
    val undoStack: List<List<WhiteboardStroke>> = emptyList(),
    val redoStack: List<List<WhiteboardStroke>> = emptyList(),
    val selectedTool: WhiteboardTool = WhiteboardTool.PEN,
    val selectedInk: WhiteboardInk = WhiteboardInk.AUTO,
    val selectedBrushSize: WhiteboardBrushSize = WhiteboardBrushSize.MEDIUM,
    val nextStrokeId: Long = 1L
) {
    val canUndo: Boolean
        get() = activeStroke == null && undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = activeStroke == null && redoStack.isNotEmpty()

    val canClear: Boolean
        get() = strokes.isNotEmpty() || activeStroke != null
}

/**
 * Pure reducer managing Whiteboard tools, stroke lifecycle, and bounded snapshot undo/redo/clear.
 */
object WhiteboardReducer {
    const val MAX_HISTORY = 100
    const val MIN_POINT_DISTANCE_DP = 1.5f
    const val MAX_POINTS_PER_STROKE = 4_000

    fun selectTool(state: WhiteboardState, tool: WhiteboardTool): WhiteboardState {
        val settled = if (state.activeStroke != null) commitStroke(state) else state
        return settled.copy(selectedTool = tool)
    }

    fun selectInk(state: WhiteboardState, ink: WhiteboardInk): WhiteboardState {
        val settled = if (state.activeStroke != null) commitStroke(state) else state
        return settled.copy(
            selectedInk = ink,
            selectedTool = WhiteboardTool.PEN
        )
    }

    fun selectBrushSize(state: WhiteboardState, size: WhiteboardBrushSize): WhiteboardState {
        val settled = if (state.activeStroke != null) commitStroke(state) else state
        return settled.copy(selectedBrushSize = size)
    }

    fun beginStroke(state: WhiteboardState, point: StrokePoint): WhiteboardState {
        val base = if (state.activeStroke != null) commitStroke(state) else state
        val stroke = WhiteboardStroke(
            id = base.nextStrokeId,
            tool = base.selectedTool,
            ink = base.selectedInk,
            strokeWidthDp = base.selectedBrushSize.effectiveWidthDp(base.selectedTool),
            points = listOf(point)
        )
        return base.copy(activeStroke = stroke)
    }

    fun appendPoint(state: WhiteboardState, point: StrokePoint): WhiteboardState {
        val active = state.activeStroke ?: return state
        if (active.points.size >= MAX_POINTS_PER_STROKE) return state
        val last = active.points.lastOrNull()
        if (last != null && hypot(point.x - last.x, point.y - last.y) < MIN_POINT_DISTANCE_DP) {
            return state
        }
        return state.copy(
            activeStroke = active.copy(points = active.points + point)
        )
    }

    fun commitStroke(state: WhiteboardState): WhiteboardState {
        val active = state.activeStroke ?: return state
        if (active.points.isEmpty() || (active.tool == WhiteboardTool.ERASER && state.strokes.isEmpty())) {
            return state.copy(activeStroke = null)
        }
        return state.copy(
            strokes = state.strokes + active,
            activeStroke = null,
            undoStack = pushSnapshot(state.undoStack, state.strokes),
            redoStack = emptyList(),
            nextStrokeId = state.nextStrokeId + 1L
        )
    }

    fun cancelActiveStroke(state: WhiteboardState): WhiteboardState {
        if (state.activeStroke == null) return state
        return state.copy(activeStroke = null)
    }

    fun undo(state: WhiteboardState): WhiteboardState {
        if (state.activeStroke != null || state.undoStack.isEmpty()) return state
        val previous = state.undoStack.last()
        return state.copy(
            strokes = previous,
            undoStack = state.undoStack.dropLast(1),
            redoStack = pushSnapshot(state.redoStack, state.strokes)
        )
    }

    fun redo(state: WhiteboardState): WhiteboardState {
        if (state.activeStroke != null || state.redoStack.isEmpty()) return state
        val next = state.redoStack.last()
        return state.copy(
            strokes = next,
            undoStack = pushSnapshot(state.undoStack, state.strokes),
            redoStack = state.redoStack.dropLast(1)
        )
    }

    fun clear(state: WhiteboardState): WhiteboardState {
        if (state.strokes.isEmpty()) {
            return if (state.activeStroke != null) state.copy(activeStroke = null) else state
        }
        return state.copy(
            strokes = emptyList(),
            activeStroke = null,
            undoStack = pushSnapshot(state.undoStack, state.strokes),
            redoStack = emptyList()
        )
    }

    private fun pushSnapshot(
        stack: List<List<WhiteboardStroke>>,
        snapshot: List<WhiteboardStroke>
    ): List<List<WhiteboardStroke>> {
        val next = stack + listOf(snapshot)
        return if (next.size > MAX_HISTORY) next.takeLast(MAX_HISTORY) else next
    }
}
