package dev.hridaya.kubenexus.core.terminal

import android.util.Log
import java.nio.ByteBuffer

class GhosttyBridge {
    companion object {
        private val isLibraryLoaded = runCatching { System.loadLibrary("ghostty_jni") }
            .onFailure { Log.e("KubeNexus/GhosttyBridge", "Could not load the terminal library", it) }
            .isSuccess
    }

    fun isLoaded(): Boolean = isLibraryLoaded

    external fun nativeCreate(cols: Int, rows: Int, maxScrollback: Int): Long
    external fun nativeDestroy(handle: Long)
    external fun nativeWriteRemote(handle: Long, data: ByteArray)
    external fun nativeResize(handle: Long, cols: Int, rows: Int, cellW: Int, cellH: Int)
    external fun nativeScroll(handle: Long, delta: Int, x: Float, y: Float)
    external fun nativeSnapshot(handle: Long): ByteBuffer

    external fun nativeEncodeKey(
        handle: Long,
        key: Int,
        cp: Int,
        mods: Int,
        action: Int,
        utf8: String?,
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

    external fun nativeDrainPtyWrites(handle: Long): ByteArray
}
