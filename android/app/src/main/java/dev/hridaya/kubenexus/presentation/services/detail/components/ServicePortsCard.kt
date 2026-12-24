package dev.hridaya.kubenexus.presentation.services.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.Tag

/**
 * Port table rendered as "port to targetPort[:nodePort]/protocol" rows, the
 * same shorthand kubectl describe uses for service ports.
 */
@Composable
internal fun ServicePortsCard(
    ports: List<ServicePortDetail>,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(title = stringResource(R.string.services_ports), modifier = modifier) {
        SegmentedColumn(items = ports) { port -> ServicePortRow(port = port) }
    }
}

@Composable
private fun ServicePortRow(port: ServicePortDetail, modifier: Modifier = Modifier) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = port.port.toString(),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.services_to),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = buildString {
                append(port.targetPortName ?: port.targetPort)
                port.nodePort?.let { nodePort -> append(":$nodePort") }
                append("/")
                append(port.protocol.ifBlank { "TCP" })
            },
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f),
        )
        port.name?.let { name ->
            Tag(
                text = name,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
