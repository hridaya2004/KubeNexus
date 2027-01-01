package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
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
    ) { data ->
        SwipeToDismissBox(
            state = rememberSwipeToDismissBoxState(),
            backgroundContent = {},
            onDismiss = { data.dismiss() },
        ) {
            Snackbar(
                modifier = Modifier.padding(16.dp),
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(
                    text = data.visuals.message,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }
}
