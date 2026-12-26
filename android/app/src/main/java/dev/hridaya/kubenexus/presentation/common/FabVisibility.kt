package dev.hridaya.kubenexus.presentation.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Whether the list is moving toward its start, judged against where it was a moment ago. */
@Composable
private fun LazyListState.isScrollingUp(): Boolean {
    var previousIndex by remember(this) { mutableIntStateOf(firstVisibleItemIndex) }
    var previousOffset by remember(this) { mutableIntStateOf(firstVisibleItemScrollOffset) }
    return remember(this) {
        derivedStateOf {
            val isUp = if (previousIndex != firstVisibleItemIndex) {
                previousIndex > firstVisibleItemIndex
            } else {
                previousOffset >= firstVisibleItemScrollOffset
            }
            previousIndex = firstVisibleItemIndex
            previousOffset = firstVisibleItemScrollOffset
            isUp
        }
    }.value
}

/**
 * Whether a floating action button over this list should be shown: it hides while the user
 * scrolls down, returns as soon as they scroll up, and is always there at either end. Pass the
 * result to `Modifier.animateFloatingActionButton`.
 */
@Composable
fun LazyListState.rememberFabVisible(): Boolean {
    val isMovingUp = isScrollingUp()
    return isMovingUp || !canScrollBackward || !canScrollForward
}
