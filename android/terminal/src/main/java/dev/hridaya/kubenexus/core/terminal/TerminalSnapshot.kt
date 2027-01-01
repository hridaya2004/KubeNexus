package dev.hridaya.kubenexus.core.terminal

import java.nio.ByteBuffer
import java.nio.ByteOrder

data class TerminalSnapshot(
    val cols: Int,
    val rows: Int,
    val cursorX: Int,
    val cursorY: Int,
    val isCursorVisible: Boolean,
    val defaultBgArgb: Int,
    val defaultFgArgb: Int,
    val codepoints: IntArray,
    val fgArgb: IntArray,
    val bgArgb: IntArray,
    val flags: ByteArray,
    val graphemeExtras: Map<Int, IntArray> = emptyMap(),
    val viewportScrollY: Int = 0,
    val isSelectionDragHandledByApp: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TerminalSnapshot) return false
        return hasSameHeader(other) && hasSameCells(other)
    }

    private fun hasSameHeader(other: TerminalSnapshot): Boolean =
        cols == other.cols && rows == other.rows &&
            cursorX == other.cursorX && cursorY == other.cursorY &&
            isCursorVisible == other.isCursorVisible &&
            defaultBgArgb == other.defaultBgArgb &&
            defaultFgArgb == other.defaultFgArgb &&
            viewportScrollY == other.viewportScrollY &&
            isSelectionDragHandledByApp == other.isSelectionDragHandledByApp

    private fun hasSameCells(other: TerminalSnapshot): Boolean =
        codepoints.contentEquals(other.codepoints) &&
            fgArgb.contentEquals(other.fgArgb) &&
            bgArgb.contentEquals(other.bgArgb) &&
            flags.contentEquals(other.flags) &&
            graphemeExtrasEquals(graphemeExtras, other.graphemeExtras)

    override fun hashCode(): Int {
        var result = cols
        result = 31 * result + rows
        result = 31 * result + cursorX
        result = 31 * result + cursorY
        result = 31 * result + isCursorVisible.hashCode()
        result = 31 * result + defaultBgArgb
        result = 31 * result + defaultFgArgb
        result = 31 * result + codepoints.contentHashCode()
        result = 31 * result + fgArgb.contentHashCode()
        result = 31 * result + bgArgb.contentHashCode()
        result = 31 * result + flags.contentHashCode()
        result = 31 * result + graphemeExtras.entries.fold(0) { acc, (key, arr) ->
            acc + key + arr.contentHashCode()
        }
        result = 31 * result + viewportScrollY
        result = 31 * result + isSelectionDragHandledByApp.hashCode()
        return result
    }

    companion object {
        const val CELL_FLAG_SPACER: Int = 0x80
        const val CELL_FLAG_BOLD: Int = 0x01
        const val CELL_FLAG_ITALIC: Int = 0x02
        const val CELL_FLAG_UNDERLINE: Int = 0x04
        const val CELL_FLAG_INVERSE: Int = 0x08
        private const val HEADER_I32_COUNT = 14

        /** A cell is a little-endian codepoint, the foreground and background as RGB, and its flags. */
        private const val CELL_SIZE_BYTES = 11
        private const val CELL_FG_OFFSET = 4
        private const val CELL_BG_OFFSET = 7
        private const val CELL_FLAGS_OFFSET = 10

        private const val BYTE_MASK = 0xFF
        private const val BYTE_3_SHIFT = 24
        private const val BYTE_2_SHIFT = 16
        private const val BYTE_1_SHIFT = 8

        private fun graphemeExtrasEquals(
            first: Map<Int, IntArray>,
            second: Map<Int, IntArray>,
        ): Boolean {
            if (first.size != second.size) return false
            for ((cell, codepoints) in first) {
                val others = second[cell] ?: return false
                if (!codepoints.contentEquals(others)) return false
            }
            return true
        }

        private fun packArgb(red: Int, green: Int, blue: Int): Int =
            (BYTE_MASK shl BYTE_3_SHIFT) or (red shl BYTE_2_SHIFT) or (green shl BYTE_1_SHIFT) or blue

        private fun ByteArray.unsignedAt(index: Int): Int = this[index].toInt() and BYTE_MASK

        private fun ByteArray.argbAt(index: Int): Int =
            packArgb(unsignedAt(index), unsignedAt(index + 1), unsignedAt(index + 2))

        private fun ByteArray.codepointAt(index: Int): Int =
            unsignedAt(index) or
                (unsignedAt(index + 1) shl BYTE_1_SHIFT) or
                (unsignedAt(index + 2) shl BYTE_2_SHIFT) or
                (unsignedAt(index + Int.SIZE_BYTES - 1) shl BYTE_3_SHIFT)

        private fun ByteBuffer.nextArgb(): Int = packArgb(red = int, green = int, blue = int)

        fun fromByteBuffer(buffer: ByteBuffer): TerminalSnapshot {
            val wrapped = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            wrapped.position(0)

            val cols = wrapped.int
            val rows = wrapped.int
            val cursorX = wrapped.int
            val cursorY = wrapped.int
            val isCursorVisible = wrapped.int == 1
            val defaultBgArgb = wrapped.nextArgb()
            val defaultFgArgb = wrapped.nextArgb()
            val extrasOffset = wrapped.int
            val viewportScrollY = wrapped.int
            val isSelectionDragHandledByApp = wrapped.int == 1

            val cellCount = cols * rows
            val expectedSize = HEADER_I32_COUNT * Int.SIZE_BYTES + cellCount * CELL_SIZE_BYTES
            require(buffer.capacity() >= expectedSize) {
                "Snapshot buffer too small: cap=${buffer.capacity()} expected=$expectedSize"
            }
            val cells = ByteArray(cellCount * CELL_SIZE_BYTES)
            wrapped.get(cells)

            return TerminalSnapshot(
                cols = cols,
                rows = rows,
                cursorX = cursorX,
                cursorY = cursorY,
                isCursorVisible = isCursorVisible,
                defaultBgArgb = defaultBgArgb,
                defaultFgArgb = defaultFgArgb,
                codepoints = IntArray(cellCount) { cells.codepointAt(it * CELL_SIZE_BYTES) },
                fgArgb = IntArray(cellCount) { cells.argbAt(it * CELL_SIZE_BYTES + CELL_FG_OFFSET) },
                bgArgb = IntArray(cellCount) { cells.argbAt(it * CELL_SIZE_BYTES + CELL_BG_OFFSET) },
                flags = ByteArray(cellCount) { cells[it * CELL_SIZE_BYTES + CELL_FLAGS_OFFSET] },
                graphemeExtras = wrapped.graphemeExtrasAt(extrasOffset, cellCount),
                viewportScrollY = viewportScrollY,
                isSelectionDragHandledByApp = isSelectionDragHandledByApp,
            )
        }

        /** The codepoints after the first of each cell that has more, or none if any is malformed. */
        private fun ByteBuffer.graphemeExtrasAt(offset: Int, cellCount: Int): Map<Int, IntArray> {
            if (offset <= 0 || offset > capacity() - Int.SIZE_BYTES) return emptyMap()
            val extras = duplicate().order(ByteOrder.LITTLE_ENDIAN)
            extras.position(offset)
            val parsed = HashMap<Int, IntArray>()
            repeat(extras.int) {
                val (cell, codepoints) = extras.nextGrapheme(cellCount) ?: return emptyMap()
                parsed[cell] = codepoints
            }
            return parsed
        }

        private fun ByteBuffer.nextGrapheme(cellCount: Int): Pair<Int, IntArray>? {
            if (remaining() < 2 * Int.SIZE_BYTES) return null
            val cell = int
            val count = int
            val isValid = cell in 0 until cellCount && count in 0..remaining() / Int.SIZE_BYTES
            return if (isValid) cell to IntArray(count) { int } else null
        }
    }
}
