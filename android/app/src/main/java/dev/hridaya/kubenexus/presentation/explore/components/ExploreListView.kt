package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.common.components.Choice
import dev.hridaya.kubenexus.presentation.common.components.ChoiceMenu
import dev.hridaya.kubenexus.presentation.common.components.ChoiceRow
import dev.hridaya.kubenexus.presentation.common.components.HeaderAction
import dev.hridaya.kubenexus.presentation.common.components.HeaderPart
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.ResourceGroupHeader
import dev.hridaya.kubenexus.presentation.common.components.ScalingTopAppBar
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.freeActionsWidth
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.rememberCollapsingHeader
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.explore.ExploreCategory
import dev.hridaya.kubenexus.presentation.explore.ExploreUiAction
import dev.hridaya.kubenexus.presentation.explore.ExploreUiState
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ExploreListView(
    uiState: ExploreUiState,
    onAction: (ExploreUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    searchBarState: SearchBarState,
    textState: TextFieldState,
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

    val header = rememberCollapsingHeader(scrollBehavior)
    val categories = ExploreCategory.entries.map { Choice(it, stringResource(it.label)) }
    val selectCategory = { category: ExploreCategory -> onAction(ExploreUiAction.SelectCategory(category)) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            ScalingTopAppBar(
                title = stringResource(R.string.explore_api_resources),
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
                actions = {
                    ExploreSearchAction(header, searchBarState)
                    HeaderAction(header) {
                        ChoiceMenu(
                            icon = AppIcons.Outlined.FilterList,
                            label = stringResource(
                                R.string.common_filter_named,
                                stringResource(uiState.selectedCategory.label),
                            ),
                            choices = categories,
                            selected = uiState.selectedCategory,
                            onSelect = selectCategory,
                            isActive = uiState.selectedCategory != ExploreCategory.All,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                freeActionsWidth = { freeActionsWidth(header) },
            )
        },
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onAction(ExploreUiAction.Refresh) },
            showIndicatorWhileRefreshing = uiState.filteredResources.isNotEmpty(),
            appBarScrollConnection = header.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                HeaderPart(header) {
                    Column {
                        ExploreSearchBar(header, searchBarState, textState)

                        ResourceGroupHeader(
                            title = if (uiState.filteredResources.isNotEmpty()) {
                                stringResource(
                                    R.string.explore_categories_with_count,
                                    uiState.filteredResources.size,
                                )
                            } else {
                                stringResource(R.string.explore_categories)
                            },
                            lastRefreshedAt = uiState.lastRefreshedAt ?: 0L,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        ChoiceRow(
                            choices = categories,
                            selected = uiState.selectedCategory,
                            onSelect = selectCategory,
                            modifier = Modifier.padding(vertical = 4.dp),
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
                                key = { _, resource -> "${resource.groupVersion}/${resource.name}" },
                                contentType = { _, _ -> "resource" },
                            ) { index, resource ->
                                Box(Modifier.itemMotion()) {
                                    ApiResourceCard(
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
    val sampleResource = ApiResource(
        name = "pods",
        singularName = "pod",
        isNamespaced = true,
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
            searchBarState = rememberSearchBarState(),
            textState = rememberTextFieldState(),
        )
    }
}
