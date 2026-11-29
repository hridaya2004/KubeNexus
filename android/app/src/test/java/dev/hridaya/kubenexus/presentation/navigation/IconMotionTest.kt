package dev.hridaya.kubenexus.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class IconMotionTest {

    @Test
    fun `every motion starts outlined and unturned`() {
        for (motion in IconMotion.entries) {
            val pose = motion.poseAt(0f)
            assertEquals(0f, pose.rotationZ, 0.001f)
            assertEquals(0f, pose.reveal, 0.001f)
        }
    }

    @Test
    fun `every motion ends filled`() {
        for (motion in IconMotion.entries) {
            assertEquals(1f, motion.poseAt(1f).reveal, 0.001f)
        }
    }

    @Test
    fun `reveal never turns the icon, spin and turn end on a symmetric pose`() {
        assertEquals(0f, IconMotion.Reveal.poseAt(1f).rotationZ, 0.001f)
        assertEquals(360f, IconMotion.Spin.poseAt(1f).rotationZ, 0.001f)
        assertEquals(180f, IconMotion.Turn.poseAt(1f).rotationZ, 0.001f)
    }

    @Test
    fun `the filled icon is revealed in proportion to progress`() {
        assertEquals(0.5f, IconMotion.Reveal.poseAt(0.5f).reveal, 0.001f)
    }
}
