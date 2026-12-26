package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * Scroll behaviour of a two-row app bar that opens collapsed, to leave room for the page, and
 * expands when pulled down from the top. [expandedHeight] is the bar's default from
 * [TopAppBarDefaults].
 */
@Composable
fun collapsedAppBarScrollBehavior(expandedHeight: Dp): TopAppBarScrollBehavior {
    val collapsed = with(LocalDensity.current) {
        -(expandedHeight - TopAppBarDefaults.MediumAppBarCollapsedHeight).toPx()
    }
    // The limit is not observed, so without it here the collapsed title would stay transparent.
    val state = rememberTopAppBarState(
        initialHeightOffsetLimit = collapsed,
        initialHeightOffset = collapsed,
    )
    var isSettled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (isSettled) return@LaunchedEffect
        // A wrapped title or a large font makes the bar taller than its default, which is only
        // known once it has been laid out.
        withFrameNanos {}
        state.heightOffset = state.heightOffsetLimit
        isSettled = true
    }
    return TopAppBarDefaults.exitUntilCollapsedScrollBehavior(state)
}
