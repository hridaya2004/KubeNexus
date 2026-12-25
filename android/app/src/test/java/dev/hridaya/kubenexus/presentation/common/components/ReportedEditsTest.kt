package dev.hridaya.kubenexus.presentation.common.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportedEditsTest {

    private val edits = ReportedEdits("")

    @Test
    fun `a late echo does not undo newer typing`() {
        listOf("n", "ng", "ngi").forEach { assertTrue(edits.report(it)) }

        assertFalse(edits.replaces("n", shown = "ngi"))
        assertFalse(edits.replaces("ngi", shown = "ngi"))
    }

    @Test
    fun `a value set from outside replaces the text and is not reported back`() {
        edits.report("ng")
        edits.replaces("ng", shown = "ng")

        assertTrue(edits.replaces("", shown = "ng"))
        assertFalse(edits.report(""))
    }

    @Test
    fun `an edit undone before its echo is still reported`() {
        edits.report("n")

        assertTrue(edits.report(""))
    }

    @Test
    fun `an echo that skipped edits leaves none waiting`() {
        listOf("n", "ng", "n", "ngi").forEach(edits::report)
        edits.replaces("ngi", shown = "ngi")

        assertTrue(edits.replaces("ng", shown = "ngi"))
    }
}
