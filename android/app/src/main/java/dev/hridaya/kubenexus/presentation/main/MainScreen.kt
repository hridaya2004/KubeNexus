package dev.hridaya.kubenexus.presentation.main

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.hridaya.kubenexus.presentation.common.AppMessenger
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AppSnackbarHost
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.namespaceOrNull
import dev.hridaya.kubenexus.presentation.home.HomeUiEffect
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.home.ManageClustersScreen
import dev.hridaya.kubenexus.presentation.licenses.OpenSourceLicensesScreen
import dev.hridaya.kubenexus.presentation.logcat.LogcatRoute
import dev.hridaya.kubenexus.presentation.logcat.LogcatViewModel
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceResourcesDestination
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.navigation.isClusterBound
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsViewModel
import dev.hridaya.kubenexus.presentation.portforward.sessions.rememberPortForwardSessionsState
import dev.hridaya.kubenexus.presentation.resources.CustomResourcesViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MainScreen(
    homeViewModel: HomeViewModel,
    modifier: Modifier = Modifier,
) {
    var currentDestination by rememberSaveable { mutableStateOf(Destination.Home) }
    val backStack = rememberNavBackStack(Screen.TopLevel)
    val portForwardSessionsViewModel: PortForwardSessionsViewModel = hiltViewModel()
    val portForwardSessionsState by rememberPortForwardSessionsState(portForwardSessionsViewModel)
    var showPortForwardSessions by rememberSaveable { mutableStateOf(false) }
    val tabStateHolder = rememberSaveableStateHolder()

    // Only the cluster id, so MainScreen does not recompose on every Home state change.
    val activeClusterId by homeViewModel.activeClusterId.collectAsStateWithLifecycle()
    val clustersLoaded by homeViewModel.clustersLoaded.collectAsStateWithLifecycle()
    val customResourcesViewModel: CustomResourcesViewModel = hiltViewModel()
    LaunchedEffect(activeClusterId) { customResourcesViewModel.setCluster(activeClusterId) }

    // The active cluster is not known until the clusters load, so a change is only a change
    // once they have; before that a restored screen must be left alone.
    LaunchedEffect(clustersLoaded) {
        if (!clustersLoaded) return@LaunchedEffect
        snapshotFlow { activeClusterId }.distinctUntilChanged().drop(1).collect {
            backStack.removeAll { key -> (key as? Screen)?.isClusterBound == true }
        }
    }

    val messenger = remember { AppMessenger() }
    // The only collector of Home's effects. They come from a Channel, which hands each event to
    // exactly one collector, so a second collector elsewhere silently took half of them.
    LaunchedEffect(homeViewModel.effects) {
        homeViewModel.effects.collect { effect ->
            when (effect) {
                is HomeUiEffect.ShowMessage -> messenger.show(effect.message)

                HomeUiEffect.NavigateToHome -> {
                    backStack.removeAll { it != Screen.TopLevel }
                    showPortForwardSessions = false
                    currentDestination = Destination.Home
                }
            }
        }
    }

    val openScreen: (Screen) -> Unit = { backStack.add(it) }
    // In the two-pane layout the list stays beside the opened item, so choosing another row
    // replaces the item instead of stacking a second one over it.
    val openFromList: (Screen) -> Unit = { screen ->
        if (screen is Screen.ResourceDetail && backStack.lastOrNull() is Screen.ResourceDetail) {
            backStack.removeLastOrNull()
        }
        backStack.add(screen)
    }
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>()
    val goBack: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }

    CompositionLocalProvider(LocalAppMessenger provides messenger) {
        Box(modifier = modifier.fillMaxSize()) {
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.fillMaxSize(),
                onBack = goBack,
                sceneStrategies = listOf(listDetailStrategy),
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                transitionSpec = {
                    (slideInHorizontally(initialOffsetX = { it }) + fadeIn()) togetherWith
                            (slideOutHorizontally(targetOffsetX = { -it }) + fadeOut())
                },
                popTransitionSpec = {
                    (slideInHorizontally(initialOffsetX = { -it }) + fadeIn()) togetherWith
                            (slideOutHorizontally(targetOffsetX = { it }) + fadeOut())
                },
                predictivePopTransitionSpec = {
                    (slideInHorizontally(initialOffsetX = { -it }) + fadeIn()) togetherWith
                            (slideOutHorizontally(targetOffsetX = { it }) + fadeOut())
                },
                entryProvider = entryProvider {
                    entry<Screen.TopLevel> {
                        MainTopLevelScaffold(
                            homeViewModel = homeViewModel,
                            currentDestination = currentDestination,
                            onSelectDestination = { currentDestination = it },
                            onOpen = openScreen,
                            activeForwardCount = portForwardSessionsState.activeCount,
                            onOpenPortForwardSessions = { showPortForwardSessions = true },
                            tabStateHolder = tabStateHolder,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    entry<Screen.ResourceList>(
                        metadata = ListDetailSceneStrategy.listPane(
                            detailPlaceholder = { DetailPlaceholder() },
                        ),
                    ) { screen ->
                        ClustersLoadedGate(clustersLoaded) {
                            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                            ResourceListDestination(
                                screen = screen,
                                clusterId = homeUiState.activeCluster?.id,
                                initialNamespace = namespaceOrNull(homeUiState.selectedNamespace),
                                onNavigateBack = goBack,
                                onOpen = openFromList,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    entry<Screen.ResourceDetail>(metadata = ListDetailSceneStrategy.detailPane()) { screen ->
                        ClustersLoadedGate(clustersLoaded) {
                            ResourceDetailDestination(
                                screen = screen,
                                onNavigateBack = goBack,
                                onOpen = openScreen,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    entry<Screen.NamespaceResources>(metadata = ListDetailSceneStrategy.detailPane()) { screen ->
                        ClustersLoadedGate(clustersLoaded) {
                            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                            NamespaceResourcesDestination(
                                screen = screen,
                                clusterId = homeUiState.activeCluster?.id,
                                onNavigateBack = goBack,
                                onOpen = openScreen,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    entry<Screen.CreateResource> { screen ->
                        ClustersLoadedGate(clustersLoaded) {
                            CreateResourceDestination(
                                screen = screen,
                                homeViewModel = homeViewModel,
                                onDismiss = goBack,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    entry<Screen.EditResource> { screen ->
                        ClustersLoadedGate(clustersLoaded) {
                            EditResourceDestination(
                                screen = screen,
                                homeViewModel = homeViewModel,
                                onDismiss = goBack,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    entry<Screen.Logcat> {
                        ClustersLoadedGate(clustersLoaded) {
                            val logcatViewModel: LogcatViewModel = hiltViewModel()
                            LogcatRoute(
                                viewModel = logcatViewModel,
                                onNavigateBack = goBack,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    // Its state is the Activity-scoped HomeViewModel's.
                    entry<Screen.ManageClusters> {
                        ClustersLoadedGate(clustersLoaded) {
                            val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
                            ManageClustersScreen(
                                uiState = uiState,
                                onAction = homeViewModel::onAction,
                                onNavigateBack = goBack,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    entry<Screen.OpenSourceLicenses> {
                        ClustersLoadedGate(clustersLoaded) {
                            OpenSourceLicensesScreen(
                                onNavigateBack = goBack,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                },
            )

            AppSnackbarHost(
                messenger = messenger,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = if (backStack.lastOrNull() == Screen.TopLevel) NAVIGATION_BAR_HEIGHT else 0.dp),
            )
        }

        if (showPortForwardSessions) {
            MainPortForwardSessionsEntry(
                onDismiss = { showPortForwardSessions = false },
            )
        }
    }
}

/** What the detail pane shows beside a resource list until an item is opened. */
@Composable
private fun DetailPlaceholder() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = "Select an item to see its details",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Shows a loading state until the clusters are known, since every screen depends on them. */
@Composable
private fun ClustersLoadedGate(loaded: Boolean, content: @Composable () -> Unit) {
    if (loaded) content() else LoadingContent(modifier = Modifier.fillMaxSize())
}

private val NAVIGATION_BAR_HEIGHT = 80.dp
