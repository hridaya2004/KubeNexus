package dev.hridaya.kubenexus.presentation.clusters.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.NodeInfo
import dev.hridaya.kubenexus.presentation.clusters.ClusterInfoUiState
import dev.hridaya.kubenexus.presentation.clusters.usageStats
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.DetachedBottomSheet
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.formatBytes
import dev.hridaya.kubenexus.presentation.common.formatCores
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.statusColors

/** Nodes of one cluster with their live CPU, memory and pod usage, like `kubectl top nodes`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClusterInfoSheet(
    state: ClusterInfoUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    DetachedBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        ClusterInfoContent(
            state = state,
            // The sheet grows to fit what loaded instead of jumping to its new height. While it is
            // still opening it does so itself, and a height that changes every frame would restart
            // that animation every frame, holding the sheet still.
            modifier = if (sheetState.isAnimationRunning) {
                Modifier
            } else {
                Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            },
        )
    }
}

@Composable
internal fun ClusterInfoContent(state: ClusterInfoUiState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = state.cluster.name,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
        val info = state.info
        when {
            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) { AppLoadingIndicator() }

            info == null -> Text(
                text = state.error ?: stringResource(R.string.clusters_could_not_load_cluster_information),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 24.dp),
            )

            info.nodes.isEmpty() -> Text(
                text = stringResource(R.string.clusters_this_cluster_reports_no_nodes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 24.dp),
            )

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 16.dp),
            ) {
                item(key = "summary", contentType = "summary") {
                    Box(Modifier.itemMotion()) {
                        ClusterSummary(info)
                    }
                }
                if (!info.hasMetrics) {
                    item(key = "no-metrics", contentType = "no-metrics") {
                        Box(Modifier.itemMotion()) {
                            Text(
                                text = stringResource(R.string.clusters_usage_unavailable_cant_reach_a),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(info.nodes, key = { it.name }, contentType = { "node" }) {
                    Box(Modifier.itemMotion()) {
                        NodeCard(it)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClusterSummary(info: ClusterInfo) {
    val nodes = info.nodes
    val ready = nodes.count { it.isReady }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = pluralStringResource(R.plurals.clusters_nodes_ready_count, nodes.size, nodes.size, ready),
                style = MaterialTheme.typography.titleMedium,
            )
            info.usageStats().forEach { UsageBar(stringResource(it.label), it.fraction, it.detail.text()) }
        }
    }
}

@Composable
private fun NodeCard(node: NodeInfo) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = node.name,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (node.isReady) {
                    Tag(
                        stringResource(R.string.common_ready),
                        statusColors.successContainer,
                        statusColors.onSuccessContainer,
                    )
                } else {
                    Tag(
                        stringResource(R.string.clusters_not_ready),
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                if (!node.isSchedulable) {
                    Tag(
                        stringResource(R.string.clusters_cordoned),
                        statusColors.warningContainer,
                        statusColors.onWarningContainer,
                    )
                }
                node.pressures.forEach {
                    Tag(it, statusColors.warningContainer, statusColors.onWarningContainer)
                }
                node.roles.forEach {
                    Tag(
                        it,
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val cpuUsed = node.cpuUsageCores
            val cpuTotal = node.cpuAllocatableCores
            if (cpuUsed != null && cpuTotal != null && cpuTotal > 0) {
                UsageBar(
                    stringResource(R.string.common_cpu),
                    (cpuUsed / cpuTotal).toFloat(),
                    stringResource(R.string.clusters_used_of_total, formatCores(cpuUsed), formatCores(cpuTotal)),
                )
            }
            val memUsed = node.memoryUsageBytes
            val memTotal = node.memoryAllocatableBytes
            if (memUsed != null && memTotal != null && memTotal > 0) {
                UsageBar(
                    stringResource(R.string.common_memory),
                    (memUsed.toDouble() / memTotal).toFloat(),
                    stringResource(R.string.clusters_used_of_total, formatBytes(memUsed), formatBytes(memTotal)),
                )
            }
            val pods = node.podCount
            val capacity = node.podCapacity
            if (pods != null && capacity != null && capacity > 0) {
                UsageBar(
                    stringResource(R.string.common_pods),
                    pods.toFloat() / capacity,
                    stringResource(R.string.clusters_used_of_total, pods, capacity),
                )
            }
            Text(
                text = listOf(
                    node.kubeletVersion,
                    node.osImage,
                    node.containerRuntime,
                    node.architecture,
                    node.internalIp,
                ).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun UsageBar(label: String, fraction: Float, detail: String) {
    val clamped = fraction.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = "$detail · ${(clamped * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { clamped },
            trackColor = LocalContentColor.current.copy(alpha = 0.2f),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ClusterInfoContentPreview() {
    KubeNexusTheme {
        ClusterInfoContent(
            ClusterInfoUiState(
                cluster = Cluster(
                    id = "1",
                    name = "production",
                    serverUrl = "https://k8s.example.com:6443",
                    contextName = "prod",
                    userName = "admin",
                    namespace = "default",
                ),
                isLoading = false,
                info = ClusterInfo(
                    nodes = listOf(
                        NodeInfo(
                            name = "cp-1",
                            roles = listOf("control-plane"),
                            isReady = true,
                            isSchedulable = true,
                            pressures = emptyList(),
                            kubeletVersion = "v1.30.0",
                            osImage = "Ubuntu 24.04",
                            containerRuntime = "containerd://1.7.2",
                            architecture = "arm64",
                            internalIp = "10.0.0.1",
                            cpuUsageCores = 0.98,
                            cpuAllocatableCores = 3.92,
                            memoryUsageBytes = 3L shl 30,
                            memoryAllocatableBytes = 7L shl 30,
                            podCount = 12,
                            podCapacity = 110,
                        ),
                    ),
                    hasMetrics = true,
                ),
            ),
        )
    }
}
