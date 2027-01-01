package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.ShortcutManagerCompat
import dev.hridaya.kubenexus.presentation.argocd.install.ArgoCdModule
import dev.hridaya.kubenexus.presentation.clusters.ClustersUiAction
import dev.hridaya.kubenexus.presentation.clusters.ClustersViewModel
import dev.hridaya.kubenexus.presentation.common.rememberLocalNetworkPermissionRequest
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Closes the screens of the cluster left behind when another one becomes active. */
@Composable
internal fun CloseScreensOnClusterChange(
    clustersViewModel: ClustersViewModel,
    navigation: MainNavigation,
) {
    LaunchedEffect(clustersViewModel, navigation) {
        // The first cluster known is no change, so a restored screen is left alone.
        clustersViewModel.loadedState
            .map { it.activeCluster?.id }
            .distinctUntilChanged()
            .drop(1)
            .collect { navigation.closeClusterScreens() }
    }
}

/** Asks for access to the local network if a saved cluster is on it. */
@Composable
internal fun AskForLocalNetwork(clustersViewModel: ClustersViewModel, onAllowed: () -> Unit) {
    val ask = rememberLocalNetworkPermissionRequest { allowed -> if (allowed) onAllowed() }
    // Once per launch: rotating restarts the effect, and Android makes a second refusal final.
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(clustersViewModel) {
        if (hasAsked) return@LaunchedEffect
        val clusters = clustersViewModel.loadedState.first().clusters
        hasAsked = true
        ask(clusters.joinToString { it.serverUrl })
    }
}

/** Keeps the launcher's shortcuts to the saved clusters up to date. */
@Composable
internal fun PublishLauncherShortcuts(clustersViewModel: ClustersViewModel) {
    val context = LocalContext.current
    LaunchedEffect(clustersViewModel) {
        clustersViewModel.loadedState
            .filterNot { it.hasLoadFailed }
            .map { state -> state.clusters.map { it.id to it.name } }
            .distinctUntilChanged()
            .collect { publishLauncherShortcuts(context, it) }
    }
}

/** Does what a notification, a launcher shortcut or a widget opened the app for. */
@Composable
internal fun HandleLaunchRequest(
    request: LaunchRequest?,
    onHandled: () -> Unit,
    clustersViewModel: ClustersViewModel,
    navigation: MainNavigation,
) {
    val context = LocalContext.current
    LaunchedEffect(request) {
        if (request == null) return@LaunchedEffect
        val clusters = clustersViewModel.loadedState.first().clusters
        when (request) {
            LaunchRequest.PortForwards -> navigation.showsPortForwards = true
            LaunchRequest.AppLogs -> {
                navigation.showTabs()
                navigation.open(Screen.Logcat)
                ShortcutManagerCompat.reportShortcutUsed(context, APP_LOGS_SHORTCUT)
            }

            LaunchRequest.ArgoCd -> {
                navigation.showTabs()
                if (ArgoCdModule.isLoaded) {
                    navigation.open(Screen.ArgoApplications)
                } else {
                    // Where it can be installed.
                    navigation.currentDestination = Destination.Explore
                }
            }

            is LaunchRequest.Cluster -> if (clusters.any { it.id == request.id }) {
                navigation.showHome()
                clustersViewModel.onAction(ClustersUiAction.Select(request.id))
                ShortcutManagerCompat.reportShortcutUsed(context, clusterShortcut(request.id))
            }
        }
        onHandled()
    }
}
