package dev.hridaya.kubenexus.core.terminal

import android.view.KeyEvent

object KeyMapper {
    private val KEYS = mapOf(
        KeyEvent.KEYCODE_DPAD_UP to GhosttyKey.ARROW_UP,
        KeyEvent.KEYCODE_DPAD_DOWN to GhosttyKey.ARROW_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT to GhosttyKey.ARROW_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT to GhosttyKey.ARROW_RIGHT,
        KeyEvent.KEYCODE_PAGE_UP to GhosttyKey.PAGE_UP,
        KeyEvent.KEYCODE_PAGE_DOWN to GhosttyKey.PAGE_DOWN,
        KeyEvent.KEYCODE_MOVE_HOME to GhosttyKey.HOME,
        KeyEvent.KEYCODE_MOVE_END to GhosttyKey.END,
        KeyEvent.KEYCODE_INSERT to GhosttyKey.INSERT,
        KeyEvent.KEYCODE_FORWARD_DEL to GhosttyKey.DELETE,
        KeyEvent.KEYCODE_DEL to GhosttyKey.BACKSPACE,
        KeyEvent.KEYCODE_TAB to GhosttyKey.TAB,
        KeyEvent.KEYCODE_ESCAPE to GhosttyKey.ESCAPE,
        KeyEvent.KEYCODE_ENTER to GhosttyKey.ENTER,
        KeyEvent.KEYCODE_SPACE to GhosttyKey.SPACE,
        KeyEvent.KEYCODE_F1 to GhosttyKey.F1,
        KeyEvent.KEYCODE_F2 to GhosttyKey.F2,
        KeyEvent.KEYCODE_F3 to GhosttyKey.F3,
        KeyEvent.KEYCODE_F4 to GhosttyKey.F4,
        KeyEvent.KEYCODE_F5 to GhosttyKey.F5,
        KeyEvent.KEYCODE_F6 to GhosttyKey.F6,
        KeyEvent.KEYCODE_F7 to GhosttyKey.F7,
        KeyEvent.KEYCODE_F8 to GhosttyKey.F8,
        KeyEvent.KEYCODE_F9 to GhosttyKey.F9,
        KeyEvent.KEYCODE_F10 to GhosttyKey.F10,
        KeyEvent.KEYCODE_F11 to GhosttyKey.F11,
        KeyEvent.KEYCODE_F12 to GhosttyKey.F12,
        KeyEvent.KEYCODE_A to GhosttyKey.KEY_A,
        KeyEvent.KEYCODE_B to GhosttyKey.KEY_B,
        KeyEvent.KEYCODE_C to GhosttyKey.KEY_C,
        KeyEvent.KEYCODE_D to GhosttyKey.KEY_D,
        KeyEvent.KEYCODE_E to GhosttyKey.KEY_E,
        KeyEvent.KEYCODE_F to GhosttyKey.KEY_F,
        KeyEvent.KEYCODE_G to GhosttyKey.KEY_G,
        KeyEvent.KEYCODE_H to GhosttyKey.KEY_H,
        KeyEvent.KEYCODE_I to GhosttyKey.KEY_I,
        KeyEvent.KEYCODE_J to GhosttyKey.KEY_J,
        KeyEvent.KEYCODE_K to GhosttyKey.KEY_K,
        KeyEvent.KEYCODE_L to GhosttyKey.KEY_L,
        KeyEvent.KEYCODE_M to GhosttyKey.KEY_M,
        KeyEvent.KEYCODE_N to GhosttyKey.KEY_N,
        KeyEvent.KEYCODE_O to GhosttyKey.KEY_O,
        KeyEvent.KEYCODE_P to GhosttyKey.KEY_P,
        KeyEvent.KEYCODE_Q to GhosttyKey.KEY_Q,
        KeyEvent.KEYCODE_R to GhosttyKey.KEY_R,
        KeyEvent.KEYCODE_S to GhosttyKey.KEY_S,
        KeyEvent.KEYCODE_T to GhosttyKey.KEY_T,
        KeyEvent.KEYCODE_U to GhosttyKey.KEY_U,
        KeyEvent.KEYCODE_V to GhosttyKey.KEY_V,
        KeyEvent.KEYCODE_W to GhosttyKey.KEY_W,
        KeyEvent.KEYCODE_X to GhosttyKey.KEY_X,
        KeyEvent.KEYCODE_Y to GhosttyKey.KEY_Y,
        KeyEvent.KEYCODE_Z to GhosttyKey.KEY_Z,
        KeyEvent.KEYCODE_0 to GhosttyKey.DIGIT_0,
        KeyEvent.KEYCODE_1 to GhosttyKey.DIGIT_1,
        KeyEvent.KEYCODE_2 to GhosttyKey.DIGIT_2,
        KeyEvent.KEYCODE_3 to GhosttyKey.DIGIT_3,
        KeyEvent.KEYCODE_4 to GhosttyKey.DIGIT_4,
        KeyEvent.KEYCODE_5 to GhosttyKey.DIGIT_5,
        KeyEvent.KEYCODE_6 to GhosttyKey.DIGIT_6,
        KeyEvent.KEYCODE_7 to GhosttyKey.DIGIT_7,
        KeyEvent.KEYCODE_8 to GhosttyKey.DIGIT_8,
        KeyEvent.KEYCODE_9 to GhosttyKey.DIGIT_9,
        KeyEvent.KEYCODE_GRAVE to GhosttyKey.BACKQUOTE,
        KeyEvent.KEYCODE_MINUS to GhosttyKey.MINUS,
        KeyEvent.KEYCODE_EQUALS to GhosttyKey.EQUAL,
        KeyEvent.KEYCODE_LEFT_BRACKET to GhosttyKey.BRACKET_LEFT,
        KeyEvent.KEYCODE_RIGHT_BRACKET to GhosttyKey.BRACKET_RIGHT,
        KeyEvent.KEYCODE_BACKSLASH to GhosttyKey.BACKSLASH,
        KeyEvent.KEYCODE_SEMICOLON to GhosttyKey.SEMICOLON,
        KeyEvent.KEYCODE_APOSTROPHE to GhosttyKey.QUOTE,
        KeyEvent.KEYCODE_COMMA to GhosttyKey.COMMA,
        KeyEvent.KEYCODE_PERIOD to GhosttyKey.PERIOD,
        KeyEvent.KEYCODE_SLASH to GhosttyKey.SLASH,
    )

    /** Modifier bits as Ghostty takes them. */
    private const val MOD_SHIFT = 0x1
    private const val MOD_CTRL = 0x2
    private const val MOD_ALT = 0x4
    private const val MOD_SUPER = 0x8

    fun map(keyCode: Int, codepoint: Int, metaState: Int): MappedKey? {
        val mods = translateMods(metaState)
        val key = KEYS[keyCode]
        return when {
            key != null -> MappedKey(key, unshiftedCodepointFor(keyCode), mods, charCode = codepoint)
            codepoint != 0 -> MappedKey(key = 0, codepoint, mods, charCode = codepoint)
            else -> null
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
        if (metaState and KeyEvent.META_SHIFT_ON != 0) mods = mods or MOD_SHIFT
        if (metaState and KeyEvent.META_CTRL_ON != 0) mods = mods or MOD_CTRL
        if (metaState and KeyEvent.META_ALT_ON != 0) mods = mods or MOD_ALT
        if (metaState and KeyEvent.META_META_ON != 0) mods = mods or MOD_SUPER
        return mods
    }
}

data class MappedKey(
    val key: Int,
    val codepoint: Int,
    val mods: Int,
    val charCode: Int,
)
