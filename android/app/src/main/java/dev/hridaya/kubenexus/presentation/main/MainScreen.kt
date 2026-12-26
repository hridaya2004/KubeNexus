package dev.hridaya.kubenexus.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.argocd.install.LocalArgoCdInstaller
import dev.hridaya.kubenexus.presentation.argocd.install.rememberArgoCdInstaller
import dev.hridaya.kubenexus.presentation.clusters.AddClusterHost
import dev.hridaya.kubenexus.presentation.clusters.AddClusterUiAction
import dev.hridaya.kubenexus.presentation.clusters.AddClusterViewModel
import dev.hridaya.kubenexus.presentation.clusters.ClusterDialogsHost
import dev.hridaya.kubenexus.presentation.clusters.ClustersViewModel
import dev.hridaya.kubenexus.presentation.common.AppMessenger
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AppSnackbarHost
import dev.hridaya.kubenexus.presentation.home.HomeUiAction
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsViewModel
import dev.hridaya.kubenexus.presentation.portforward.sessions.rememberPortForwardSessionsState

/** The root of the app: the open screen, with what any screen can show over it. */
@Composable
fun MainScreen(
    clustersViewModel: ClustersViewModel,
    modifier: Modifier = Modifier,
    launchRequest: LaunchRequest? = null,
    onLaunchRequestHandled: () -> Unit = {},
) {
    val resources = LocalResources.current
    val homeViewModel: HomeViewModel = hiltViewModel()
    val addClusterViewModel: AddClusterViewModel = hiltViewModel()
    val portForwardSessionsViewModel: PortForwardSessionsViewModel = hiltViewModel()
    val portForwardSessionsState by rememberPortForwardSessionsState(portForwardSessionsViewModel)
    val navigation = rememberMainNavigation()
    val messenger = remember { AppMessenger() }

    // The only collectors of these: they come from Channels, which hand each event to exactly
    // one collector, so a second one elsewhere would silently take half of them.
    LaunchedEffect(homeViewModel) { homeViewModel.messages.collect { messenger.show(it) } }
    LaunchedEffect(clustersViewModel) { clustersViewModel.messages.collect { messenger.show(it) } }
    LaunchedEffect(addClusterViewModel) {
        addClusterViewModel.added.collect { name ->
            messenger.show(resources.getString(R.string.main_connected_to_named, name))
            navigation.showHome()
        }
    }

    CloseScreensOnClusterChange(clustersViewModel, navigation)
    AskForLocalNetwork(clustersViewModel) { homeViewModel.onAction(HomeUiAction.RefreshWorkloads) }
    PublishLauncherShortcuts(clustersViewModel)
    HandleLaunchRequest(launchRequest, onLaunchRequestHandled, clustersViewModel, navigation)

    CompositionLocalProvider(
        LocalAppMessenger provides messenger,
        LocalArgoCdInstaller provides rememberArgoCdInstaller(messenger),
    ) {
        // The darker backdrop shows around pages while they move.
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            MainNavDisplay(
                navigation = navigation,
                homeViewModel = homeViewModel,
                clustersViewModel = clustersViewModel,
                onAddCluster = { addClusterViewModel.onAction(AddClusterUiAction.Open) },
                activeForwardCount = portForwardSessionsState.badgeCount,
            )

            AddClusterHost(addClusterViewModel)
            ClusterDialogsHost(clustersViewModel)

            AppSnackbarHost(
                messenger = messenger,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(
                        bottom = if (navigation.backStack.lastOrNull() == Screen.TopLevel) {
                            navigationBarHeight()
                        } else {
                            0.dp
                        },
                    ),
            )
        }

        if (navigation.showsPortForwards) {
            MainPortForwardSessionsEntry(onDismiss = { navigation.showsPortForwards = false })
        }
    }
}

/** The height of the bar under the top-level screens: none when the navigation is a side rail. */
@Composable
private fun navigationBarHeight(): Dp =
    when (NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())) {
        NavigationSuiteType.ShortNavigationBarCompact,
        NavigationSuiteType.ShortNavigationBarMedium,
            -> 64.dp

        else -> 0.dp
    }
