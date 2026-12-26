package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private const val FADED_ALPHA = 0.3f

/** The step the composed area grows in, so panning recomposes once per step and not per frame. */
private const val WINDOW_STEP = 400f

/**
 * The map itself: one finger pans, two zoom. It takes every drag, so a pull does not refresh and
 * the toolbar offers that instead.
 */
@Composable
internal fun MapCanvas(
    state: ResourceMapUiState,
    camera: MapCamera,
    onToggleGroup: (String) -> Unit,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    // Cards grow with the font, or large text would not fit them.
    val unit = density.density * max(1f, density.fontScale)
    val currentOnSelect by rememberUpdatedState(onSelect)

    BoxWithConstraints(
        modifier
            .clipToBounds()
            .pointerInput(Unit) { detectTapGestures { currentOnSelect(null) } }
            .pointerInput(camera) {
                detectTransformGestures { centroid, pan, zoom, _ -> camera.move(centroid, pan, zoom) }
            }
            .panSemantics(camera),
    ) {
        val viewport = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val width = mapWidth(viewport.width / unit)
        val placed = remember(state.groups, state.expandedGroups, width) {
            placeMap(state.groups.orEmpty(), state.expandedGroups, width)
        }
        LaunchedEffect(placed, viewport) { camera.onSized(placed.size * unit, viewport) }

        var toggled by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(placed) {
            placed.groups.find { it.group.id == toggled }?.let { opened ->
                val main = placed.nodes.find { it.node.id == toggled }?.bounds ?: opened.bounds
                camera.open(opened.bounds * unit, main * unit)
            }
            toggled = null
        }
        LaunchedEffect(state.selectedId, camera.covered) {
            placed.nodes.find { it.node.id == state.selectedId }
                ?.let { camera.reveal(it.bounds * unit) }
        }

        val window by remember(viewport, unit) {
            derivedStateOf { (camera.transform.visible(viewport) * (1 / unit)).toWindow() }
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val transform = camera.transform
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = transform.scale
                    scaleY = transform.scale
                    translationX = transform.offset.x
                    translationY = transform.offset.y
                },
        ) {
            placed.groups.filter { it.bounds.overlaps(window) }.forEach { item ->
                key(item.group.id) {
                    val onClick = {
                        toggled = item.group.id
                        onToggleGroup(item.group.id)
                    }
                    val bounds = Modifier.placedAt(item.bounds * unit)
                    if (item.isExpanded) {
                        ExpandedGroupFrame(item.group, onClick, bounds)
                    } else {
                        CollapsedGroupCard(item.group, onClick, bounds.faded(state.selected != null))
                    }
                }
            }
            MapEdges(placed.edges, state, unit)
            placed.nodes.filter { it.bounds.overlaps(window) }.forEach { (node, bounds) ->
                key(node.id) {
                    MapNodeCard(
                        node = node,
                        selected = node.id == state.selected?.id,
                        onClick = { onSelect(node.id) },
                        modifier = Modifier
                            .placedAt(bounds * unit)
                            .onFocusChanged { if (it.isFocused) camera.reveal(bounds * unit) }
                            .faded(state.selected != null && node.id !in state.related),
                    )
                }
            }
        }
    }
}

@Composable
private fun MapEdges(edges: List<PlacedEdge>, state: ResourceMapUiState, unit: Float) {
    val color = MaterialTheme.colorScheme.outline
    val highlight = MaterialTheme.colorScheme.primary
    val selectedId = state.selected?.id
    Spacer(
        Modifier.drawWithCache {
            val (touching, others) = edges.partition {
                it.edge.from == selectedId || it.edge.to == selectedId
            }
            val plain = others.toPath(unit)
            val highlighted = touching.toPath(unit)
            onDrawBehind {
                drawPath(
                    path = plain,
                    color = color,
                    alpha = if (selectedId == null) 1f else FADED_ALPHA,
                    style = Stroke(1.5.dp.toPx()),
                )
                drawPath(highlighted, highlight, style = Stroke(2.5.dp.toPx()))
            }
        },
    )
}

private fun List<PlacedEdge>.toPath(unit: Float) = Path().also { path ->
    forEach {
        val start = it.start * unit
        val end = it.end * unit
        val bend = max(abs(end.x - start.x) / 2, 16f * unit)
        path.moveTo(start.x, start.y)
        path.cubicTo(start.x + bend, start.y, end.x - bend, end.y, end.x, end.y)
    }
}

/** Fades as one, like a layer would, but without cutting off a group's badge and stack. */
@Composable
private fun Modifier.faded(faded: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (faded) FADED_ALPHA else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "map_fade",
    )
    val paint = remember { Paint() }
    return drawWithContent {
        if (alpha == 1f) return@drawWithContent drawContent()
        paint.alpha = alpha
        drawContext.canvas.withSaveLayer(size.toRect().inflate(12.dp.toPx()), paint) { drawContent() }
    }
}

/** Gives the content exactly [bounds], which may lie outside the parent. */
private fun Modifier.placedAt(bounds: Rect) = layout { measurable, _ ->
    val placeable = measurable.measure(
        Constraints.fixed(bounds.width.roundToInt(), bounds.height.roundToInt()),
    )
    layout(0, 0) { placeable.place(bounds.left.roundToInt(), bounds.top.roundToInt()) }
}

/** Lets a screen reader scroll to what is out of sight. */
private fun Modifier.panSemantics(camera: MapCamera) = semantics {
    fun limits() = camera.transform.limits(camera.map, camera.viewport)
    isTraversalGroup = true
    horizontalScrollAxisRange = ScrollAxisRange(
        value = { limits().right - camera.transform.offset.x },
        maxValue = { limits().width },
    )
    verticalScrollAxisRange = ScrollAxisRange(
        value = { limits().bottom - camera.transform.offset.y },
        maxValue = { limits().height },
    )
    scrollBy { x, y ->
        camera.move(Offset.Zero, Offset(-x, -y), zoom = 1f)
        true
    }
}

/** What to compose: what is visible and at least one step around it. */
private fun Rect.toWindow() = Rect(
    left = (floor(left / WINDOW_STEP) - 1) * WINDOW_STEP,
    top = (floor(top / WINDOW_STEP) - 1) * WINDOW_STEP,
    right = (ceil(right / WINDOW_STEP) + 1) * WINDOW_STEP,
    bottom = (ceil(bottom / WINDOW_STEP) + 1) * WINDOW_STEP,
)

private operator fun Rect.times(factor: Float) =
    Rect(left * factor, top * factor, right * factor, bottom * factor)
