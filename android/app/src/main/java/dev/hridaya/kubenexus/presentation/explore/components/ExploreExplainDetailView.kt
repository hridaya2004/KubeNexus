package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.presentation.common.components.AppBarAction
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.SearchButton
import dev.hridaya.kubenexus.presentation.common.components.SearchField
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.explore.ExploreUiAction
import dev.hridaya.kubenexus.presentation.explore.ExploreUiState
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.launch

/** Where the field search is in the list, after the overview and the title. */
private const val SEARCH_ITEM = 2

@Composable
fun ExploreExplainDetailView(
    resource: ApiResource,
    uiState: ExploreUiState,
    onAction: (ExploreUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    val listState = rememberLazyListState()
    val isSearchPassed by remember {
        derivedStateOf {
            val first = listState.firstVisibleItemIndex
            first > SEARCH_ITEM || (first == SEARCH_ITEM && listState.firstVisibleItemScrollOffset > 0)
        }
    }
    val focusManager = LocalFocusManager.current
    val searchFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            ExploreExplainTopBar(
                resource = resource,
                onNavigateBack = onNavigateBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    AppBarAction(visible = isSearchPassed) {
                        SearchButton(
                            onClick = {
                                scope.launch {
                                    listState.animateScrollToItem(SEARCH_ITEM)
                                    // Still focused after the keyboard was closed, it would not open it again.
                                    focusManager.clearFocus()
                                    searchFocus.requestFocus()
                                }
                            },
                            query = uiState.fieldSearchQuery,
                            label = stringResource(R.string.explore_filter_fields),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isLoadingExplain,
            onRefresh = { onAction(ExploreUiAction.RetryExplain(resource)) },
            showIndicatorWhileRefreshing = uiState.explainDetails != null,
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.isLoadingExplain && uiState.explainDetails == null -> {
                        ExploreExplainLoadingState(
                            resourceKind = resource.kind,
                        )
                    }

                    uiState.explainError != null && uiState.explainDetails == null -> {
                        ExploreExplainErrorState(
                            errorMessage = uiState.explainError.text(),
                            onRetry = { onAction(ExploreUiAction.RetryExplain(resource)) },
                        )
                    }

                    uiState.explainDetails != null -> {
                        val explainDetails = uiState.explainDetails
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
                            // Overview
                            item(key = "static/1", contentType = "overview") {
                                Box(Modifier.itemMotion().padding(bottom = 10.dp)) {
                                    ExplainOverviewCard(resource, explainDetails)
                                }
                            }

                            // Fields Header and Search
                            item(key = "static/2", contentType = "header") {
                                Box(Modifier.itemMotion().padding(bottom = 10.dp)) {
                                    SectionTitle(
                                        text = stringResource(
                                            R.string.explore_fields_with_count,
                                            explainDetails.fields.size,
                                        ),
                                    )
                                }
                            }

                            // Field Search Bar
                            item(key = "static/3", contentType = "search") {
                                Box(Modifier.itemMotion().padding(bottom = 10.dp)) {
                                    SearchField(
                                        query = uiState.fieldSearchQuery,
                                        onQueryChange = { newFieldQuery ->
                                            onAction(
                                                ExploreUiAction.UpdateFieldSearchQuery(
                                                    newFieldQuery,
                                                ),
                                            )
                                        },
                                        placeholder = stringResource(R.string.explore_filter_fields),
                                        modifier = Modifier.focusRequester(searchFocus),
                                    )
                                }
                            }

                            if (uiState.filteredFields.isEmpty()) {
                                item(key = "static/4", contentType = "empty") {
                                    Box(Modifier.itemMotion()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.explore_no_fields_match,
                                                    uiState.fieldSearchQuery,
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    uiState.filteredFields,
                                    key = { _, field -> field.name },
                                    contentType = { _, _ -> "field" },
                                ) { index, field ->
                                    Box(Modifier.itemMotion()) {
                                        ResourceFieldCard(
                                            field = field,
                                            shape = segmentedShape(
                                                index,
                                                uiState.filteredFields.size,
                                            ),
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
}

@Preview(showBackground = true)
@Composable
private fun ExploreExplainDetailViewPreview() {
    KubeNexusTheme {
        ExploreExplainDetailView(
            resource = ApiResource(
                name = "pods",
                singularName = "pod",
                isNamespaced = true,
                kind = "Pod",
                verbs = listOf("get", "list"),
                group = "",
                version = "v1",
            ),
            uiState = ExploreUiState(
                explainDetails = ResourceExplain(
                    kind = "Pod",
                    groupVersion = "v1",
                    description = "Pod is a collection of containers that can run on a host.",
                    fields = listOf(
                        ResourceField(
                            name = "spec",
                            type = "PodSpec",
                            description = "Specification of the desired behavior of the pod.",
                            isRequired = true,
                        ),
                    ),
                    lastUpdated = System.currentTimeMillis(),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
