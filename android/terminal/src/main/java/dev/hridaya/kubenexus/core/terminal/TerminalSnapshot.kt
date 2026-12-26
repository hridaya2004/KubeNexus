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
        return cols == other.cols && rows == other.rows &&
            cursorX == other.cursorX && cursorY == other.cursorY &&
            isCursorVisible == other.isCursorVisible &&
            defaultBgArgb == other.defaultBgArgb &&
            defaultFgArgb == other.defaultFgArgb &&
            codepoints.contentEquals(other.codepoints) &&
            fgArgb.contentEquals(other.fgArgb) &&
            bgArgb.contentEquals(other.bgArgb) &&
            flags.contentEquals(other.flags) &&
            graphemeExtrasEquals(graphemeExtras, other.graphemeExtras) &&
            viewportScrollY == other.viewportScrollY &&
            isSelectionDragHandledByApp == other.isSelectionDragHandledByApp
    }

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
        private const val CELL_SIZE_BYTES = 11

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
            (0xFF shl 24) or (red shl 16) or (green shl 8) or blue

        fun fromByteBuffer(buffer: ByteBuffer): TerminalSnapshot {
            val wrapped = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            wrapped.position(0)

            val cols = wrapped.int
            val rows = wrapped.int
            val cursorX = wrapped.int
            val cursorY = wrapped.int
            val isCursorVisible = wrapped.int == 1
            val defaultBgR = wrapped.int
            val defaultBgG = wrapped.int
            val defaultBgB = wrapped.int
            val defaultFgR = wrapped.int
            val defaultFgG = wrapped.int
            val defaultFgB = wrapped.int
            val extrasOffset = wrapped.int
            val viewportScrollY = wrapped.int
            val isSelectionDragHandledByApp = wrapped.int == 1

            val cellCount = cols * rows
            val expectedSize = (HEADER_I32_COUNT * 4) + (cellCount * CELL_SIZE_BYTES)
            require(buffer.capacity() >= expectedSize) {
                "Snapshot buffer too small: cap=${buffer.capacity()} expected=$expectedSize"
            }

            val cellDataLen = cellCount * CELL_SIZE_BYTES
            val cellBytes = ByteArray(cellDataLen)
            wrapped.get(cellBytes, 0, cellDataLen)

            val codepoints = IntArray(cellCount)
            val fgArgb = IntArray(cellCount)
            val bgArgb = IntArray(cellCount)
            val flags = ByteArray(cellCount)

            var off = 0
            for (i in 0 until cellCount) {
                codepoints[i] = (cellBytes[off].toInt() and 0xFF) or
                    ((cellBytes[off + 1].toInt() and 0xFF) shl 8) or
                    ((cellBytes[off + 2].toInt() and 0xFF) shl 16) or
                    ((cellBytes[off + 3].toInt() and 0xFF) shl 24)
                off += 4
                val fgR = cellBytes[off].toInt() and 0xFF
                off++
                val fgG = cellBytes[off].toInt() and 0xFF
                off++
                val fgB = cellBytes[off].toInt() and 0xFF
                off++
                val bgR = cellBytes[off].toInt() and 0xFF
                off++
                val bgG = cellBytes[off].toInt() and 0xFF
                off++
                val bgB = cellBytes[off].toInt() and 0xFF
                off++
                fgArgb[i] = packArgb(fgR, fgG, fgB)
                bgArgb[i] = packArgb(bgR, bgG, bgB)
                flags[i] = cellBytes[off]
                off++
            }

            val graphemeExtras: Map<Int, IntArray> =
                if (extrasOffset > 0 && extrasOffset < wrapped.capacity()) {
                    val extras = wrapped.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                    extras.position(extrasOffset)
                    if (extras.remaining() < 4) {
                        emptyMap()
                    } else {
                        val recordCount = extras.int
                        val parsed = HashMap<Int, IntArray>(recordCount.coerceAtLeast(0))
                        var isValid = true
                        for (record in 0 until recordCount) {
                            if (extras.remaining() < 8) {
                                isValid = false
                                break
                            }
                            val cellIndex = extras.int
                            val count = extras.int
                            if (cellIndex !in 0 until cellCount || count < 0 || extras.remaining() < count * 4) {
                                isValid = false
                                break
                            }
                            val cps = IntArray(count)
                            for (j in 0 until count) cps[j] = extras.int
                            parsed[cellIndex] = cps
                        }
                        if (isValid) parsed else emptyMap()
                    }
                } else {
                    emptyMap()
                }

            return TerminalSnapshot(
                cols = cols,
                rows = rows,
                cursorX = cursorX,
                cursorY = cursorY,
                isCursorVisible = isCursorVisible,
                defaultBgArgb = packArgb(defaultBgR, defaultBgG, defaultBgB),
                defaultFgArgb = packArgb(defaultFgR, defaultFgG, defaultFgB),
                codepoints = codepoints,
                fgArgb = fgArgb,
                bgArgb = bgArgb,
                flags = flags,
                graphemeExtras = graphemeExtras,
                viewportScrollY = viewportScrollY,
                isSelectionDragHandledByApp = isSelectionDragHandledByApp,
            )
        }
    }
}
