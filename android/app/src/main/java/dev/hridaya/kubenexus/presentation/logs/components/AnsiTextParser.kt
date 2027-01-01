package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** The first of the eight consecutive codes for the [ForegroundColors]. */
private const val FIRST_FOREGROUND = 30
private const val DEFAULT_FOREGROUND = 39

/** The first of the eight consecutive codes for the [BrightForegroundColors]. */
private const val FIRST_BRIGHT_FOREGROUND = 90

private val ForegroundColors = listOf(
    TerminalGutter,
    TerminalRed,
    TerminalGreen,
    TerminalYellow,
    TerminalCyan,
    TerminalPurple,
    TerminalCyan,
    TerminalText,
)
private val BrightForegroundColors = ForegroundColors.dropLast(1) + Color.White

internal fun parseAnsiToAnnotatedString(
    rawText: String,
    highlightQuery: String = "",
): AnnotatedString {
    val cleanText = rawText.replace("\r", "")
    val builder = AnnotatedString.Builder()

    val ansiRegex = Regex("""\u001B\[([0-9;]*)m""")
    var lastIndex = 0
    var currentColor = TerminalText
    var isBold = false

    val matches = ansiRegex.findAll(cleanText).toList()

    if (matches.isEmpty()) {
        appendWithHighlight(builder, cleanText, currentColor, isBold, highlightQuery)
        return builder.toAnnotatedString()
    }

    for (match in matches) {
        val plainChunk = cleanText.substring(lastIndex, match.range.first)
        if (plainChunk.isNotEmpty()) {
            appendWithHighlight(builder, plainChunk, currentColor, isBold, highlightQuery)
        }

        val styleCodesText = match.groupValues.getOrNull(1).orEmpty()
        val codes = styleCodesText.split(";").mapNotNull { it.toIntOrNull() }

        if (codes.isEmpty() || codes.contains(0)) {
            currentColor = TerminalText
            isBold = false
        }
        if (codes.contains(1)) isBold = true

        codes.mapNotNull(::foregroundColor).lastOrNull()?.let { currentColor = it }

        lastIndex = match.range.last + 1
    }

    if (lastIndex < cleanText.length) {
        val remaining = cleanText.substring(lastIndex)
        appendWithHighlight(builder, remaining, currentColor, isBold, highlightQuery)
    }

    return builder.toAnnotatedString()
}

/** The text color that an ANSI style [code] selects, or null if it does not set one. */
private fun foregroundColor(code: Int): Color? =
    if (code == DEFAULT_FOREGROUND) {
        TerminalText
    } else {
        ForegroundColors.getOrNull(code - FIRST_FOREGROUND)
            ?: BrightForegroundColors.getOrNull(code - FIRST_BRIGHT_FOREGROUND)
    }

private fun appendWithHighlight(
    builder: AnnotatedString.Builder,
    text: String,
    baseColor: Color,
    isBold: Boolean,
    query: String,
) {
    if (query.isBlank() || !text.contains(query, ignoreCase = true)) {
        builder.withStyle(
            SpanStyle(
                color = baseColor,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            ),
        ) {
            append(text)
        }
        return
    }

    // Matched case-insensitively in place. Searching a lowercase() copy gave indices into a
    // string that can be longer than the original ("İ" lowercases to two chars), and
    // substring() then threw during composition.
    var start = 0

    while (start < text.length) {
        val index = text.indexOf(query, start, ignoreCase = true)
        if (index == -1) {
            builder.withStyle(
                SpanStyle(
                    color = baseColor,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                ),
            ) {
                append(text.substring(start))
            }
            break
        }

        if (index > start) {
            builder.withStyle(
                SpanStyle(
                    color = baseColor,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                ),
            ) {
                append(text.substring(start, index))
            }
        }

        val matchEnd = index + query.length
        builder.withStyle(
            SpanStyle(
                color = Color.Black,
                background = TerminalYellow,
                fontWeight = FontWeight.Bold,
            ),
        ) {
            append(text.substring(index, matchEnd))
        }

        start = matchEnd
    }
}
