package dev.hridaya.kubenexus.presentation.pods.components.terminal

import android.view.KeyEvent

/**
 * The on-screen CTRL and ALT keys are one-shot modifiers, like sticky keys: they apply to the
 * next key or character and then release.
 */
internal data class TerminalModifiers(val hasCtrl: Boolean = false, val hasAlt: Boolean = false) {
    val hasAny: Boolean get() = hasCtrl || hasAlt

    /** Android meta state for the key encoder. */
    val metaState: Int
        get() = (if (hasCtrl) KeyEvent.META_CTRL_ON else 0) or (if (hasAlt) KeyEvent.META_ALT_ON else 0)

    /**
     * The bytes a terminal sends for [char] with these modifiers: CTRL maps it to its control
     * code (Ctrl+C is 0x03, Ctrl+[ is ESC), ALT prefixes ESC.
     */
    fun apply(char: Char): String {
        val base = if (hasCtrl) controlCode(char)?.toString() ?: char.toString() else char.toString()
        return if (hasAlt) "\u001B$base" else base
    }

    companion object {
        fun controlCode(char: Char): Char? = when (val upper = char.uppercaseChar()) {
            in '@'..'_' -> (upper.code - 0x40).toChar()
            ' ' -> '\u0000'
            '?' -> '\u007F'
            else -> null
        }
    }
}

/**
 * The keystrokes that turn [old] into [new] at the end of a terminal line: a DEL for each
 * character after their common prefix, then the text that replaces them.
 */
internal fun keystrokesFor(old: String, new: String): String {
    val common = old.commonPrefixWith(new).length
    return "\u007F".repeat(old.codePointCount(common, old.length)) + new.substring(common)
}
