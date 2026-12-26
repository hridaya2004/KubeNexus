package dev.hridaya.kubenexus.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.presentation.argocd.applications.ArgoApplicationsRoute
import dev.hridaya.kubenexus.presentation.argocd.applications.ArgoApplicationsViewModel
import dev.hridaya.kubenexus.presentation.argocd.detail.ArgoApplicationRoute
import dev.hridaya.kubenexus.presentation.argocd.detail.ArgoApplicationViewModel
import dev.hridaya.kubenexus.presentation.clusters.ClustersViewModel
import dev.hridaya.kubenexus.presentation.clusters.ManageClustersScreen
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.components.roundedWhileMoving
import dev.hridaya.kubenexus.presentation.explore.ExploreRoute
import dev.hridaya.kubenexus.presentation.explore.ExploreViewModel
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.licenses.OpenSourceLicensesScreen
import dev.hridaya.kubenexus.presentation.logcat.LogcatRoute
import dev.hridaya.kubenexus.presentation.logcat.LogcatViewModel
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceResourcesDestination
import dev.hridaya.kubenexus.presentation.navigation.Screen

/** The tabs and the screens opened over them. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun MainNavDisplay(
    navigation: MainNavigation,
    homeViewModel: HomeViewModel,
    clustersViewModel: ClustersViewModel,
    onAddCluster: () -> Unit,
    activeForwardCount: Int?,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val areClustersLoaded by clustersViewModel.clustersLoaded.collectAsStateWithLifecycle()
    val customResources by homeViewModel.customResources.collectAsStateWithLifecycle()
    val allKinds by homeViewModel.allKinds.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    val tabStateHolder = rememberSaveableStateHolder()
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>()
    val density = LocalDensity.current
    val scrimColor = HorizontalSharedAxisNavigationTransitions.scrimColor

    NavDisplay(
        backStack = navigation.backStack,
        modifier = modifier.fillMaxSize(),
        onBack = navigation::back,
        sceneStrategies = listOf(listDetailStrategy),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            remember(navigation) { pageDecorator(navigation.backStack) },
        ),
        transitionSpec = { HorizontalSharedAxisNavigationTransitions.forwardTransform() },
        popTransitionSpec = { HorizontalSharedAxisNavigationTransitions.backwardTransform() },
        predictivePopTransformSpec = { backEvent ->
            HorizontalSharedAxisNavigationTransitions.predictiveBackTransform(
                backEvent = backEvent,
                density = density,
                scrimColor = scrimColor,
            )
        },
        entryProvider = entryProvider {
            entry<Screen.TopLevel> {
                MainTopLevelScaffold(
                    navigation = navigation,
                    homeViewModel = homeViewModel,
                    clustersViewModel = clustersViewModel,
                    onAddCluster = onAddCluster,
                    activeForwardCount = activeForwardCount,
                    tabStateHolder = tabStateHolder,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            entry<Screen.ResourceList>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = { DetailPlaceholder() },
                ),
            ) { screen ->
                ClustersLoadedGate(areClustersLoaded) {
                    ResourceListDestination(
                        screen = screen,
                        customResources = customResources,
                        onNavigateBack = navigation::back,
                        onOpen = navigation::openFromList,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.ResourceDetail>(metadata = ListDetailSceneStrategy.detailPane()) { screen ->
                ClustersLoadedGate(areClustersLoaded) {
                    ResourceDetailDestination(
                        screen = screen,
                        customResources = allKinds,
                        onNavigateBack = navigation::back,
                        onOpen = navigation::open,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.NamespaceResources>(metadata = ListDetailSceneStrategy.detailPane()) { screen ->
                ClustersLoadedGate(areClustersLoaded) {
                    NamespaceResourcesDestination(
                        screen = screen,
                        onNavigateBack = navigation::back,
                        onOpen = navigation::open,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.CreateResource> { screen ->
                ClustersLoadedGate(areClustersLoaded) {
                    CreateResourceDestination(
                        screen = screen,
                        customResources = customResources,
                        onDismiss = navigation::back,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.EditResource> { screen ->
                ClustersLoadedGate(areClustersLoaded) {
                    EditResourceDestination(
                        screen = screen,
                        customResources = allKinds,
                        onDismiss = navigation::back,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.ApiResources> {
                ClustersLoadedGate(areClustersLoaded) {
                    val exploreViewModel: ExploreViewModel = hiltViewModel()
                    ExploreRoute(
                        viewModel = exploreViewModel,
                        onNavigateBack = navigation::back,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.ArgoApplications>(
                metadata = ListDetailSceneStrategy.listPane(
                    detailPlaceholder = { DetailPlaceholder() },
                ),
            ) {
                val applicationsViewModel: ArgoApplicationsViewModel = hiltViewModel()
                ArgoApplicationsRoute(
                    viewModel = applicationsViewModel,
                    onNavigateBack = navigation::back,
                    onOpenApplication = { id ->
                        navigation.openFromList(Screen.ArgoApplication(id.namespace, id.name))
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            entry<Screen.ArgoApplication>(metadata = ListDetailSceneStrategy.detailPane()) { screen ->
                val applicationViewModel: ArgoApplicationViewModel = hiltViewModel(
                    creationCallback = { factory: ArgoApplicationViewModel.Factory ->
                        factory.create(ArgoApplicationId(screen.namespace, screen.name))
                    },
                )
                val clusters by clustersViewModel.uiState.collectAsStateWithLifecycle()
                ArgoApplicationRoute(
                    viewModel = applicationViewModel,
                    activeCluster = clusters.activeCluster?.name,
                    onNavigateBack = navigation::back,
                    onOpenApplication = {
                        navigation.open(Screen.ArgoApplication(it.namespace, it.name))
                    },
                    onOpenResource = { resource ->
                        val target = screenOf(resource, allKinds)
                        if (target != null) {
                            navigation.open(target)
                        } else {
                            messenger.show(resources.getString(R.string.main_the_active_cluster_has_no, resource.kind))
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            entry<Screen.Logcat> {
                ClustersLoadedGate(areClustersLoaded) {
                    val logcatViewModel: LogcatViewModel = hiltViewModel()
                    LogcatRoute(
                        viewModel = logcatViewModel,
                        onNavigateBack = navigation::back,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.ManageClusters> {
                ClustersLoadedGate(areClustersLoaded) {
                    val uiState by clustersViewModel.uiState.collectAsStateWithLifecycle()
                    ManageClustersScreen(
                        uiState = uiState,
                        onAction = clustersViewModel::onAction,
                        onAddCluster = onAddCluster,
                        onNavigateBack = navigation::back,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            entry<Screen.OpenSourceLicenses> {
                ClustersLoadedGate(areClustersLoaded) {
                    OpenSourceLicensesScreen(
                        onNavigateBack = navigation::back,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        },
    )
}

/** Backs every page, so a transparent one does not show the page under it, and rounds it in motion. */
private fun pageDecorator(backStack: List<NavKey>) = NavEntryDecorator<NavKey>(
    decorate = { entry ->
        val transition = LocalNavAnimatedContentScope.current.transition
        val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
        val gesture = dispatcher?.transitionState?.collectAsState()?.value
        // With nothing to go back to, a gesture belongs to a handler inside the page.
        val isDragged = gesture is NavigationEventTransitionState.InProgress && backStack.size > 1
        val isMoving = isDragged || transition.currentState != transition.targetState
        Box(
            Modifier
                .roundedWhileMoving(isMoving)
                .background(MaterialTheme.colorScheme.background),
        ) { entry.Content() }
    },
)

/** What the detail pane shows beside a resource list until an item is opened. */
@Composable
private fun DetailPlaceholder() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.main_select_an_item_to_see),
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
