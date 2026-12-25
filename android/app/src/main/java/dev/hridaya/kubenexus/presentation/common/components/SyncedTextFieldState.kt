package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A [TextFieldState] that mirrors [value] and reports edits to [onValueChange], whose owner is
 * expected to take every edit. A [value] the field did not report itself replaces its text.
 */
@Composable
fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    // Not saveable: the owner of value restores it, and it may be a secret or too big for a Bundle.
    val state = remember { TextFieldState(value) }
    val edits = remember { ReportedEdits(value) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (edits.report(text)) currentOnValueChange(text)
        }
    }
    LaunchedEffect(value) {
        if (edits.replaces(value, state.text.toString())) state.setTextAndPlaceCursorAtEnd(value)
    }
    return state
}

/** Tells a value set from outside from a late echo of an edit, which must not undo newer typing. */
internal class ReportedEdits(private var last: String) {

    private val awaitingEcho = ArrayDeque<String>()

    /** Whether the owner has yet to hear of [text]. */
    fun report(text: String): Boolean {
        if (text == last) return false
        last = text
        awaitingEcho += text
        return true
    }

    /** Whether the owner's [value] should replace the [shown] text. */
    fun replaces(value: String, shown: String): Boolean {
        val echoed = awaitingEcho.indexOf(value)
        if (value != shown && echoed >= 0) {
            repeat(echoed + 1) { awaitingEcho.removeFirst() }
            return false
        }
        awaitingEcho.clear()
        last = value
        return value != shown
    }
}
