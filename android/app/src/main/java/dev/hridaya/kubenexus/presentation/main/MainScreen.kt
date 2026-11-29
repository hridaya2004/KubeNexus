package dev.hridaya.kubenexus.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.navigation.ScreenViewModelScope
import dev.hridaya.kubenexus.presentation.navigation.ScreenViewModelStores
import dev.hridaya.kubenexus.presentation.navigation.rememberBackStack
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsViewModel
import dev.hridaya.kubenexus.presentation.portforward.sessions.rememberPortForwardSessionsState

@Composable
fun MainScreen(
    homeViewModel: HomeViewModel,
    modifier: Modifier = Modifier,
) {
    var currentDestination by rememberSaveable { mutableStateOf(Destination.Home) }
    val backStack = rememberBackStack()
    val portForwardSessionsViewModel: PortForwardSessionsViewModel = hiltViewModel()
    val portForwardSessionsState by rememberPortForwardSessionsState(portForwardSessionsViewModel)
    var showPortForwardSessions by rememberSaveable { mutableStateOf(false) }
    val tabStateHolder = rememberSaveableStateHolder()

    // Every screen on the stack gets its own ViewModel store, keyed by everything its
    // ViewModels are bound to. The active cluster is part of every key, so a screen opened
    // on one cluster never hands its state, or its actions, to another.
    val screenStores: ScreenViewModelStores = viewModel()
    // Only the cluster id, so MainScreen does not recompose on every Home state change.
    val activeClusterId by homeViewModel.activeClusterId.collectAsStateWithLifecycle()
    val clustersLoaded by homeViewModel.clustersLoaded.collectAsStateWithLifecycle()
    val clusterKey = activeClusterId.orEmpty()
    val liveScreenKeys = backStack.screens.mapNotNull { it.storeKey(clusterKey) }.toSet()
    // Runs after the screen that was left has already gone from composition, so its
    // ViewModels are cleared (streams, sessions and native terminals released) only once
    // nothing on screen uses them.
    var transitionRunning by remember { mutableStateOf(false) }
    LaunchedEffect(liveScreenKeys, clustersLoaded, transitionRunning) {
        if (clustersLoaded && !transitionRunning) screenStores.retainOnly(liveScreenKeys)
    }

    val messenger = remember { AppMessenger() }
    // The only collector of Home's effects. They come from a Channel, which hands each event to
    // exactly one collector, so a second collector elsewhere silently took half of them.
    LaunchedEffect(homeViewModel.effects) {
        homeViewModel.effects.collect { effect ->
            when (effect) {
                is HomeUiEffect.ShowMessage -> messenger.show(effect.message)

                HomeUiEffect.NavigateToHome -> {
                    backStack.clear()
                    showPortForwardSessions = false
                    currentDestination = Destination.Home
                }
            }
        }
    }

    // Registered before any screen's own handler, so a screen that handles Back itself
    // (a terminal's keyboard, say) still gets it first.
    BackHandler(enabled = backStack.current != null) { backStack.pop() }

    val screen = backStack.current
    val depth = backStack.screens.size
    var previousDepth by remember { mutableIntStateOf(depth) }
    SideEffect { previousDepth = depth }
    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    CompositionLocalProvider(LocalAppMessenger provides messenger) {
        Box(modifier = modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    val direction = if (depth > previousDepth) 1 else -1
                    (slideInHorizontally(spatialSpec) { it / SLIDE_FRACTION * direction } +
                            fadeIn(effectsSpec)) togetherWith
                            (slideOutHorizontally(spatialSpec) { -it / SLIDE_FRACTION * direction } +
                                    fadeOut(effectsSpec))
                },
                label = "screens",
                modifier = Modifier.fillMaxSize(),
            ) { target ->
                LaunchedEffect(transition.isRunning) { transitionRunning = transition.isRunning }
                if (target == null) {
                    MainTopLevelScaffold(
                        homeViewModel = homeViewModel,
                        currentDestination = currentDestination,
                        onSelectDestination = { currentDestination = it },
                        onOpen = backStack::push,
                        activeForwardCount = portForwardSessionsState.activeCount,
                        onOpenPortForwardSessions = { showPortForwardSessions = true },
                        tabStateHolder = tabStateHolder,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (!clustersLoaded) {
                    LoadingContent(modifier = Modifier.fillMaxSize())
                } else {
                    ScreenContent(
                        screen = target,
                        homeViewModel = homeViewModel,
                        stores = screenStores,
                        clusterKey = clusterKey,
                        onOpen = backStack::push,
                        onNavigateBack = backStack::pop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            AppSnackbarHost(
                messenger = messenger,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = if (screen == null) NAVIGATION_BAR_HEIGHT else 0.dp),
            )
        }

        if (showPortForwardSessions) {
            MainPortForwardSessionsEntry(
                onDismiss = { showPortForwardSessions = false },
            )
        }
    }
}

private const val SLIDE_FRACTION = 4
private val NAVIGATION_BAR_HEIGHT = 80.dp

@Composable
private fun ScreenContent(
    screen: Screen,
    homeViewModel: HomeViewModel,
    stores: ScreenViewModelStores,
    clusterKey: String,
    onOpen: (Screen) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    /** Gives [content]'s ViewModels the store of this screen, see [Screen.storeKey]. */
    @Composable
    fun Scoped(content: @Composable () -> Unit) =
        ScreenViewModelScope(
            key = checkNotNull(screen.storeKey(clusterKey)),
            stores = stores,
            content = content
        )

    when (screen) {
        is Screen.ResourceList -> Scoped {
            val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
            ResourceListDestination(
                screen = screen,
                clusterId = homeUiState.activeCluster?.id,
                initialNamespace = namespaceOrNull(homeUiState.selectedNamespace),
                onNavigateBack = onNavigateBack,
                onOpen = onOpen,
                modifier = modifier,
            )
        }

        is Screen.ResourceDetail -> Scoped {
            ResourceDetailDestination(
                screen = screen,
                onNavigateBack = onNavigateBack,
                onOpen = onOpen,
                modifier = modifier,
            )
        }

        is Screen.CreateResource -> Scoped {
            CreateResourceDestination(
                screen = screen,
                homeViewModel = homeViewModel,
                onDismiss = onNavigateBack,
                modifier = modifier,
            )
        }

        is Screen.EditResource -> Scoped {
            EditResourceDestination(
                screen = screen,
                homeViewModel = homeViewModel,
                onDismiss = onNavigateBack,
                modifier = modifier,
            )
        }

        // Scoped so the logcat process it streams from stops when the screen is left.
        Screen.Logcat -> Scoped {
            val logcatViewModel: LogcatViewModel = hiltViewModel()
            LogcatRoute(
                viewModel = logcatViewModel,
                onNavigateBack = onNavigateBack,
                modifier = modifier
            )
        }

        // Its state is the Activity-scoped HomeViewModel's.
        Screen.ManageClusters -> {
            val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
            ManageClustersScreen(
                uiState = uiState,
                onAction = homeViewModel::onAction,
                onNavigateBack = onNavigateBack,
                modifier = modifier,
            )
        }

        Screen.OpenSourceLicenses -> OpenSourceLicensesScreen(
            onNavigateBack = onNavigateBack,
            modifier = modifier
        )
    }
}
