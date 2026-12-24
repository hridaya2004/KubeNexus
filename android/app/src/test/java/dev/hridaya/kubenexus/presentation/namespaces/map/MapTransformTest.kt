package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTransformTest {

    private val viewport = Size(400f, 800f)
    private val map = Size(1000f, 4000f)

    @Test
    fun `zooming keeps the point under the fingers in place`() {
        val focus = Offset(100f, 200f)
        val before = MapTransform(1f, Offset(-50f, -60f))
        val after = before.moved(focus, Offset.Zero, 1.5f, map, viewport)

        assertEquals(1.5f, after.scale)
        val point = (focus - before.offset) / before.scale
        assertEquals(focus, point * after.scale + after.offset)
    }

    @Test
    fun `zoom stops at both ends, the far one showing the whole map`() {
        fun zoomed(factor: Float) =
            MapTransform().moved(Offset.Zero, Offset.Zero, factor, map, viewport).scale

        assertEquals(2f, zoomed(100f))
        assertEquals(0.2f, zoomed(0.001f), 0.001f)
    }

    @Test
    fun `the map cannot be dragged out of sight`() {
        listOf(Offset(9e5f, 9e5f), Offset(-9e5f, -9e5f)).forEach { pan ->
            val visible = MapTransform().moved(Offset.Zero, pan, 1f, map, viewport).visible(viewport)
            assertTrue(visible.overlaps(Rect(Offset.Zero, map)))
        }
    }

    @Test
    fun `framing centres what fits`() {
        val framed = MapTransform.framing(Rect(100f, 100f, 300f, 300f), viewport)

        assertEquals(1f, framed.scale)
        assertEquals(Offset(200f, 200f), framed.visible(viewport).center)
    }

    @Test
    fun `framing starts at the corner of what is too large to read whole`() {
        val framed = MapTransform.framing(Rect(100f, 100f, 1100f, 4100f), viewport, minScale = 0.8f)

        assertEquals(0.8f, framed.scale)
        assertEquals(100f, framed.visible(viewport).left, 0.01f)
        assertEquals(100f, framed.visible(viewport).top, 0.01f)
    }

    @Test
    fun `framing shows what is around the focus of a group that is too large`() {
        val framed = MapTransform.framing(
            Rect(100f, 100f, 1100f, 4100f),
            viewport,
            minScale = 0.8f,
            focus = Offset(150f, 2000f),
        )

        assertEquals(100f, framed.visible(viewport).left, 0.01f)
        assertEquals(2000f, framed.visible(viewport).center.y, 0.01f)
    }

    @Test
    fun `revealing moves only as far as needed`() {
        val shown = MapTransform()

        assertEquals(shown, shown.revealing(Rect(10f, 10f, 110f, 110f), viewport))
        assertEquals(
            Offset(-100f, 0f),
            shown.revealing(Rect(400f, 10f, 500f, 110f), viewport).offset,
        )
    }
}
