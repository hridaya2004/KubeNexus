package dev.hridaya.kubenexus.presentation.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import kotlin.math.cos
import kotlin.math.sin

// A widget cannot draw, so its shapes are pictures: white, to be tinted.

private const val SHAPE_PIXELS = 192
private const val CENTER = SHAPE_PIXELS / 2f
private const val RING_STROKE = 18f
private const val WAVES = 11
private const val WAVE_HEIGHT = 5f
private const val RING_RADIUS = CENTER - RING_STROKE / 2 - WAVE_HEIGHT

/** What the round ends of the ring and its track take up, and some room between them. */
private const val GAP_DEGREES = 22f

/** Where the ring starts. Android counts from the right. */
private const val TOP_DEGREES = -90f

internal fun RoundedPolygon.toBitmap(): Bitmap = drawn {
    val path = toPath()
    path.transform(Matrix().apply { setScale(SHAPE_PIXELS.toFloat(), SHAPE_PIXELS.toFloat()) })
    drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
}

/** The used part of a ring, clockwise from the top, wavy as Material's own progress indicator. */
internal fun wavyRing(fraction: Float): Bitmap = drawn {
    val path = Path()
    val sweep = (360 * fraction).toInt()
    for (degrees in 0..sweep) {
        val angle = Math.toRadians(degrees.toDouble())
        val radius = RING_RADIUS + WAVE_HEIGHT * sin(WAVES * angle)
        val x = (CENTER + radius * sin(angle)).toFloat()
        val y = (CENTER - radius * cos(angle)).toFloat()
        if (degrees == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (sweep > 0) drawPath(path, ringPaint())
}

/** What [wavyRing] leaves of the ring. */
internal fun ringTrack(fraction: Float): Bitmap = drawn {
    val used = 360 * fraction
    val inset = CENTER - RING_RADIUS
    val end = SHAPE_PIXELS - inset
    val gap = if (used < 1) 0f else GAP_DEGREES
    val sweep = 360 - used - 2 * gap
    if (sweep > 0) drawArc(inset, inset, end, end, TOP_DEGREES + used + gap, sweep, false, ringPaint())
}

private fun ringPaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    style = Paint.Style.STROKE
    strokeWidth = RING_STROKE
    strokeCap = Paint.Cap.ROUND
}

private fun drawn(draw: Canvas.() -> Unit): Bitmap = createBitmap(SHAPE_PIXELS, SHAPE_PIXELS).applyCanvas(draw)
