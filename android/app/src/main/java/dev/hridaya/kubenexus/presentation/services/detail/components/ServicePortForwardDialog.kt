package dev.hridaya.kubenexus.presentation.services.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.portforward.CloseWhenStarted
import dev.hridaya.kubenexus.presentation.portforward.LocalPortField
import dev.hridaya.kubenexus.presentation.portforward.PortForwardUiState
import dev.hridaya.kubenexus.presentation.portforward.defaultLocalPort
import dev.hridaya.kubenexus.presentation.portforward.validateLocalPort
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ServicePortForwardDialog(
    service: ServiceDetails,
    uiState: PortForwardUiState,
    onStart: (localPort: Int, servicePort: Int) -> Unit,
    onDismissError: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ports = service.ports
    val takenLocalPorts = uiState.takenLocalPorts
    var selectedPort by remember(ports) {
        mutableStateOf(ports.firstOrNull()?.port)
    }
    var localPortInput by remember(ports) {
        mutableStateOf(
            ports.firstOrNull()?.port?.let { defaultLocalPort(it, takenLocalPorts)?.toString() }
                .orEmpty(),
        )
    }

    CloseWhenStarted(uiState = uiState, onClose = onDismiss)

    LaunchedEffect(selectedPort) {
        selectedPort?.let { port ->
            localPortInput = defaultLocalPort(port, takenLocalPorts)?.toString().orEmpty()
        }
    }

    val localPortError = validateLocalPort(localPortInput, takenLocalPorts)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.services_port_forward),
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                ServicePortsSection(
                    ports = ports,
                    selectedPort = selectedPort,
                    onSelect = { port ->
                        selectedPort = port
                        onDismissError()
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))
                LocalPortField(
                    input = localPortInput,
                    errorMessage = localPortError?.text(),
                    onChange = {
                        localPortInput = it
                        onDismissError()
                    },
                )

                uiState.error?.let { message ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val port = selectedPort ?: return@TextButton
                    val local = localPortInput.trim().toIntOrNull() ?: return@TextButton
                    onStart(local, port)
                },
                enabled = selectedPort != null && localPortError == null && !uiState.isStarting,
                shapes = ButtonDefaults.shapes(),
            ) {
                if (uiState.isStarting) {
                    AppLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LocalContentColor.current,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(if (uiState.isStarting) R.string.services_starting else R.string.services_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_close))
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Composable
private fun ServicePortsSection(
    ports: List<ServicePortDetail>,
    selectedPort: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.services_service_ports),
            style = MaterialTheme.typography.titleSmall,
        )

        if (ports.isEmpty()) {
            Text(
                text = stringResource(R.string.services_this_service_declares_no_ports),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            return@Column
        }

        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            ports.forEachIndexed { index, port ->
                val isSelected = port.port == selectedPort
                val targetText = if (port.targetPort > 0 && port.targetPort != port.port) {
                    stringResource(R.string.services_port_to_target, port.port, port.targetPort, port.protocol)
                } else {
                    "${port.port}/${port.protocol}"
                }
                SegmentedListItem(
                    selected = isSelected,
                    onClick = { onSelect(port.port) },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = ports.size),
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                    leadingContent = { RadioButton(selected = isSelected, onClick = null) },
                    supportingContent = port.name?.let { name -> { Text(name) } },
                ) {
                    Text(text = targetText, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ServicePortForwardDialogPreview() {
    KubeNexusTheme {
        ServicePortForwardDialog(
            service = ServiceDetails(
                name = "web-frontend",
                namespace = "default",
                creationTimestampMillis = System.currentTimeMillis(),
                type = "ClusterIP",
                clusterIP = "10.96.0.42",
                clusterIPs = listOf("10.96.0.42"),
                externalIPs = emptyList(),
                selector = mapOf("app" to "web"),
                ports = listOf(
                    ServicePortDetail(
                        port = 80,
                        targetPort = 8080,
                        nodePort = null,
                        protocol = "TCP",
                        name = "http",
                    ),
                    ServicePortDetail(
                        port = 443,
                        targetPort = 8443,
                        nodePort = null,
                        protocol = "TCP",
                        name = "https",
                    ),
                ),
                labels = mapOf("app" to "web"),
                annotations = emptyMap(),
            ),
            uiState = PortForwardUiState(),
            onStart = { _, _ -> },
            onDismissError = {},
            onDismiss = {},
        )
    }
}
