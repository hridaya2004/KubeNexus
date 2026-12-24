package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What the map shows. Every size and position is in pixels. */
@Stable
internal class MapCamera(
    private val scope: CoroutineScope,
    private val motion: AnimationSpec<Float>,
    initial: MapTransform?,
) {
    private var current by mutableStateOf(initial)
    private var animation: Job? = null

    val transform: MapTransform get() = current ?: MapTransform()

    var map by mutableStateOf(Size.Zero)
        private set
    var viewport by mutableStateOf(Size.Zero)
        private set

    /** How much of the viewport's bottom something else is over. */
    var covered by mutableFloatStateOf(0f)

    private val open: Size
        get() = viewport.copy(height = (viewport.height - covered).coerceAtLeast(1f))

    /** The first time, all of the map's width is shown, as large as that allows. */
    fun onSized(map: Size, viewport: Size) {
        this.map = map
        this.viewport = viewport
        if (current == null && !map.isEmpty() && !viewport.isEmpty()) {
            val scale = (viewport.width / map.width).coerceIn(READABLE_SCALE, 1f)
            current = MapTransform.framing(Rect(Offset.Zero, map), open, minScale = scale)
        }
    }

    fun move(focus: Offset, pan: Offset, zoom: Float) {
        animation?.cancel()
        current = transform.moved(focus, pan, zoom, map, viewport)
    }

    fun zoom(factor: Float) {
        val middle = Offset(viewport.width / 2, viewport.height / 2)
        animateTo(transform.moved(middle, Offset.Zero, factor, map, viewport))
    }

    fun fit() = animateTo(MapTransform.framing(Rect(Offset.Zero, map), open))

    /** Shows a group, or what is around its [main] card when the group is too large. */
    fun open(group: Rect, main: Rect) =
        animateTo(MapTransform.framing(group, open, READABLE_SCALE, focus = main.center))

    fun reveal(bounds: Rect) = animateTo(transform.revealing(bounds, open))

    private fun animateTo(target: MapTransform) {
        animation?.cancel()
        val start = transform
        if (target == start) return
        animation = scope.launch {
            animate(0f, 1f, animationSpec = motion) { fraction, _ ->
                current = MapTransform(
                    lerp(start.scale, target.scale, fraction),
                    lerp(start.offset, target.offset, fraction),
                )
            }
        }
    }
}

@Composable
internal fun rememberMapCamera(): MapCamera {
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val saver = listSaver<MapCamera, Float>(
        save = { with(it.transform) { listOf(scale, offset.x, offset.y) } },
        restore = { (scale, x, y) -> MapCamera(scope, motion, MapTransform(scale, Offset(x, y))) },
    )
    return rememberSaveable(saver = saver) { MapCamera(scope, motion, initial = null) }
}
