package dev.hridaya.kubenexus.presentation.common

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

@Immutable
data class AppMessage(val text: UiText, val isLong: Boolean)

/**
 * Sends a message to the one snackbar host at the root of the app, so a message shown just
 * before a screen is left is not lost with that screen. Messages are buffered until the host
 * collects them.
 */
@Stable
class AppMessenger {
    private val channel = Channel<AppMessage>(Channel.BUFFERED)

    val messages: Flow<AppMessage> = channel.receiveAsFlow()

    /** Height in pixels of the snackbar on screen, or 0 without one. The host sets it. */
    var snackbarHeight by mutableIntStateOf(0)

    fun show(text: String, long: Boolean = false) = show(uiText(text), long)

    fun show(text: UiText, long: Boolean = false) {
        channel.trySend(AppMessage(text, long))
    }
}

val LocalAppMessenger = staticCompositionLocalOf { AppMessenger() }

/** Moves a floating action button up while a snackbar is under it. */
@Composable
fun Modifier.aboveSnackbar(): Modifier {
    val lift by animateIntAsState(
        targetValue = LocalAppMessenger.current.snackbarHeight,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "snackbar_lift",
    )
    return offset { IntOffset(x = 0, y = -lift) }
}
