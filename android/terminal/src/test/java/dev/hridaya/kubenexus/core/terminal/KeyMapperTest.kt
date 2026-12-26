package dev.hridaya.kubenexus.core.terminal

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class KeyMapperTest {

    @Test
    fun `navigation keys map to their Ghostty keys`() {
        val up = KeyMapper.map(KeyEvent.KEYCODE_DPAD_UP, 0, 0)
        assertNotNull(up)
        assertEquals(GhosttyKey.ARROW_UP, up!!.key)

        val down = KeyMapper.map(KeyEvent.KEYCODE_DPAD_DOWN, 0, 0)
        assertNotNull(down)
        assertEquals(GhosttyKey.ARROW_DOWN, down!!.key)

        val enter = KeyMapper.map(KeyEvent.KEYCODE_ENTER, 0, 0)
        assertNotNull(enter)
        assertEquals(GhosttyKey.ENTER, enter!!.key)

        val tab = KeyMapper.map(KeyEvent.KEYCODE_TAB, 0, 0)
        assertNotNull(tab)
        assertEquals(GhosttyKey.TAB, tab!!.key)

        val esc = KeyMapper.map(KeyEvent.KEYCODE_ESCAPE, 0, 0)
        assertNotNull(esc)
        assertEquals(GhosttyKey.ESCAPE, esc!!.key)
    }

    @Test
    fun `letter keys carry their modifiers`() {
        val ctrlC = KeyMapper.map(KeyEvent.KEYCODE_C, 0, KeyEvent.META_CTRL_ON)
        assertNotNull(ctrlC)
        assertEquals(GhosttyKey.KEY_C, ctrlC!!.key)
        assertEquals(2, ctrlC.mods) // bit 1 = ctrl

        val shiftA = KeyMapper.map(KeyEvent.KEYCODE_A, 'A'.code, KeyEvent.META_SHIFT_ON)
        assertNotNull(shiftA)
        assertEquals(GhosttyKey.KEY_A, shiftA!!.key)
        assertEquals(1, shiftA.mods) // bit 0 = shift
    }
}
