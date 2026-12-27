package dev.hridaya.kubenexus.presentation.portforward.sessions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.presentation.common.components.DetachedBottomSheet
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

private val SESSION_LIST_MAX_HEIGHT = 420.dp

/**
 * Global view of every port-forward tunnel tracked by the manager. Fully
 * stateless: hosts pass the hoisted [PortForwardSessionsUiState] plus a single
 * action sink and own sheet visibility.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PortForwardSessionsSheet(
    uiState: PortForwardSessionsUiState,
    onAction: (PortForwardSessionsUiAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DetachedBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        PortForwardSessionsSheetContent(
            uiState = uiState,
            onAction = onAction,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
internal fun PortForwardSessionsSheetContent(
    uiState: PortForwardSessionsUiState,
    onAction: (PortForwardSessionsUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        SheetHeader(activeCount = uiState.activeCount)

        Spacer(modifier = Modifier.height(12.dp))

        val rows = uiState.sessions
        if (rows.isEmpty()) {
            EmptySessionsView(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = SESSION_LIST_MAX_HEIGHT),
            ) {
                itemsIndexed(
                    items = rows,
                    key = { _, session -> session.localPort },
                    contentType = { _, _ -> "session" },
                ) { index, session ->
                    PortForwardSessionRow(
                        session = session,
                        index = index,
                        count = rows.size,
                        onAction = onAction,
                        modifier = Modifier.itemMotion(),
                    )
                }
            }
        }

        if (uiState.canStopAll) {
            Spacer(modifier = Modifier.height(16.dp))
            LargeActionButton(
                text = stringResource(R.string.portforward_stop_all_with_count, uiState.activeCount),
                onClick = { onAction(PortForwardSessionsUiAction.StopAllActive) },
                icon = AppIcons.Outlined.Stop,
                colors = ButtonDefaults.filledTonalButtonColors(),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun SheetHeader(activeCount: Int, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier,
    ) {
        if (activeCount > 0) {
            Text(
                text = "$activeCount",
                style = MaterialTheme.typography.displayMediumEmphasized,
                color = MaterialTheme.colorScheme.primary,
                // The line below the title says it in words.
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        Column {
            Text(
                text = stringResource(R.string.portforward_port_forwards),
                style = MaterialTheme.typography.headlineSmallEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = when (activeCount) {
                    0 -> stringResource(R.string.portforward_nothing_forwarded)
                    else -> pluralStringResource(R.plurals.portforward_tunnels_open_count, activeCount, activeCount)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptySessionsView(modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = AppIcons.Outlined.SettingsEthernet,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.portforward_no_active_port_forwards),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.portforward_start_one_from_a_service),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun PortForwardSessionsSheetContentPreview() {
    KubeNexusTheme {
        PortForwardSessionsSheetContent(
            uiState = PortForwardSessionsUiState(
                sessions = listOf(
                    ActivePortForwardSession(
                        handleId = "pf-a1",
                        namespace = "default",
                        serviceName = "nginx",
                        podName = "nginx-7d9f",
                        localPort = 8080,
                        remotePort = 80,
                        status = PortForwardSessionStatus.READY,
                    ),
                    ActivePortForwardSession(
                        handleId = "pf-b2",
                        namespace = "prod",
                        serviceName = "postgres",
                        podName = "postgres-0",
                        localPort = 5432,
                        remotePort = 5432,
                        status = PortForwardSessionStatus.STARTING,
                    ),
                    ActivePortForwardSession(
                        handleId = "pf-c3",
                        namespace = "dev",
                        serviceName = "redis",
                        podName = "redis-0",
                        localPort = 6379,
                        remotePort = 6379,
                        status = PortForwardSessionStatus.STOPPED,
                    ),
                ),
            ),
            onAction = {},
        )
    }
}
