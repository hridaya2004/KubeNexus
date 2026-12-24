package dev.hridaya.kubenexus.presentation.portforward

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionRow
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsUiAction

/** The tunnels opened to this object, listed on its detail page. */
@Composable
fun ForwardedPortsSection(
    forwards: List<ActivePortForwardSession>,
    onAction: (PortForwardSessionsUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(title = stringResource(R.string.portforward_forwarded_ports), modifier = modifier) {
        forwards.forEachIndexed { index, session ->
            key(session.localPort) {
                PortForwardSessionRow(
                    session = session,
                    index = index,
                    count = forwards.size,
                    onAction = onAction,
                    showTarget = false,
                )
            }
        }
    }
}
