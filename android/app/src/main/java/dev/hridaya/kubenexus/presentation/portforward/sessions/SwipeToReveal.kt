package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.roundToInt

private val RevealValue.isFull get() = this == RevealValue.StartFull || this == RevealValue.EndFull

private val ActionWidth = 48.dp
private val MinActionWidth = 6.dp

/** Start and End name the side of the row the actions show on. */
internal enum class RevealValue { Closed, StartOpen, StartFull, EndOpen, EndFull }

/**
 * A row that slides either way to reveal [actions], [actionCount] of them, the primary one
 * last. The primary one sits at the outer edge on both sides. A full swipe runs
 * [onFullSwipe], then the row closes again because it may stay listed.
 */
@Composable
internal fun SwipeToReveal(
    state: AnchoredDraggableState<RevealValue>,
    actionCount: Int,
    onFullSwipe: () -> Unit,
    actions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (revealed: Boolean) -> Unit,
) {
    val currentOnFullSwipe by rememberUpdatedState(onFullSwipe)
    LaunchedEffect(state) {
        snapshotFlow { state.settledValue }.collect {
            if (it.isFull) {
                currentOnFullSwipe()
                state.animateTo(RevealValue.Closed)
            }
        }
    }
    val isRevealed by remember(state) { derivedStateOf { abs(state.offset) > 0f } }
    val settle = AnchoredDraggableDefaults.flingBehavior(state)
    val fling = remember(state, settle) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val open = state.anchors.positionOf(RevealValue.StartOpen)
                val velocity =
                    settleVelocity(state.offset, open, initialVelocity, state.settledValue)
                return with(settle) { performFling(velocity) }
            }
        }
    }

    Box(
        modifier.anchoredDraggable(
            state = state,
            orientation = Orientation.Horizontal,
            // A grab while the row closes again would leave it stuck fully swiped.
            enabled = !state.settledValue.isFull,
            flingBehavior = fling,
        ),
    ) {
        Layout(
            content = { if (isRevealed) actions() },
            modifier = Modifier.matchParentSize(),
        ) { measurables, constraints ->
            val full = constraints.maxWidth
            val gap = ListItemDefaults.SegmentedGap.roundToPx()
            val action = ActionWidth.roundToPx()
            val open = actionCount * (action + gap)
            val width = if (state.offset.isNaN()) 0 else abs(state.offset.roundToInt())
            val isAtStart = state.offset > 0f
            val others = if (width <= open) {
                width / actionCount - gap
            } else {
                lerp(action, MinActionWidth.roundToPx(), (width - open) / (full - open).toFloat())
            }.coerceAtLeast(0)
            val placeables = measurables.mapIndexed { index, measurable ->
                val last = width - (actionCount - 1) * (others + gap) - gap
                val placeableWidth = if (index == measurables.lastIndex) last.coerceAtLeast(0) else others
                measurable.measure(Constraints.fixed(placeableWidth, constraints.maxHeight))
            }
            layout(full, constraints.maxHeight) {
                state.updateAnchors(
                    DraggableAnchors {
                        RevealValue.Closed at 0f
                        RevealValue.StartOpen at open.toFloat()
                        RevealValue.StartFull at full.toFloat()
                        RevealValue.EndOpen at -open.toFloat()
                        RevealValue.EndFull at -full.toFloat()
                    },
                    // By default a change of anchors while the row closes retargets the nearest
                    // one, which would leave a fully swiped row stuck there.
                    newTarget = state.targetValue,
                )
                var fromEdge = 0
                placeables.asReversed().forEach {
                    it.placeRelative(if (isAtStart) fromEdge else full - fromEdge - it.width, 0)
                    fromEdge += it.width + gap
                }
            }
        }
        Box(
            Modifier
                .offset { IntOffset(if (state.offset.isNaN()) 0 else state.offset.roundToInt(), 0) }
                .graphicsLayer {
                    val progress = if (state.offset > 0f) {
                        state.progress(RevealValue.StartOpen, RevealValue.StartFull)
                    } else {
                        state.progress(RevealValue.EndOpen, RevealValue.EndFull)
                    }
                    alpha = 1f - (progress * 2f - 1f).coerceIn(0f, 1f)
                },
        ) { content(isRevealed) }
    }
}

/**
 * The velocity to settle a released row with. Unless it rested open on that same side, only
 * distance may carry it past its open position ([open] from closed) to the primary action, so
 * an outward flick there counts as none.
 */
internal fun settleVelocity(
    offset: Float,
    open: Float,
    velocity: Float,
    settled: RevealValue,
): Float {
    val wasRestingOpen = settled == if (offset > 0f) RevealValue.StartOpen else RevealValue.EndOpen
    return if (abs(offset) > open && velocity * offset > 0f && !wasRestingOpen) 0f else velocity
}
