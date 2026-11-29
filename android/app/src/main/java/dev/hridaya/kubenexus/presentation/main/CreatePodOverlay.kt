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
import dev.hridaya.kubenexus.presentation.pods.create.CreatePodRoute
import dev.hridaya.kubenexus.presentation.pods.create.CreatePodUiEffect
import dev.hridaya.kubenexus.presentation.pods.create.CreatePodViewModel

@Composable
internal fun CreatePodOverlay(
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalAppMessenger.current
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val createPodViewModel: CreatePodViewModel = hiltViewModel(
        creationCallback = { factory: CreatePodViewModel.Factory ->
            factory.create(
                clusterId = homeUiState.activeCluster?.id,
                namespace = namespaceOrNull(homeUiState.selectedNamespace) ?: "default",
                availableNamespaces = homeUiState.availableNamespaces,
            )
        },
    )
    LaunchedEffect(createPodViewModel.effects) {
        createPodViewModel.effects.collect { effect ->
            when (effect) {
                is CreatePodUiEffect.Created -> {
                    onDismiss()
                    messenger.show("Pod '${effect.podName}' created successfully")
                    homeViewModel.onAction(HomeUiAction.RefreshWorkloads)
                }

                is CreatePodUiEffect.NamespaceCreated -> {
                    messenger.show("Namespace created")
                }
            }
        }
    }
    CreatePodRoute(
        viewModel = createPodViewModel,
        onNavigateBack = onDismiss,
        modifier = modifier,
        targetClusterName = homeUiState.activeCluster?.name,
    )
}
