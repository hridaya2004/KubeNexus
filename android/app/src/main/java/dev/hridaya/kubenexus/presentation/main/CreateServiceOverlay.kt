package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.namespaceOrNull
import dev.hridaya.kubenexus.presentation.home.HomeUiAction
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.services.create.CreateServiceRoute
import dev.hridaya.kubenexus.presentation.services.create.CreateServiceUiEffect
import dev.hridaya.kubenexus.presentation.services.create.CreateServiceViewModel

@Composable
internal fun CreateServiceOverlay(
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalAppMessenger.current
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val createServiceViewModel: CreateServiceViewModel = hiltViewModel(
        creationCallback = { factory: CreateServiceViewModel.Factory ->
            factory.create(
                clusterId = homeUiState.activeCluster?.id,
                namespace = namespaceOrNull(homeUiState.selectedNamespace) ?: "default",
                availableNamespaces = homeUiState.availableNamespaces,
            )
        },
    )
    LaunchedEffect(createServiceViewModel.effects) {
        createServiceViewModel.effects.collect { effect ->
            when (effect) {
                is CreateServiceUiEffect.Created -> {
                    onDismiss()
                    messenger.show("Service '${effect.serviceName}' created successfully")
                    homeViewModel.onAction(HomeUiAction.RefreshWorkloads)
                }

                is CreateServiceUiEffect.NamespaceCreated -> {
                    messenger.show("Namespace created")
                }
            }
        }
    }
    CreateServiceRoute(
        viewModel = createServiceViewModel,
        onNavigateBack = onDismiss,
        modifier = modifier,
        targetClusterName = homeUiState.activeCluster?.name,
    )
}
