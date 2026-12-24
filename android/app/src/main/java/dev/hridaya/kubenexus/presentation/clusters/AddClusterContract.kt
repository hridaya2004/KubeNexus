package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.presentation.common.UiText

data class AddClusterUiState(
    val isSheetOpen: Boolean = false,
    val isConnecting: Boolean = false,
    val kubeconfigInput: String = "",
    val customClusterName: String = "",
    val kubeconfigError: UiText? = null,
    val errorDialogData: ErrorDialogData? = null,
)

sealed interface AddClusterUiAction {
    data object Open : AddClusterUiAction
    data object Dismiss : AddClusterUiAction
    data class KubeconfigInputChanged(val text: String) : AddClusterUiAction
    data class ClusterNameChanged(val name: String) : AddClusterUiAction
    data class FileImported(val content: String, val fileName: String?) : AddClusterUiAction
    data class FileImportFailed(val message: UiText) : AddClusterUiAction
    data object Submit : AddClusterUiAction
    data object DismissErrorDialog : AddClusterUiAction
}
