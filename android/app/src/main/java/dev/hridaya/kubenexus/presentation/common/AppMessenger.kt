package dev.hridaya.kubenexus.presentation.common

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

@Immutable
data class AppMessage(val text: String, val long: Boolean)

/**
 * Sends a message to the one snackbar host at the root of the app, so a message shown just
 * before a screen is left is not lost with that screen. Messages are buffered until the host
 * collects them.
 */
@Stable
class AppMessenger {
    private val channel = Channel<AppMessage>(Channel.BUFFERED)

    val messages: Flow<AppMessage> = channel.receiveAsFlow()

    fun show(text: String, long: Boolean = false) {
        channel.trySend(AppMessage(text, long))
    }
}

val LocalAppMessenger = staticCompositionLocalOf { AppMessenger() }
