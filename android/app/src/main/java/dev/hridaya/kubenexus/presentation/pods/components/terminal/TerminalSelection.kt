package dev.hridaya.kubenexus.presentation.pods.components.terminal

import dev.hridaya.kubenexus.core.terminal.TerminalSnapshot

data class TerminalSelection(
    val anchorIndex: Int,
    val focusIndex: Int,
) {
    fun normalized(cellCount: Int): IntRange? {
        if (cellCount <= 0) return null
        val start = minOf(anchorIndex, focusIndex).coerceIn(0, cellCount - 1)
        val end = maxOf(anchorIndex, focusIndex).coerceIn(0, cellCount - 1)
        return start..end
    }
}

internal fun TerminalSnapshot.isSpacerContinuation(cellIndex: Int): Boolean =
    (flags[cellIndex].toInt() and TerminalSnapshot.CELL_FLAG_SPACER) != 0

private const val SPACE_CODEPOINT = 0x20
private const val REPLACEMENT_CODEPOINT = 0xFFFD

/** A cell with nothing in it, or a space typed there rather than the tail of a wide character. */
private fun TerminalSnapshot.isBlankAt(cellIndex: Int): Boolean {
    val codepoint = codepoints[cellIndex]
    return codepoint == 0 || (codepoint == SPACE_CODEPOINT && !isSpacerContinuation(cellIndex))
}

/** Codepoints below this (ASCII, Latin, box drawing, CJK punctuation) have cached glyph strings. */
private const val GLYPH_CACHE_SIZE = 0x3000

/**
 * The canvas draws every non-blank cell on every frame, so single-codepoint glyphs are cached
 * instead of allocating a String per cell per frame. Written only from the UI thread.
 */
private val glyphCache = arrayOfNulls<String>(GLYPH_CACHE_SIZE)

private fun glyphString(codepoint: Int): String {
    if (!Character.isValidCodePoint(codepoint)) return "\uFFFD"
    if (codepoint < GLYPH_CACHE_SIZE) {
        return glyphCache[codepoint]
            ?: String(Character.toChars(codepoint)).also { glyphCache[codepoint] = it }
    }
    return String(Character.toChars(codepoint))
}

internal fun TerminalSnapshot.glyphAt(cellIndex: Int): String {
    val codepoint = codepoints[cellIndex]
    val extras = graphemeExtras[cellIndex]
    if (extras == null || extras.isEmpty()) return glyphString(codepoint)
    val builder = StringBuilder(1 + extras.size)
    builder.appendCodePoint(if (Character.isValidCodePoint(codepoint)) codepoint else REPLACEMENT_CODEPOINT)
    for (cp in extras) if (Character.isValidCodePoint(cp)) builder.appendCodePoint(cp)
    return builder.toString()
}

internal fun TerminalSnapshot.wordAt(cellIndex: Int): IntRange? {
    if (cols <= 0 || cellIndex !in codepoints.indices || isBlankAt(cellIndex)) return null
    val row = cellIndex / cols
    val rowStart = row * cols
    val rowEnd = rowStart + cols - 1

    var start = cellIndex
    while (start > rowStart && !isBlankAt(start - 1)) start--
    var end = cellIndex
    while (end < rowEnd && !isBlankAt(end + 1)) end++
    return start..end
}

internal fun extractSelectionText(snapshot: TerminalSnapshot, range: IntRange): String? {
    if (snapshot.cols <= 0 || snapshot.codepoints.isEmpty()) return null

    val normalizedRange = IntRange(
        start = range.first.coerceIn(0, snapshot.codepoints.lastIndex),
        endInclusive = range.last.coerceIn(0, snapshot.codepoints.lastIndex),
    )
    val startRow = normalizedRange.first / snapshot.cols
    val endRow = normalizedRange.last / snapshot.cols
    val builder =
        StringBuilder(normalizedRange.last - normalizedRange.first + 1 + (endRow - startRow))

    for (row in startRow..endRow) {
        val rowStart = row * snapshot.cols
        val from = maxOf(normalizedRange.first, rowStart)
        val until = minOf(normalizedRange.last, rowStart + snapshot.cols - 1)
        var lastContentIdx = until
        while (lastContentIdx >= from && snapshot.isBlankAt(lastContentIdx)) lastContentIdx--
        for (index in from..lastContentIdx) {
            if (snapshot.isBlankAt(index)) {
                builder.append(' ')
            } else if (snapshot.codepoints[index] != SPACE_CODEPOINT) {
                builder.append(snapshot.glyphAt(index))
            }
        }
        if (row != endRow) {
            builder.append('\n')
        }
    }

    return builder.toString()
}
