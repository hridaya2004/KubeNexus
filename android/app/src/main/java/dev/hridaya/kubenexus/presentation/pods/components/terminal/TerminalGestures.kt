package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import dev.hridaya.kubenexus.core.terminal.TerminalSnapshot
import kotlin.math.abs

/** What touches are measured against. The cell size is in pixels and must be above zero. */
internal data class TerminalGestureMetrics(
    val cellWidth: Float,
    val cellHeight: Float,
    val touchSlopPx: Float,
    val longPressTimeoutMs: Long,
)

/**
 * What gestures read and report. The [snapshot] and [selection] providers are re-read on every
 * event so the latest composition values are observed, matching rememberUpdatedState semantics.
 */
internal class TerminalGestureCallbacks(
    val snapshot: () -> TerminalSnapshot?,
    val selection: () -> TerminalSelection?,
    val onSelectionChange: (TerminalSelection?) -> Unit,
    val onTap: () -> Unit,
    val onScroll: (delta: Int, x: Float, y: Float) -> Unit,
)

/**
 * Long-press word selection, drag selection, drag-to-scroll and tap handling
 * for [TerminalCanvas].
 */
internal fun Modifier.terminalGestures(
    metrics: TerminalGestureMetrics,
    callbacks: TerminalGestureCallbacks,
): Modifier = pointerInput(metrics) {
    awaitEachGesture {
        val gesture = TerminalGesture(metrics, callbacks, awaitFirstDown(requireUnconsumed = false))
        do {
            val event = awaitEventOrLongPress(gesture)
            if (event == null) gesture.beginSelection() else gesture.handle(event)
        } while (!gesture.hasEnded)
    }
}

/** The next event, or null once the finger has been held still long enough for a long press. */
private suspend fun AwaitPointerEventScope.awaitEventOrLongPress(gesture: TerminalGesture): PointerEvent? {
    // A finger held still produces no events, so the long press is timed here rather
    // than noticed on the next move; otherwise holding and lifting counted as a tap.
    val remaining = gesture.longPressRemainingMs() ?: return awaitPointerEvent()
    return withTimeoutOrNull(remaining) { awaitPointerEvent() }
}

private enum class GesturePhase { PRESSED, SELECTING, SCROLLING, ENDED }

/** One touch, from the finger going [down] until it lifts or the gesture is left to others. */
private class TerminalGesture(
    private val metrics: TerminalGestureMetrics,
    private val callbacks: TerminalGestureCallbacks,
    private val down: PointerInputChange,
) {
    private var phase = GesturePhase.PRESSED
    private var lastEventUptime = down.uptimeMillis
    private var accumulatedScrollY = 0f

    /** The cell first touched, or null if there was no grid to touch. */
    private val initialCell = cellAt(down.position)

    val hasEnded: Boolean get() = phase == GesturePhase.ENDED

    /** How much longer the finger must stay down for a long press, or null if it cannot become one. */
    fun longPressRemainingMs(): Long? {
        if (phase != GesturePhase.PRESSED || initialCell == null) return null
        return (metrics.longPressTimeoutMs - (lastEventUptime - down.uptimeMillis)).coerceAtLeast(0L)
    }

    fun beginSelection() {
        val cell = initialCell ?: return
        phase = GesturePhase.SELECTING
        val word = callbacks.snapshot()?.wordAt(cell) ?: cell..cell
        callbacks.onSelectionChange(TerminalSelection(word.first, word.last))
    }

    fun handle(event: PointerEvent) {
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null) {
            phase = GesturePhase.ENDED
            return
        }
        lastEventUptime = change.uptimeMillis
        if (change.pressed) move(change) else release()
    }

    private fun move(change: PointerInputChange) {
        if (longPressRemainingMs() == 0L) beginSelection()
        if (phase == GesturePhase.PRESSED) leavePressedPastSlop(change)
        when (phase) {
            GesturePhase.SELECTING -> extendSelection(change)
            GesturePhase.SCROLLING -> scroll(change)
            GesturePhase.PRESSED, GesturePhase.ENDED -> Unit
        }
    }

    private fun leavePressedPastSlop(change: PointerInputChange) {
        val dragDistance = change.position - down.position
        if (dragDistance.getDistance() <= metrics.touchSlopPx) return
        // The terminal only scrolls up and down. A sideways swipe is left
        // unconsumed so the tab pager gets it.
        val isSideways = abs(dragDistance.x) > abs(dragDistance.y)
        phase = if (isSideways) GesturePhase.ENDED else GesturePhase.SCROLLING
    }

    private fun extendSelection(change: PointerInputChange) {
        val cell = cellAt(change.position)
        val anchor = callbacks.selection()?.anchorIndex ?: initialCell
        if (cell != null && anchor != null) callbacks.onSelectionChange(TerminalSelection(anchor, cell))
        change.consume()
    }

    private fun scroll(change: PointerInputChange) {
        accumulatedScrollY += change.position.y - change.previousPosition.y
        if (abs(accumulatedScrollY) >= metrics.cellHeight) {
            val rowsToScroll = (accumulatedScrollY / metrics.cellHeight).toInt()
            callbacks.onScroll(-rowsToScroll, change.position.x, change.position.y)
            accumulatedScrollY -= rowsToScroll * metrics.cellHeight
        }
        change.consume()
    }

    private fun release() {
        if (phase == GesturePhase.PRESSED) {
            if (callbacks.selection() != null) callbacks.onSelectionChange(null) else callbacks.onTap()
        }
        phase = GesturePhase.ENDED
    }

    private fun cellAt(position: Offset): Int? {
        val grid = callbacks.snapshot()?.takeIf { it.cols > 0 && it.rows > 0 } ?: return null
        val column = (position.x / metrics.cellWidth).toInt().coerceIn(0, grid.cols - 1)
        val row = (position.y / metrics.cellHeight).toInt().coerceIn(0, grid.rows - 1)
        return row * grid.cols + column
    }
}
