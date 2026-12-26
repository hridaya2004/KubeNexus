package dev.hridaya.kubenexus.presentation.pods.components.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TerminalModifiersTest {

    @Test
    fun `ctrl maps letters and punctuation to their control codes`() {
        val ctrl = TerminalModifiers(hasCtrl = true)

        assertEquals("\u0003", ctrl.apply('c'))
        assertEquals("\u0003", ctrl.apply('C'))
        assertEquals("\u001A", ctrl.apply('z'))
        assertEquals("\u001B", ctrl.apply('['))
        assertEquals("\u0000", ctrl.apply(' '))
        assertEquals("\u007F", ctrl.apply('?'))
    }

    @Test
    fun `alt prefixes escape, combined with ctrl when both are armed`() {
        assertEquals("\u001Bx", TerminalModifiers(hasAlt = true).apply('x'))
        assertEquals("\u001B\u0002", TerminalModifiers(hasCtrl = true, hasAlt = true).apply('b'))
    }

    @Test
    fun `characters without a control code are sent as typed`() {
        assertEquals("1", TerminalModifiers(hasCtrl = true).apply('1'))
        assertNull(TerminalModifiers.controlCode('é'))
    }

    @Test
    fun `keystrokesFor sends typed text and a DEL per character removed`() {
        assertEquals("s", keystrokesFor(" l", " ls"))
        assertEquals("\u007F", keystrokesFor(" ls", " l"))
        assertEquals("\u007F", keystrokesFor(" ", ""))
        assertEquals("\u007F\u007Fhe", keystrokesFor(" teh", " the"))
        assertEquals("\u007F", keystrokesFor(" a\uD83D\uDE00", " a"))
        assertEquals("", keystrokesFor(" ls", " ls"))
    }
}
