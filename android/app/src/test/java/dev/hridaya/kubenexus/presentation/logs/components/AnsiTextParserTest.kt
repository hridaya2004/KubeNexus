package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class AnsiTextParserTest {

    // "İ" (U+0130) lowercases to two chars, which used to shift the match indices past the end.
    @Test
    fun `highlighting survives characters whose lowercase form is longer`() {
        val line = "İ error"

        val rendered = parseAnsiToAnnotatedString(line, highlightQuery = "error")

        assertEquals(line, rendered.text)
    }

    @Test
    fun `highlights every case-insensitive match`() {
        val rendered = parseAnsiToAnnotatedString("Error then ERROR", highlightQuery = "error")

        assertEquals("Error then ERROR", rendered.text)
        assertEquals(2, rendered.spanStyles.count { it.item.background != Color.Unspecified })
    }

    @Test
    fun `style codes select the text color until another one does`() {
        val expected = mapOf(
            30 to TerminalGutter,
            31 to TerminalRed,
            37 to TerminalText,
            38 to TerminalPurple,
            39 to TerminalText,
            90 to TerminalGutter,
            96 to TerminalCyan,
            97 to Color.White,
            98 to TerminalPurple,
        )

        val colors = expected.mapValues { (code, _) ->
            parseAnsiToAnnotatedString("\u001B[35m\u001B[${code}mtext").spanStyles.single().item.color
        }

        assertEquals(expected, colors)
    }
}
