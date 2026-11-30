package dev.hridaya.kubenexus.core.terminal

import java.nio.ByteBuffer

class GhosttyBridge {
    companion object {
        private val loadError: Throwable? = runCatching {
            System.loadLibrary("ghostty_jni")
        }.exceptionOrNull()
    }

    fun nativeStatus(): String {
        return if (loadError == null) {
            "loaded"
        } else {
            val message = loadError.message?.takeIf { it.isNotBlank() } ?: "unknown"
            "not loaded (${loadError::class.simpleName}: $message)"
        }
    }

    fun isLoaded(): Boolean = loadError == null

    external fun nativeVersion(): String
    external fun nativeCreate(cols: Int, rows: Int, maxScrollback: Int): Long
    external fun nativeDestroy(handle: Long)
    external fun nativeWriteRemote(handle: Long, data: ByteArray)
    external fun nativeResize(handle: Long, cols: Int, rows: Int, cellW: Int, cellH: Int)
    external fun nativeScroll(handle: Long, delta: Int, x: Float, y: Float)
    external fun nativeScrollToActive(handle: Long)
    external fun nativeSnapshot(handle: Long): ByteBuffer
    private external fun nativePollTitleBytes(handle: Long): ByteArray?
    private external fun nativePollPwdBytes(handle: Long): ByteArray?

    fun nativePollTitle(handle: Long): String? = nativePollTitleBytes(handle)?.decodeUtf8()

    fun nativePollPwd(handle: Long): String? = nativePollPwdBytes(handle)?.decodeUtf8()

    external fun nativePollClipboard(handle: Long): ByteArray?
    external fun nativeDrainBellCount(handle: Long): Int
    external fun nativeSetColorScheme(handle: Long, scheme: Int)
    external fun nativeSetDefaultColors(
        handle: Long,
        fgRgb: IntArray?,
        bgRgb: IntArray?,
        cursorRgb: IntArray?,
        paletteRgb: ByteArray?,
    )

    external fun nativeEncodeKey(
        handle: Long,
        key: Int,
        cp: Int,
        mods: Int,
        action: Int,
        utf8: String?
    ): ByteArray?

    external fun nativeEncodePaste(handle: Long, data: String): ByteArray?
    external fun nativeSetMouseEncodingSize(
        handle: Long,
        screenWidth: Int,
        screenHeight: Int,
        cellWidth: Int,
        cellHeight: Int,
        paddingTop: Int,
        paddingBottom: Int,
        paddingLeft: Int,
        paddingRight: Int,
    )

    external fun nativeEncodeMouse(
        handle: Long,
        action: Int,
        button: Int,
        mods: Int,
        x: Float,
        y: Float,
        anyButtonPressed: Boolean,
        trackLastCell: Boolean,
    ): ByteArray?

    external fun nativeEncodeFocus(handle: Long, focused: Boolean): ByteArray?
    external fun nativeDrainPtyWrites(handle: Long): ByteArray
    external fun nativeSnapshotImages(handle: Long): ByteBuffer
    external fun nativeIsImageLoading(handle: Long): Boolean
    private external fun nativeFormatSelectionRangeBytes(
        handle: Long,
        startCell: Int,
        endCell: Int
    ): ByteArray?

    private external fun nativeFormatSelectionScreenRangeBytes(
        handle: Long,
        startScreenCell: Int,
        endScreenCell: Int
    ): ByteArray?

    private external fun nativeSelectWordAtBytes(handle: Long, cellX: Int, cellY: Int): ByteArray?
    private external fun nativeSelectLineAtBytes(handle: Long, cellX: Int, cellY: Int): ByteArray?
    private external fun nativeSelectAllBytes(handle: Long): ByteArray?

    fun nativeFormatSelectionRange(handle: Long, startCell: Int, endCell: Int): String? =
        nativeFormatSelectionRangeBytes(handle, startCell, endCell)?.decodeUtf8()

    fun nativeFormatSelectionScreenRange(
        handle: Long,
        startScreenCell: Int,
        endScreenCell: Int
    ): String? =
        nativeFormatSelectionScreenRangeBytes(handle, startScreenCell, endScreenCell)?.decodeUtf8()

    fun nativeSelectWordAt(handle: Long, cellX: Int, cellY: Int): String? =
        nativeSelectWordAtBytes(handle, cellX, cellY)?.decodeUtf8()

    fun nativeSelectLineAt(handle: Long, cellX: Int, cellY: Int): String? =
        nativeSelectLineAtBytes(handle, cellX, cellY)?.decodeUtf8()

    fun nativeSelectAll(handle: Long): String? = nativeSelectAllBytes(handle)?.decodeUtf8()

    /** Terminal text is standard UTF-8, not JNI's modified UTF-8; malformed bytes become U+FFFD. */
    private fun ByteArray.decodeUtf8(): String = String(this, Charsets.UTF_8)
}
