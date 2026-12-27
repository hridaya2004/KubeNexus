package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/**
 * Expands and shrinks with [value], keeping the last one on screen while it leaves. What does not
 * fit yet is cut off at the top, or with [rises] hangs below, for content at the screen's bottom.
 */
@Composable
fun <T : Any> AnimatedPresence(
    value: T?,
    rises: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val edge = if (rises) Alignment.Top else Alignment.Bottom
    var held by remember { mutableStateOf(value) }
    if (value != null) held = value
    AnimatedVisibility(
        visible = value != null,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
            expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec(), edge, clip = !rises),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
            shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec(), edge, clip = !rises),
    ) {
        held?.let { content(it) }
    }
}

/** Compose's item animation with the theme's motion specs. */
@Composable
context(scope: LazyItemScope)
fun Modifier.itemMotion(): Modifier = with(scope) {
    animateItem(
        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
}

/** [polygon] as a shape, morphing from the one it was before whenever it changes. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun morphingShape(polygon: RoundedPolygon): Shape {
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var from by remember { mutableStateOf(polygon) }
    val progress = remember(polygon) { Animatable(0f) }
    val morph = remember(from, polygon) { Morph(from, polygon) }
    // shortcut: a change during a morph restarts from its first shape, fix if statuses flip that fast.
    LaunchedEffect(polygon) {
        if (from == polygon) return@LaunchedEffect
        progress.animateTo(1f, spec)
        from = polygon
    }
    val path = remember(morph, progress.value) { morph.toPath(progress.value) }
    return remember(path) {
        GenericShape { size, _ ->
            addPath(path)
            transform(Matrix().apply { scale(size.width, size.height) })
            translate(size.center - getBounds().center)
        }
    }
}

/** These colours, fading from the ones they were before whenever they change. */
@Composable
fun TileColors.fading(): TileColors {
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val container by animateColorAsState(container, spec, label = "tile_container")
    val content by animateColorAsState(content, spec, label = "tile_content")
    return TileColors(container, content)
}

/**
 * Degrees to rotate a page's main badge by: one full turn in four springy steps, the first time
 * the page is [ready], and not again when scrolling or coming back to it.
 */
@Composable
fun rememberFirstLoadTurn(ready: Boolean): () -> Float {
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val angle = remember { Animatable(0f) }
    var hasTurned by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (!ready || hasTurned) return@LaunchedEffect
        hasTurned = true
        repeat(4) { step -> angle.animateTo(90f * (step + 1), spec) }
    }
    return { angle.value }
}
