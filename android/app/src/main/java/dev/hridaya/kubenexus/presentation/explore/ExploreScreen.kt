package dev.hridaya.kubenexus.presentation.explore

import androidx.compose.animation.DeferredAnimatedContent
import androidx.compose.animation.core.DeferredTransitionState
import androidx.compose.animation.core.rememberDeferredTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.rememberSyncedTextFieldState
import dev.hridaya.kubenexus.presentation.common.components.roundedWhileMoving
import dev.hridaya.kubenexus.presentation.explore.components.ExploreExplainDetailView
import dev.hridaya.kubenexus.presentation.explore.components.ExploreListView
import dev.hridaya.kubenexus.presentation.explore.components.ExploreSearchInput
import dev.hridaya.kubenexus.presentation.explore.components.ExploreSearchView
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ExploreRoute(
    viewModel: ExploreViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ExploreUiEffect.ShowMessage -> messenger.show(effect.message)
            }
        }
    }

    ExploreScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun ExploreScreen(
    uiState: ExploreUiState,
    onAction: (ExploreUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = rememberHeld(uiState, hold = uiState.selectedResource != null)
    // Held here so that an open search is still open on the way back from a resource.
    val searchBarState = rememberSearchBarState()
    val searchListState = rememberLazyListState()
    val textState = rememberSyncedTextFieldState(uiState.searchQuery) {
        onAction(ExploreUiAction.UpdateSearchQuery(it))
    }
    LaunchedEffect(searchBarState.currentValue) {
        if (searchBarState.currentValue == SearchBarValue.Collapsed) textState.clearText()
    }

    val page = if (uiState.selectedResource != null) ExplorePage.Detail else ExplorePage.List

    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = page == ExplorePage.Detail,
        onBackCompleted = { onAction(ExploreUiAction.DismissExplain) },
    )
    val gesture = backState.transitionState as? NavigationEventTransitionState.InProgress

    val transitionState = remember { DeferredTransitionState(page) }
    val transition = rememberDeferredTransition(transitionState)
    LaunchedEffect(gesture != null, page) {
        if (gesture != null) {
            transitionState.defer(ExplorePage.List)
        } else {
            transitionState.animateTo(
                page,
            )
        }
    }

    val scrimColor = HorizontalSharedAxisNavigationTransitions.scrimColor
    val density = LocalDensity.current
    var backEvent by remember { mutableStateOf(NavigationEvent()) }
    gesture?.let { backEvent = it.latestEvent }
    val pages = rememberSaveableStateHolder()

    transition.DeferredAnimatedContent(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer),
        transitionSpec = {
            if (targetState > initialState) {
                HorizontalSharedAxisNavigationTransitions.forwardTransform()
            } else {
                HorizontalSharedAxisNavigationTransitions.backwardTransform()
            }
        },
        mutableTransformSpec = {
            if (initialState > targetState) {
                HorizontalSharedAxisNavigationTransitions.predictiveBackTransform(
                    backEvent = { backEvent },
                    density = density,
                    scrimColor = scrimColor,
                )
            } else {
                null
            }
        },
    ) { shown ->
        pages.SaveableStateProvider(shown.name) {
            val isMoving = gesture != null || transition.currentState != transition.targetState
            Box(
                Modifier
                    .fillMaxSize()
                    .roundedWhileMoving(isMoving)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                when (shown) {
                    ExplorePage.List -> ExploreListView(
                        uiState = uiState,
                        onAction = onAction,
                        onNavigateBack = onNavigateBack,
                        searchBar = {
                            SearchBar(
                                state = searchBarState,
                                inputField = { ExploreSearchInput(searchBarState, textState) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    ExplorePage.Detail -> detail.selectedResource?.let { resource ->
                        ExploreExplainDetailView(
                            resource = resource,
                            uiState = detail,
                            onAction = onAction,
                            onNavigateBack = { onAction(ExploreUiAction.DismissExplain) },
                        )
                    }
                }
            }
        }
    }

    // The search view is a window above the app, so it must be gone while a resource shows.
    val isOnList = page == ExplorePage.List && gesture == null &&
        transition.currentState == ExplorePage.List && transition.targetState == ExplorePage.List
    if (isOnList) {
        ExploreSearchView(
            searchBarState = searchBarState,
            textState = textState,
            query = uiState.searchQuery,
            results = uiState.searchResults,
            listState = searchListState,
            onSelect = { onAction(ExploreUiAction.SelectResource(it)) },
        )
    }
}

/** Ordered by depth: a move to a later page goes forwards. */
private enum class ExplorePage { List, Detail }

@Composable
private fun <T> rememberHeld(value: T, hold: Boolean): T {
    val held = remember { mutableStateOf(value) }
    if (hold) held.value = value
    return held.value
}

@PreviewScreenSizes
@Composable
private fun ExploreScreenPreview() {
    KubeNexusTheme {
        ExploreScreen(
            uiState = ExploreUiState(
                activeCluster = Cluster(
                    id = "1",
                    name = "production-cluster",
                    serverUrl = "https://10.0.0.1:6443",
                    contextName = "prod",
                    userName = "admin",
                    namespace = "default",
                ),
                resources = listOf(
                    ApiResource(
                        name = "pods",
                        singularName = "pod",
                        isNamespaced = true,
                        kind = "Pod",
                        verbs = listOf("get", "list", "watch", "create", "delete"),
                        group = "",
                        version = "v1",
                    ),
                    ApiResource(
                        name = "deployments",
                        singularName = "deployment",
                        isNamespaced = true,
                        kind = "Deployment",
                        verbs = listOf("get", "list", "watch", "create", "delete", "update"),
                        group = "apps",
                        version = "v1",
                    ),
                ),
                filteredResources = listOf(
                    ApiResource(
                        name = "pods",
                        singularName = "pod",
                        isNamespaced = true,
                        kind = "Pod",
                        verbs = listOf("get", "list", "watch", "create", "delete"),
                        group = "",
                        version = "v1",
                    ),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
