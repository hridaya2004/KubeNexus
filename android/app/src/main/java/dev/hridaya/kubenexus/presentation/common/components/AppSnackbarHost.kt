package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import dev.hridaya.kubenexus.presentation.common.AppMessenger
import kotlinx.coroutines.flow.collectLatest

/** Shows [messenger]'s messages one at a time, the newest replacing the one on screen. */
@Composable
fun AppSnackbarHost(messenger: AppMessenger, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(messenger, resources) {
        messenger.messages.collectLatest { message ->
            hostState.showSnackbar(
                message = message.text.resolve(resources),
                duration = if (message.isLong) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        }
    }
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.onSizeChanged { messenger.snackbarHeight = it.height },
    )
}
