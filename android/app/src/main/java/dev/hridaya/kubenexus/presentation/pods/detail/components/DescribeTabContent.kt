package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.ContainerDetail
import dev.hridaya.kubenexus.domain.resources.PodConditionDetail
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.presentation.common.components.ConditionRow
import dev.hridaya.kubenexus.presentation.common.components.DeleteResourceButton
import dev.hridaya.kubenexus.presentation.common.components.MetadataEntriesCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun DescribeTabContent(
    details: PodDetails,
    uiState: PodDetailUiState,
    onAction: (PodDetailUiAction) -> Unit,
    onNavigateToLogs: (String) -> Unit,
    onNavigateToTerminal: (String) -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 16.dp + bottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "status", contentType = "status") {
            Box(Modifier.itemMotion()) {
                PodStatusCard(details = details)
            }
        }

        if (uiState.isConnected) {
            item(key = "metrics", contentType = "metrics") {
                Box(Modifier.itemMotion()) {
                    PodMetricsSection(
                        samples = uiState.metricsSamples,
                        selectedRange = uiState.metricsRange,
                        isLoading = uiState.isLoadingMetrics,
                        onSelectRange = { onAction(PodDetailUiAction.SelectMetricsRange(it)) },
                    )
                }
            }
        }

        if (details.initContainers.isNotEmpty()) {
            item(key = "init-containers", contentType = "init-containers") {
                ContainersSection(
                    title = stringResource(R.string.pods_init_containers_with_count, details.initContainers.size),
                    containers = details.initContainers,
                    isInit = true,
                    isConnected = uiState.isConnected,
                    onNavigateToLogs = onNavigateToLogs,
                    onNavigateToTerminal = onNavigateToTerminal,
                    modifier = Modifier.itemMotion(),
                )
            }
        }

        item(key = "containers", contentType = "containers") {
            ContainersSection(
                title = stringResource(R.string.pods_containers_with_count, details.containers.size),
                containers = details.containers,
                isInit = false,
                isConnected = uiState.isConnected,
                onNavigateToLogs = onNavigateToLogs,
                onNavigateToTerminal = onNavigateToTerminal,
                modifier = Modifier.itemMotion(),
            )
        }

        if (details.conditions.isNotEmpty()) {
            item(key = "conditions", contentType = "conditions") {
                SegmentedListSection(
                    title = stringResource(R.string.common_conditions),
                    modifier = Modifier.itemMotion(),
                ) {
                    SegmentedColumn(items = details.conditions) {
                        ConditionRow(it.type, it.status, it.reason, it.lastTransitionMillis)
                    }
                }
            }
        }

        val events = details.events
        if (events == null || events.isNotEmpty()) {
            item(key = "events", contentType = "events") {
                SegmentedListSection(title = stringResource(R.string.common_events), modifier = Modifier.itemMotion()) {
                    if (events == null) Text(stringResource(R.string.resources_couldnt_load))
                    events?.forEachIndexed { index, event ->
                        EventCard(event, shape = segmentedShape(index, events.size))
                    }
                }
            }
        }

        if (details.volumes.isNotEmpty()) {
            item(key = "volumes", contentType = "volumes") {
                SegmentedListSection(
                    title = stringResource(R.string.pods_volumes_with_count, details.volumes.size),
                    modifier = Modifier.itemMotion(),
                ) {
                    VolumesCard(volumes = details.volumes)
                }
            }
        }

        if (details.labels.isNotEmpty()) {
            item(key = "labels", contentType = "labels") {
                SegmentedListSection(title = stringResource(R.string.common_labels), modifier = Modifier.itemMotion()) {
                    MetadataEntriesCard(details.labels)
                }
            }
        }

        if (details.annotations.isNotEmpty()) {
            item(key = "annotations", contentType = "annotations") {
                SegmentedListSection(
                    title = stringResource(R.string.common_annotations),
                    modifier = Modifier.itemMotion(),
                ) {
                    MetadataEntriesCard(details.annotations)
                }
            }
        }

        item(key = "delete", contentType = "delete") {
            Box(Modifier.itemMotion()) {
                DeleteResourceButton(
                    text = stringResource(R.string.pods_delete_pod),
                    onClick = { onAction(PodDetailUiAction.ShowDeleteDialog(true)) },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ContainersSection(
    title: String,
    containers: List<ContainerDetail>,
    isInit: Boolean,
    isConnected: Boolean,
    onNavigateToLogs: (String) -> Unit,
    onNavigateToTerminal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(title = title, modifier = modifier) {
        containers.forEachIndexed { index, container ->
            ContainerCard(
                container = container,
                isInitContainer = isInit,
                isOnline = isConnected,
                onViewLogsClick = { onNavigateToLogs(container.name) },
                onOpenTerminalClick = { onNavigateToTerminal(container.name) },
                shape = segmentedShape(index, containers.size),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DescribeTabContentPreview() {
    KubeNexusTheme {
        DescribeTabContent(
            details = PodDetails(
                name = "nginx",
                namespace = "default",
                status = PodStatus.RUNNING,
                node = "worker-1",
                ip = "10.244.1.4",
                hostIp = "192.168.1.10",
                startTime = "2026-08-19T10:00:00Z",
                labels = mapOf("app" to "nginx"),
                annotations = emptyMap(),
                containers = listOf(
                    ContainerDetail(
                        name = "nginx",
                        image = "nginx:alpine",
                        isReady = true,
                        restartCount = 0,
                        state = "Running",
                    ),
                ),
                conditions = listOf(
                    PodConditionDetail(type = "Ready", status = "True"),
                ),
                events = emptyList(),
            ),
            uiState = PodDetailUiState(podName = "nginx", namespace = "default"),
            onAction = {},
            onNavigateToLogs = {},
            onNavigateToTerminal = {},
        )
    }
}
