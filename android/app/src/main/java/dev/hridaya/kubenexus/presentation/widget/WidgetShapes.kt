package dev.hridaya.kubenexus.presentation.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

// A widget cannot draw, so its shapes are pictures: white, to be tinted.

private const val SHAPE_PIXELS = 192
private const val RING_STROKE = 18f

/** What the round ends of the ring and its track take up, and some room between them. */
private const val GAP_DEGREES = 22f

private const val FULL_CIRCLE = 360f

/** Where the ring starts. Android counts from the right. */
private const val TOP_DEGREES = -90f

internal fun RoundedPolygon.toBitmap(): Bitmap = drawn {
    val path = toPath()
    path.transform(Matrix().apply { setScale(SHAPE_PIXELS.toFloat(), SHAPE_PIXELS.toFloat()) })
    drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
}

/** The used part of a ring, clockwise from the top. */
internal fun usedRing(fraction: Float): Bitmap = drawn { drawRing(TOP_DEGREES, FULL_CIRCLE * fraction) }

/** What [usedRing] leaves of the ring. */
internal fun ringTrack(fraction: Float): Bitmap = drawn {
    val used = FULL_CIRCLE * fraction
    val gap = if (used < 1) 0f else GAP_DEGREES
    drawRing(TOP_DEGREES + used + gap, FULL_CIRCLE - used - 2 * gap)
}

private fun Canvas.drawRing(start: Float, sweep: Float) {
    val inset = RING_STROKE / 2
    val end = SHAPE_PIXELS - inset
    if (sweep > 0) drawArc(inset, inset, end, end, start, sweep, false, ringPaint())
}

private fun ringPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    style = Paint.Style.STROKE
    strokeWidth = RING_STROKE
    strokeCap = Paint.Cap.ROUND
}

private fun drawn(draw: Canvas.() -> Unit): Bitmap = createBitmap(SHAPE_PIXELS, SHAPE_PIXELS).applyCanvas(draw)
