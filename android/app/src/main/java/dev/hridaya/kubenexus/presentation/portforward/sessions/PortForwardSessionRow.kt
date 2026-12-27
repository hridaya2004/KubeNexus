package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.presentation.portforward.PortForwardListItem
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.launch

/**
 * One tunnel. Swiping it either way reveals Stop and Open while it is live, or Dismiss once
 * it has stopped. [showTarget] names the service it goes to.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PortForwardSessionRow(
    session: ActivePortForwardSession,
    index: Int,
    count: Int,
    onAction: (PortForwardSessionsUiAction) -> Unit,
    modifier: Modifier = Modifier,
    showTarget: Boolean = true,
) {
    val remove = {
        onAction(
            if (session.isStopped) {
                PortForwardSessionsUiAction.Dismiss(session.handleId)
            } else {
                PortForwardSessionsUiAction.Stop(session.handleId)
            },
        )
    }
    val reveal = remember { AnchoredDraggableState(RevealValue.Closed) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val canOpen = session.status == PortForwardSessionStatus.READY
    val open = { uriHandler.openUri("http://127.0.0.1:${session.localPort}") }
    fun close() {
        scope.launch { reveal.animateTo(RevealValue.Closed) }
    }

    val removeLabel = stringResource(if (session.isStopped) R.string.portforward_dismiss else R.string.portforward_stop)
    val openLabel = stringResource(R.string.portforward_open_in_browser)
    val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    SwipeToReveal(
        state = reveal,
        actionCount = if (canOpen) 2 else 1,
        onFullSwipe = remove,
        modifier = modifier,
        actions = {
            if (canOpen) {
                FilledTonalIconButton(
                    onClick = {
                        open()
                        close()
                    },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        AppIcons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = openLabel,
                    )
                }
            }
            FilledIconButton(
                onClick = {
                    remove()
                    close()
                },
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    if (session.isStopped) AppIcons.Outlined.Close else AppIcons.Outlined.Stop,
                    contentDescription = removeLabel,
                )
            }
        },
    ) { revealed ->
        PortForwardListItem(
            session = session,
            onRestart = { onAction(PortForwardSessionsUiAction.Restart(session.handleId)) },
            shapes = if (revealed) shapes.copy(shape = MaterialTheme.shapes.large) else shapes,
            modifier = Modifier.semantics {
                customActions = listOfNotNull(
                    if (canOpen) {
                        CustomAccessibilityAction(openLabel) {
                            open()
                            true
                        }
                    } else {
                        null
                    },
                    CustomAccessibilityAction(removeLabel) {
                        remove()
                        true
                    },
                )
            },
            overline = if (showTarget) {
                stringResource(R.string.portforward_service, session.namespace, session.serviceName)
            } else {
                null
            },
        )
    }
}
