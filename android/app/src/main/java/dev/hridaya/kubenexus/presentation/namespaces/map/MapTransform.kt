package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.min

private const val MAX_SCALE = 2f

/** How far out the map zooms at least, even when all of it already fits. */
private const val MIN_SCALE = 0.5f

/** Where a map is drawn: a point is scaled first and then moved by [offset]. */
internal data class MapTransform(val scale: Float = 1f, val offset: Offset = Offset.Zero) {

    /** The part of the map that [viewport] shows. */
    fun visible(viewport: Size): Rect =
        Rect((Offset.Zero - offset) / scale, viewport / scale)

    /** Zooms by [factor], keeping what is under [focus] in place, and moves by [pan]. */
    fun moved(focus: Offset, pan: Offset, factor: Float, map: Size, viewport: Size): MapTransform {
        val newScale = (scale * factor)
            .coerceIn(min(MIN_SCALE, fitScale(map, viewport)), MAX_SCALE)
        val moved = focus + pan - (focus - offset) * (newScale / scale)
        return MapTransform(newScale, moved).within(map, viewport)
    }

    /** Moves as little as needed to show [bounds] inside [viewport]. */
    fun revealing(bounds: Rect, viewport: Size): MapTransform {
        fun shift(start: Float, end: Float, length: Float) = when {
            start < 0 || end - start > length -> -start
            end > length -> length - end
            else -> 0f
        }

        val topLeft = bounds.topLeft * scale + offset
        val bottomRight = bounds.bottomRight * scale + offset
        return copy(
            offset = offset + Offset(
                shift(topLeft.x, bottomRight.x, viewport.width),
                shift(topLeft.y, bottomRight.y, viewport.height),
            ),
        )
    }

    /** Keeps the middle of [viewport] on the map, so it cannot be lost. */
    private fun within(map: Size, viewport: Size): MapTransform {
        val limits = limits(map, viewport)
        return copy(
            offset = Offset(
                offset.x.coerceIn(limits.left, limits.right),
                offset.y.coerceIn(limits.top, limits.bottom),
            ),
        )
    }

    /** The least and the most [offset] may be. */
    fun limits(map: Size, viewport: Size) = Rect(
        left = viewport.width / 2 - map.width * scale,
        top = viewport.height / 2 - map.height * scale,
        right = viewport.width / 2,
        bottom = viewport.height / 2,
    )

    companion object {
        /**
         * Shows [bounds] in the middle of [viewport], no smaller than [minScale]. When it does not
         * fit at that scale, the part around [focus] is shown.
         */
        fun framing(
            bounds: Rect,
            viewport: Size,
            minScale: Float = 0f,
            focus: Offset = bounds.topLeft,
        ): MapTransform {
            val scale = fitScale(bounds.size, viewport).coerceAtLeast(minScale)
            fun offset(start: Float, end: Float, center: Float, length: Float): Float {
                val room = length - (end - start) * scale
                return if (room >= 0) {
                    room / 2 - start * scale
                } else {
                    (length / 2 - center * scale).coerceIn(length - end * scale, -start * scale)
                }
            }
            return MapTransform(
                scale,
                Offset(
                    offset(bounds.left, bounds.right, focus.x, viewport.width),
                    offset(bounds.top, bounds.bottom, focus.y, viewport.height),
                ),
            )
        }

        private fun fitScale(size: Size, viewport: Size): Float =
            if (size.isEmpty()) {
                1f
            } else {
                minOf(viewport.width / size.width, viewport.height / size.height, 1f)
            }
    }
}
