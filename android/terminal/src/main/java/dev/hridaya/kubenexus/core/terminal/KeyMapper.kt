package dev.hridaya.kubenexus.core.terminal

import android.view.KeyEvent

object KeyMapper {
    fun map(keyCode: Int, codepoint: Int, metaState: Int): MappedKey? {
        val mods = translateMods(metaState)
        val mapped = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> MappedKey(
                key = GhosttyKey.ARROW_UP,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_DPAD_DOWN -> MappedKey(
                key = GhosttyKey.ARROW_DOWN,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_DPAD_LEFT -> MappedKey(
                key = GhosttyKey.ARROW_LEFT,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_DPAD_RIGHT -> MappedKey(
                key = GhosttyKey.ARROW_RIGHT,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_PAGE_UP -> MappedKey(
                key = GhosttyKey.PAGE_UP,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_PAGE_DOWN -> MappedKey(
                key = GhosttyKey.PAGE_DOWN,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_MOVE_HOME -> MappedKey(
                key = GhosttyKey.HOME,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_MOVE_END -> MappedKey(key = GhosttyKey.END, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_INSERT -> MappedKey(
                key = GhosttyKey.INSERT,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_FORWARD_DEL -> MappedKey(
                key = GhosttyKey.DELETE,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_DEL -> MappedKey(
                key = GhosttyKey.BACKSPACE,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_TAB -> MappedKey(key = GhosttyKey.TAB, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_ESCAPE -> MappedKey(
                key = GhosttyKey.ESCAPE,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_ENTER -> MappedKey(key = GhosttyKey.ENTER, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_SPACE -> MappedKey(key = GhosttyKey.SPACE, codepoint = 0, mods = mods)

            KeyEvent.KEYCODE_F1 -> MappedKey(key = GhosttyKey.F1, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F2 -> MappedKey(key = GhosttyKey.F2, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F3 -> MappedKey(key = GhosttyKey.F3, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F4 -> MappedKey(key = GhosttyKey.F4, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F5 -> MappedKey(key = GhosttyKey.F5, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F6 -> MappedKey(key = GhosttyKey.F6, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F7 -> MappedKey(key = GhosttyKey.F7, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F8 -> MappedKey(key = GhosttyKey.F8, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F9 -> MappedKey(key = GhosttyKey.F9, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F10 -> MappedKey(key = GhosttyKey.F10, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F11 -> MappedKey(key = GhosttyKey.F11, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F12 -> MappedKey(key = GhosttyKey.F12, codepoint = 0, mods = mods)

            KeyEvent.KEYCODE_A -> MappedKey(key = GhosttyKey.KEY_A, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_B -> MappedKey(key = GhosttyKey.KEY_B, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_C -> MappedKey(key = GhosttyKey.KEY_C, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_D -> MappedKey(key = GhosttyKey.KEY_D, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_E -> MappedKey(key = GhosttyKey.KEY_E, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_F -> MappedKey(key = GhosttyKey.KEY_F, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_G -> MappedKey(key = GhosttyKey.KEY_G, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_H -> MappedKey(key = GhosttyKey.KEY_H, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_I -> MappedKey(key = GhosttyKey.KEY_I, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_J -> MappedKey(key = GhosttyKey.KEY_J, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_K -> MappedKey(key = GhosttyKey.KEY_K, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_L -> MappedKey(key = GhosttyKey.KEY_L, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_M -> MappedKey(key = GhosttyKey.KEY_M, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_N -> MappedKey(key = GhosttyKey.KEY_N, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_O -> MappedKey(key = GhosttyKey.KEY_O, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_P -> MappedKey(key = GhosttyKey.KEY_P, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_Q -> MappedKey(key = GhosttyKey.KEY_Q, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_R -> MappedKey(key = GhosttyKey.KEY_R, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_S -> MappedKey(key = GhosttyKey.KEY_S, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_T -> MappedKey(key = GhosttyKey.KEY_T, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_U -> MappedKey(key = GhosttyKey.KEY_U, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_V -> MappedKey(key = GhosttyKey.KEY_V, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_W -> MappedKey(key = GhosttyKey.KEY_W, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_X -> MappedKey(key = GhosttyKey.KEY_X, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_Y -> MappedKey(key = GhosttyKey.KEY_Y, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_Z -> MappedKey(key = GhosttyKey.KEY_Z, codepoint = 0, mods = mods)

            KeyEvent.KEYCODE_0 -> MappedKey(key = GhosttyKey.DIGIT_0, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_1 -> MappedKey(key = GhosttyKey.DIGIT_1, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_2 -> MappedKey(key = GhosttyKey.DIGIT_2, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_3 -> MappedKey(key = GhosttyKey.DIGIT_3, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_4 -> MappedKey(key = GhosttyKey.DIGIT_4, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_5 -> MappedKey(key = GhosttyKey.DIGIT_5, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_6 -> MappedKey(key = GhosttyKey.DIGIT_6, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_7 -> MappedKey(key = GhosttyKey.DIGIT_7, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_8 -> MappedKey(key = GhosttyKey.DIGIT_8, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_9 -> MappedKey(key = GhosttyKey.DIGIT_9, codepoint = 0, mods = mods)

            KeyEvent.KEYCODE_GRAVE -> MappedKey(
                key = GhosttyKey.BACKQUOTE,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_MINUS -> MappedKey(key = GhosttyKey.MINUS, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_EQUALS -> MappedKey(key = GhosttyKey.EQUAL, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_LEFT_BRACKET -> MappedKey(
                key = GhosttyKey.BRACKET_LEFT,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_RIGHT_BRACKET -> MappedKey(
                key = GhosttyKey.BRACKET_RIGHT,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_BACKSLASH -> MappedKey(
                key = GhosttyKey.BACKSLASH,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_SEMICOLON -> MappedKey(
                key = GhosttyKey.SEMICOLON,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_APOSTROPHE -> MappedKey(
                key = GhosttyKey.QUOTE,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_COMMA -> MappedKey(key = GhosttyKey.COMMA, codepoint = 0, mods = mods)
            KeyEvent.KEYCODE_PERIOD -> MappedKey(
                key = GhosttyKey.PERIOD,
                codepoint = 0,
                mods = mods,
            )

            KeyEvent.KEYCODE_SLASH -> MappedKey(key = GhosttyKey.SLASH, codepoint = 0, mods = mods)

            else -> {
                if (codepoint == 0) return null
                MappedKey(key = 0, codepoint = codepoint, mods = mods)
            }
        }

        if (mapped.codepoint != 0) return mapped.copy(charCode = codepoint)
        val unshiftedCodepoint = unshiftedCodepointFor(keyCode)
        return if (unshiftedCodepoint != 0) {
            mapped.copy(codepoint = unshiftedCodepoint, charCode = codepoint)
        } else {
            mapped.copy(charCode = codepoint)
        }
    }

    private fun unshiftedCodepointFor(keyCode: Int): Int = when (keyCode) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z ->
            'a'.code + (keyCode - KeyEvent.KEYCODE_A)

        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ->
            '0'.code + (keyCode - KeyEvent.KEYCODE_0)

        KeyEvent.KEYCODE_SPACE -> ' '.code
        KeyEvent.KEYCODE_GRAVE -> '`'.code
        KeyEvent.KEYCODE_MINUS -> '-'.code
        KeyEvent.KEYCODE_EQUALS -> '='.code
        KeyEvent.KEYCODE_LEFT_BRACKET -> '['.code
        KeyEvent.KEYCODE_RIGHT_BRACKET -> ']'.code
        KeyEvent.KEYCODE_BACKSLASH -> '\\'.code
        KeyEvent.KEYCODE_SEMICOLON -> ';'.code
        KeyEvent.KEYCODE_APOSTROPHE -> '\''.code
        KeyEvent.KEYCODE_COMMA -> ','.code
        KeyEvent.KEYCODE_PERIOD -> '.'.code
        KeyEvent.KEYCODE_SLASH -> '/'.code
        else -> 0
    }

    private fun translateMods(metaState: Int): Int {
        var mods = 0
        if (metaState and KeyEvent.META_SHIFT_ON != 0) mods = mods or (1 shl 0)
        if (metaState and KeyEvent.META_CTRL_ON != 0) mods = mods or (1 shl 1)
        if (metaState and KeyEvent.META_ALT_ON != 0) mods = mods or (1 shl 2)
        if (metaState and KeyEvent.META_META_ON != 0) mods = mods or (1 shl 3)
        return mods
    }
}

data class MappedKey(
    val key: Int,
    val codepoint: Int,
    val mods: Int,
    val charCode: Int = 0,
)
