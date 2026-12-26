package dev.hridaya.kubenexus.presentation.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrimDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.argocd.install.LocalArgoCdInstaller
import dev.hridaya.kubenexus.presentation.clusters.ClustersUiAction
import dev.hridaya.kubenexus.presentation.clusters.ClustersViewModel
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.common.LocalTabReselect
import dev.hridaya.kubenexus.presentation.explore.ExploreHubScreen
import dev.hridaya.kubenexus.presentation.favourites.FavouritesViewModel
import dev.hridaya.kubenexus.presentation.home.HomeRoute
import dev.hridaya.kubenexus.presentation.home.HomeUiAction
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.home.ResourcesRoute
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.resources.kinds.EventsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.presentation.resources.list.ResourceSort
import dev.hridaya.kubenexus.presentation.settings.SettingsScreen
import dev.hridaya.kubenexus.presentation.settings.SettingsViewModel
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

@Composable
internal fun MainTopLevelScaffold(
    navigation: MainNavigation,
    homeViewModel: HomeViewModel,
    clustersViewModel: ClustersViewModel,
    onAddCluster: () -> Unit,
    activeForwardCount: Int?,
    tabStateHolder: SaveableStateHolder,
    modifier: Modifier = Modifier,
) {
    val favouritesViewModel: FavouritesViewModel = hiltViewModel()
    val argoCdInstaller = LocalArgoCdInstaller.current
    val currentDestination = navigation.currentDestination

    val pagerState = rememberPagerState(initialPage = currentDestination.ordinal) {
        Destination.topLevelDestinations.size
    }
    // A swipe is followed by the pager itself. A navigation bar tap fades through instead:
    // 0 is at rest, -1 and 1 are faded out to either side.
    val fadeShift = remember { Animatable(0f) }
    LaunchedEffect(currentDestination) {
        val page = currentDestination.ordinal
        if (page != pagerState.currentPage) {
            val direction = if (page > pagerState.currentPage) 1f else -1f
            fadeShift.animateTo(-direction, tween(90, easing = FastOutLinearInEasing))
            pagerState.scrollToPage(page)
            fadeShift.snapTo(direction)
        }
        fadeShift.animateTo(0f, tween(210, easing = LinearOutSlowInEasing))
    }
    LaunchedEffect(pagerState, navigation) {
        // The first value is where the pager already was, not a swipe.
        snapshotFlow { pagerState.settledPage }.drop(1).collect { page ->
            homeViewModel.onAction(HomeUiAction.DismissFabMenu)
            navigation.currentDestination = Destination.topLevelDestinations[page]
        }
    }

    // Registered before the pages, so anything they have open closes first.
    HandleBack(enabled = currentDestination != Destination.Home) {
        navigation.currentDestination = Destination.Home
    }
    val reselects = remember { MutableSharedFlow<Destination>(extraBufferCapacity = 1) }

    val isFabMenuOpen by remember(homeViewModel) {
        homeViewModel.uiState.map { it.showsFabMenu }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    var scaffoldCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pageBounds by remember { mutableStateOf(Rect.Zero) }

    NavigationSuiteScaffold(
        navigationItems = {
            Destination.topLevelDestinations.forEach { destination ->
                val isSelected = currentDestination == destination
                NavigationSuiteItem(
                    selected = isSelected,
                    onClick = {
                        homeViewModel.onAction(HomeUiAction.DismissFabMenu)
                        if (isSelected) {
                            reselects.tryEmit(destination)
                        } else {
                            navigation.currentDestination = destination
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = null,
                        )
                    },
                    label = { Text(text = stringResource(destination.title)) },
                    badge = destination.badgeCount?.let { count -> { Badge { Text(text = "$count") } } },
                )
            }
        },
        modifier = modifier
            .fillMaxSize()
            .scrimAround(pageBounds, visible = isFabMenuOpen)
            .onPlaced { scaffoldCoordinates = it },
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isFabMenuOpen,
            modifier = Modifier
                .fillMaxSize()
                .onPlaced { page ->
                    scaffoldCoordinates?.let { pageBounds = it.localBoundingBoxOf(page) }
                }
                .graphicsLayer {
                    alpha = 1f - abs(fadeShift.value)
                    translationX = fadeShift.value * 30.dp.toPx()
                },
        ) { page ->
            val destination = Destination.topLevelDestinations[page]
            val reselected = remember(destination) { reselects.filter { it == destination } }
            CompositionLocalProvider(LocalTabReselect provides reselected) {
                tabStateHolder.SaveableStateProvider(destination.name) {
                    when (destination) {
                        Destination.Home -> {
                            HomeRoute(
                                homeViewModel = homeViewModel,
                                clustersViewModel = clustersViewModel,
                                favouritesViewModel = favouritesViewModel,
                                onAddCluster = onAddCluster,
                                onNavigateToManageClusters = { navigation.open(Screen.ManageClusters) },
                                onOpenResources = { navigation.open(Screen.ResourceList(it.key)) },
                                onOpenPod = {
                                    navigation.open(
                                        Screen.ResourceDetail(PodsPresentation.key, it.namespace, it.name),
                                    )
                                },
                                onOpenTroubledPods = {
                                    navigation.open(Screen.ResourceList(PodsPresentation.key, ResourceSort.WorstStatus))
                                },
                                onOpenArgoCd = {
                                    // Explore shows the install and its progress.
                                    if (argoCdInstaller == null) {
                                        navigation.open(Screen.ArgoApplications)
                                    } else {
                                        navigation.currentDestination = Destination.Explore
                                    }
                                },
                                onCreateResource = { navigation.open(Screen.CreateResource(it.key)) },
                                activePortForwardCount = activeForwardCount,
                                onOpenPortForwardSessions = { navigation.showsPortForwards = true },
                            )
                        }

                        Destination.Resources -> {
                            ResourcesRoute(
                                homeViewModel = homeViewModel,
                                clustersViewModel = clustersViewModel,
                                onAddCluster = onAddCluster,
                                onOpenResources = { navigation.open(Screen.ResourceList(it.key)) },
                                onCreateResource = { navigation.open(Screen.CreateResource(it.key)) },
                                activePortForwardCount = activeForwardCount,
                                onOpenPortForwardSessions = { navigation.showsPortForwards = true },
                            )
                        }

                        Destination.Explore -> {
                            val clusters by clustersViewModel.uiState.collectAsStateWithLifecycle()
                            ExploreHubScreen(
                                onOpenApiResources = { navigation.open(Screen.ApiResources) },
                                onOpenEvents = {
                                    navigation.open(Screen.ResourceList(EventsPresentation.key, ResourceSort.Newest))
                                }.takeIf { clusters.activeCluster != null },
                                onOpenArgoCd = { navigation.open(Screen.ArgoApplications) },
                            )
                        }

                        Destination.Settings -> {
                            val settingsViewModel: SettingsViewModel = hiltViewModel()
                            val logPasteSettings by settingsViewModel.logPasteSettings.collectAsStateWithLifecycle()
                            SettingsScreen(
                                logPasteSettings = logPasteSettings,
                                onLogPasteSettingsChange = settingsViewModel::saveLogPasteSettings,
                                onDetectLogPasteServer = settingsViewModel::detectLogPasteServer,
                                onNavigateToLogcat = { navigation.open(Screen.Logcat) },
                                onNavigateToOpenSourceLicenses = { navigation.open(Screen.OpenSourceLicenses) },
                                onClearCachedData = { clustersViewModel.onAction(ClustersUiAction.ClearCachedData) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dims the navigation bar or rail to match the open create menu's page. The page draws its own
 * scrim, as the menu has to stay above it.
 */
@Composable
private fun Modifier.scrimAround(page: Rect, visible: Boolean): Modifier {
    val color = ScrimDefaults.color
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "navigation_scrim",
    )
    return drawWithContent {
        drawContent()
        clipRect(page.left, page.top, page.right, page.bottom, ClipOp.Difference) {
            drawRect(color, alpha = alpha)
        }
    }
}
