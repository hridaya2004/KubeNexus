package dev.hridaya.kubenexus.presentation.clusters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.clusters.components.AddClusterBottomSheet
import dev.hridaya.kubenexus.presentation.clusters.components.AdminAccessDialog
import dev.hridaya.kubenexus.presentation.clusters.components.ErrorDialog
import dev.hridaya.kubenexus.presentation.common.rememberLocalNetworkPermissionRequest
import kotlinx.coroutines.launch

/** The add-cluster sheet and its dialogs, shown over whichever screen opened them. */
@Composable
fun AddClusterHost(viewModel: AddClusterViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val scope = rememberCoroutineScope()
    var isAsking by remember { mutableStateOf(false) }
    val askForLocalNetwork = rememberLocalNetworkPermissionRequest {
        onAction(AddClusterUiAction.Submit)
        isAsking = false
    }

    if (state.isSheetOpen) {
        AddClusterBottomSheet(
            kubeconfigInput = state.kubeconfigInput,
            customClusterName = state.customClusterName,
            kubeconfigError = state.kubeconfigError,
            isConnecting = state.isConnecting || isAsking,
            onKubeconfigChanged = { onAction(AddClusterUiAction.KubeconfigInputChanged(it)) },
            onClusterNameChanged = { onAction(AddClusterUiAction.ClusterNameChanged(it)) },
            onFileImported = { content, name ->
                onAction(
                    AddClusterUiAction.FileImported(
                        content,
                        name,
                    ),
                )
            },
            onFileImportFailed = { onAction(AddClusterUiAction.FileImportFailed(it)) },
            onConnectAndSave = {
                isAsking = true
                scope.launch { askForLocalNetwork(state.kubeconfigInput) }
            },
            onDismiss = { onAction(AddClusterUiAction.Dismiss) },
        )
    }

    if (state.isAdminDialogOpen) {
        AdminAccessDialog(
            onUseAsIs = { onAction(AddClusterUiAction.UseAdminKubeconfig) },
            onCreateLimited = { onAction(AddClusterUiAction.CreateLimitedAccess(it)) },
            onDismiss = { onAction(AddClusterUiAction.DismissAdminDialog) },
        )
    }

    state.errorDialogData?.let { data ->
        ErrorDialog(data = data, onDismiss = { onAction(AddClusterUiAction.DismissErrorDialog) })
    }
}
