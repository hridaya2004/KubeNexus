package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.hridaya.kubenexus.presentation.common.AppMessenger
import kotlinx.coroutines.flow.collectLatest

/** Shows [messenger]'s messages one at a time, the newest replacing the one on screen. */
@Composable
fun AppSnackbarHost(messenger: AppMessenger, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    LaunchedEffect(messenger) {
        messenger.messages.collectLatest { message ->
            hostState.showSnackbar(
                message = message.text,
                duration = if (message.long) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        }
    }
    SnackbarHost(hostState = hostState, modifier = modifier)
}
