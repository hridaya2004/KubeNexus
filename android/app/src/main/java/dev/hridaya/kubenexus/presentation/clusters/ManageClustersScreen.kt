package dev.hridaya.kubenexus.presentation.clusters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.presentation.clusters.components.EmptyClustersView
import dev.hridaya.kubenexus.presentation.clusters.components.ManageClusterCard
import dev.hridaya.kubenexus.presentation.common.aboveSnackbar
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.rememberFabVisible
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun ManageClustersScreen(
    uiState: ClustersUiState,
    onAction: (ClustersUiAction) -> Unit,
    onAddCluster: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithoutSubtitleExpandedHeight,
    )
    val listState = rememberLazyListState()
    val isFabVisible = listState.rememberFabVisible()
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.clusters_manage_clusters),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            MediumExtendedFloatingActionButton(
                onClick = onAddCluster,
                modifier = Modifier
                    .aboveSnackbar()
                    .animateFloatingActionButton(
                        visible = isFabVisible,
                        alignment = Alignment.BottomEnd,
                    ),
                icon = {
                    Icon(
                        imageVector = AppIcons.Outlined.Add,
                        contentDescription = stringResource(R.string.common_add_cluster),
                    )
                },
                text = { Text(stringResource(R.string.common_add_cluster)) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) { innerPadding ->
        if (uiState.clusters.isEmpty()) {
            EmptyClustersView(
                onAddClusterClick = onAddCluster,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        } else {
            // The active cluster stands alone on top; the others form one segmented block below it.
            val clusters = uiState.clusters.sortedByDescending { it.isActive }
            val activeCount = clusters.count { it.isActive }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding.excludingBottom()),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp + innerPadding.calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(
                    clusters,
                    key = { _, cluster -> cluster.id },
                    contentType = { _, _ -> "cluster" },
                ) { index, cluster ->
                    Box(Modifier.itemMotion().padding(bottom = if (cluster.isActive) 10.dp else 0.dp)) {
                        ManageClusterCard(
                            shape = if (cluster.isActive) {
                                MaterialTheme.shapes.extraLargeIncreased
                            } else {
                                segmentedShape(index - activeCount, clusters.size - activeCount)
                            },
                            cluster = cluster,
                            testStatus = uiState.testStatuses[cluster.id]
                                ?: ClusterTestStatus.IDLE,
                            onSelectActive = { onAction(ClustersUiAction.Select(cluster.id)) },
                            onTestConnection = { onAction(ClustersUiAction.Test(cluster.id)) },
                            onEdit = { onAction(ClustersUiAction.RequestRename(cluster)) },
                            onDelete = { onAction(ClustersUiAction.RequestDelete(cluster)) },
                        )
                    }
                }
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun ManageClustersScreenPreview() {
    KubeNexusTheme {
        ManageClustersScreen(
            uiState = ClustersUiState(
                clusters = listOf(
                    Cluster(
                        id = "1",
                        name = "production-cluster",
                        serverUrl = "https://k8s.example.com:6443",
                        contextName = "prod-context",
                        userName = "admin",
                        namespace = "default",
                        isActive = true,
                    ),
                    Cluster(
                        id = "2",
                        name = "staging-cluster",
                        serverUrl = "https://192.168.1.100:6443",
                        contextName = "staging-context",
                        userName = "developer",
                        namespace = "staging",
                        isActive = false,
                    ),
                ),
            ),
            onAction = {},
            onAddCluster = {},
            onNavigateBack = {},
        )
    }
}
