package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.namespaceOrNull
import dev.hridaya.kubenexus.presentation.deployments.CreateDeploymentRoute
import dev.hridaya.kubenexus.presentation.deployments.CreateDeploymentUiEffect
import dev.hridaya.kubenexus.presentation.deployments.CreateDeploymentViewModel
import dev.hridaya.kubenexus.presentation.home.HomeUiAction
import dev.hridaya.kubenexus.presentation.home.HomeViewModel

@Composable
internal fun CreateDeploymentOverlay(
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalAppMessenger.current
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val createDeploymentViewModel: CreateDeploymentViewModel = hiltViewModel(
        creationCallback = { factory: CreateDeploymentViewModel.Factory ->
            factory.create(
                clusterId = homeUiState.activeCluster?.id,
                namespace = namespaceOrNull(homeUiState.selectedNamespace) ?: "default",
                availableNamespaces = homeUiState.availableNamespaces,
            )
        },
    )
    LaunchedEffect(createDeploymentViewModel.effects) {
        createDeploymentViewModel.effects.collect { effect ->
            when (effect) {
                is CreateDeploymentUiEffect.Created -> {
                    onDismiss()
                    messenger.show("Deployment '${effect.deploymentName}' created successfully")
                    homeViewModel.onAction(HomeUiAction.RefreshWorkloads)
                }

                is CreateDeploymentUiEffect.NamespaceCreated -> {
                    messenger.show("Namespace created")
                }
            }
        }
    }
    CreateDeploymentRoute(
        viewModel = createDeploymentViewModel,
        onNavigateBack = onDismiss,
        modifier = modifier,
        targetClusterName = homeUiState.activeCluster?.name,
    )
}
