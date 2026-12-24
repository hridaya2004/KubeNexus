package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.explore.APIResource
import dev.hridaya.kubenexus.presentation.common.components.ChoiceToggleButton
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.lastRefreshed
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.explore.ExploreCategory
import dev.hridaya.kubenexus.presentation.explore.ExploreUiAction
import dev.hridaya.kubenexus.presentation.explore.ExploreUiState
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors


@Composable
fun ExploreListView(
    uiState: ExploreUiState,
    onAction: (ExploreUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    searchBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    // Scrolls in the same composition that brings the new rows. Saved, so that coming back
    // from a resource keeps the position.
    var shownCategory by rememberSaveable { mutableStateOf(uiState.selectedCategory) }
    if (shownCategory != uiState.selectedCategory) {
        shownCategory = uiState.selectedCategory
        listState.requestScrollToItem(0)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = stringResource(R.string.explore_api_resources)) },
                subtitle = {
                    Text(text = uiState.activeCluster?.name ?: stringResource(R.string.common_no_active_cluster))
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
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onAction(ExploreUiAction.Refresh) },
            showIndicatorWhileRefreshing = uiState.filteredResources.isNotEmpty(),
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { searchBar() }

                // Categories Header with Last Refreshed
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (uiState.filteredResources.isNotEmpty()) {
                            stringResource(R.string.explore_categories_with_count, uiState.filteredResources.size)
                        } else {
                            stringResource(R.string.explore_categories)
                        },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = AppIcons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = lastRefreshed(uiState.lastRefreshedAt).text(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Category Filter Chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(
                        ExploreCategory.entries,
                        key = { it },
                        contentType = { "category" }) { cat ->
                        val isSelected = cat == uiState.selectedCategory
                        ChoiceToggleButton(
                            selected = isSelected,
                            onClick = { onAction(ExploreUiAction.SelectCategory(cat)) },
                            label = { Text(stringResource(cat.label)) },
                        )
                    }
                }

                when {
                    uiState.resources.isEmpty() && uiState.isLoading -> {
                        LoadingContent(message = stringResource(R.string.explore_loading_resources))
                    }

                    uiState.filteredResources.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                // Pull to refresh only reacts to scrollable content.
                                .verticalScroll(rememberScrollState())
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Outlined.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = when {
                                        uiState.activeCluster == null -> stringResource(
                                            R.string.explore_no_active_cluster,
                                        )
                                        uiState.resources.isEmpty() && uiState.errorMessage != null ->
                                            stringResource(R.string.explore_couldnt_load_resources)

                                        else -> stringResource(R.string.explore_no_resources_found)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = when {
                                        uiState.activeCluster == null ->
                                            stringResource(R.string.explore_connect_a_cluster_to_see)

                                        uiState.resources.isEmpty() && uiState.errorMessage != null ->
                                            uiState.errorMessage.text()

                                        else ->
                                            stringResource(
                                                R.string.explore_no_resources_in,
                                                stringResource(uiState.selectedCategory.label),
                                            )
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                uiState.filteredResources,
                                key = { _, it -> "${it.groupVersion}/${it.name}" },
                                contentType = { _, _ -> "resource" },
                            ) { index, resource ->
                                Box(Modifier.itemMotion()) {
                                    APIResourceCard(
                                        shape = segmentedShape(index, uiState.filteredResources.size),
                                        resource = resource,
                                        onClick = { onAction(ExploreUiAction.SelectResource(resource)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ExploreListViewPreview() {
    val sampleResource = APIResource(
        name = "pods",
        singularName = "pod",
        namespaced = true,
        kind = "Pod",
        verbs = listOf("get", "list"),
        group = "",
        version = "v1",
    )
    KubeNexusTheme {
        ExploreListView(
            uiState = ExploreUiState(
                activeCluster = Cluster(
                    id = "1",
                    name = "production",
                    serverUrl = "https://k8s.prod:6443",
                    contextName = "prod",
                    userName = "admin",
                    namespace = "default",
                ),
                resources = listOf(sampleResource),
                filteredResources = listOf(sampleResource),
            ),
            onAction = {},
            onNavigateBack = {},
            searchBar = {},
        )
    }
}
