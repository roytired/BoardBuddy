package com.boardbuddy.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class WhiteboardReducerTest {

    @Test
    fun singleClickDotAndDragStrokeCommitCleanly() {
        var state = WhiteboardState()
        assertFalse(state.canUndo)
        assertFalse(state.canRedo)
        assertFalse(state.canClear)

        // Single-click dot (1 point)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(10f, 20f))
        assertTrue(state.canClear)
        assertFalse(state.canUndo) // blocked while activeStroke is in progress
        state = WhiteboardReducer.commitStroke(state)

        assertEquals(1, state.strokes.size)
        assertEquals(listOf(StrokePoint(10f, 20f)), state.strokes[0].points)
        assertNull(state.activeStroke)
        assertTrue(state.canUndo)

        // Multi-point drag stroke with jitter filtering (< 1.5dp skipped)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(100f, 100f))
        state = WhiteboardReducer.appendPoint(state, StrokePoint(100.8f, 100.8f))
        state = WhiteboardReducer.appendPoint(state, StrokePoint(110f, 120f))
        state = WhiteboardReducer.commitStroke(state)

        assertEquals(2, state.strokes.size)
        assertEquals(2, state.strokes[1].points.size)
        assertEquals(StrokePoint(110f, 120f), state.strokes[1].points[1])
    }

    @Test
    fun eraserWidthMultiplierAndInkAutoSwitchToPen() {
        WhiteboardBrushSize.entries.forEach { size ->
            assertEquals(size.penWidthDp * 2.5f, size.eraserWidthDp)
        }

        var state = WhiteboardState()
        state = WhiteboardReducer.selectTool(state, WhiteboardTool.ERASER)
        state = WhiteboardReducer.selectBrushSize(state, WhiteboardBrushSize.LARGE)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(5f, 5f))
        assertEquals(WhiteboardTool.ERASER, state.activeStroke?.tool)
        assertEquals(WhiteboardBrushSize.LARGE.eraserWidthDp, state.activeStroke?.strokeWidthDp)
        state = WhiteboardReducer.commitStroke(state)

        // Selecting an ink color automatically switches back to Pen
        state = WhiteboardReducer.selectInk(state, WhiteboardInk.CRIMSON)
        assertEquals(WhiteboardTool.PEN, state.selectedTool)
        assertEquals(WhiteboardInk.CRIMSON, state.selectedInk)
    }

    @Test
    fun undoRedoAndNewStrokeClearsRedoStack() {
        var state = WhiteboardState()
        state = WhiteboardReducer.beginStroke(state, StrokePoint(1f, 1f))
        state = WhiteboardReducer.commitStroke(state)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(2f, 2f))
        state = WhiteboardReducer.commitStroke(state)
        assertEquals(2, state.strokes.size)

        // Undo 1 -> Redo -> Undo 2
        state = WhiteboardReducer.undo(state)
        assertEquals(1, state.strokes.size)
        assertTrue(state.canRedo)

        state = WhiteboardReducer.redo(state)
        assertEquals(2, state.strokes.size)
        assertFalse(state.canRedo)

        state = WhiteboardReducer.undo(state)
        assertEquals(1, state.strokes.size)
        assertTrue(state.canRedo)

        // Committing a new stroke invalidates redo history
        state = WhiteboardReducer.beginStroke(state, StrokePoint(3f, 3f))
        state = WhiteboardReducer.commitStroke(state)
        assertEquals(2, state.strokes.size)
        assertFalse(state.canRedo)
        assertEquals(StrokePoint(3f, 3f), state.strokes[1].points[0])
    }

    @Test
    fun clearIsUndoableAndEmptyClearIsNoOp() {
        val empty = WhiteboardState()
        assertSame(empty, WhiteboardReducer.clear(empty))

        var state = WhiteboardState()
        state = WhiteboardReducer.beginStroke(state, StrokePoint(12f, 34f))
        state = WhiteboardReducer.commitStroke(state)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(56f, 78f))
        state = WhiteboardReducer.commitStroke(state)

        state = WhiteboardReducer.clear(state)
        assertTrue(state.strokes.isEmpty())
        assertTrue(state.canUndo)
        assertFalse(state.canClear)

        state = WhiteboardReducer.undo(state)
        assertEquals(2, state.strokes.size)
        assertTrue(state.canRedo)

        state = WhiteboardReducer.redo(state)
        assertTrue(state.strokes.isEmpty())
    }

    @Test
    fun cancelAndHistoryCapAreHandledCleanly() {
        var state = WhiteboardState()
        state = WhiteboardReducer.beginStroke(state, StrokePoint(10f, 10f))
        state = WhiteboardReducer.cancelActiveStroke(state)
        assertNull(state.activeStroke)
        assertTrue(state.strokes.isEmpty())

        repeat(WhiteboardReducer.MAX_HISTORY + 15) { idx ->
            state = WhiteboardReducer.beginStroke(state, StrokePoint(idx.toFloat(), 0f))
            state = WhiteboardReducer.commitStroke(state)
        }
        assertEquals(WhiteboardReducer.MAX_HISTORY + 15, state.strokes.size)
        assertEquals(WhiteboardReducer.MAX_HISTORY, state.undoStack.size)
    }

    @Test
    fun eraserOnEmptyBoardIsDiscardedWhileEraserOnNonEmptyBoardCommits() {
        var state = WhiteboardState()
        state = WhiteboardReducer.selectTool(state, WhiteboardTool.ERASER)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(20f, 20f))
        state = WhiteboardReducer.appendPoint(state, StrokePoint(30f, 30f))
        state = WhiteboardReducer.commitStroke(state)

        assertTrue(state.strokes.isEmpty())
        assertNull(state.activeStroke)
        assertFalse(state.canUndo)
        assertFalse(state.canClear)

        // Draw a pen stroke first, then erase -> eraser stroke commits normally
        state = WhiteboardReducer.selectTool(state, WhiteboardTool.PEN)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(10f, 10f))
        state = WhiteboardReducer.commitStroke(state)
        assertEquals(1, state.strokes.size)

        state = WhiteboardReducer.selectTool(state, WhiteboardTool.ERASER)
        state = WhiteboardReducer.beginStroke(state, StrokePoint(10f, 10f))
        state = WhiteboardReducer.commitStroke(state)
        assertEquals(2, state.strokes.size)
        assertEquals(WhiteboardTool.ERASER, state.strokes[1].tool)
    }

    @Test
    fun appendPointEnforcesMaxPointsPerStrokeCap() {
        var state = WhiteboardReducer.beginStroke(WhiteboardState(), StrokePoint(0f, 0f))
        for (i in 1..(WhiteboardReducer.MAX_POINTS_PER_STROKE + 50)) {
            state = WhiteboardReducer.appendPoint(state, StrokePoint(i * 5f, 0f))
        }
        assertEquals(WhiteboardReducer.MAX_POINTS_PER_STROKE, state.activeStroke?.points?.size)
    }

    @Test
    fun functionalUpdatesOverMutableStateFlowPreserveRapidTapAndDragSequence() {
        val flow = MutableStateFlow(WhiteboardState())
        val dispatch: ((WhiteboardState) -> WhiteboardState) -> Unit = { transform ->
            flow.update(transform)
        }

        // Rapid tap dot followed immediately by a drag stroke without intermediate reads
        dispatch { WhiteboardReducer.beginStroke(it, StrokePoint(10f, 10f)) }
        dispatch { WhiteboardReducer.commitStroke(it) }
        dispatch { WhiteboardReducer.beginStroke(it, StrokePoint(20f, 20f)) }
        dispatch { WhiteboardReducer.appendPoint(it, StrokePoint(40f, 50f)) }
        dispatch { WhiteboardReducer.appendPoint(it, StrokePoint(70f, 90f)) }
        dispatch { WhiteboardReducer.commitStroke(it) }

        assertEquals(2, flow.value.strokes.size)
        assertNull(flow.value.activeStroke)
        assertEquals(1, flow.value.strokes[0].points.size)
        assertEquals(3, flow.value.strokes[1].points.size)

        dispatch { WhiteboardReducer.undo(it) }
        assertEquals(1, flow.value.strokes.size)
        assertTrue(flow.value.canRedo)

        dispatch { WhiteboardReducer.redo(it) }
        assertEquals(2, flow.value.strokes.size)
    }
}
