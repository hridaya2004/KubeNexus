package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.domain.clusters.LimitedAccess
import dev.hridaya.kubenexus.presentation.common.UiText

data class AddClusterUiState(
    val isSheetOpen: Boolean = false,
    val isConnecting: Boolean = false,
    val kubeconfigInput: String = "",
    val customClusterName: String = "",
    val kubeconfigError: UiText? = null,
    /** The kubeconfig has full control of its cluster, and the user has yet to say what to do about it. */
    val isAdminDialogOpen: Boolean = false,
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
    data object UseAdminKubeconfig : AddClusterUiAction
    data class CreateLimitedAccess(val access: LimitedAccess) : AddClusterUiAction
    data object DismissAdminDialog : AddClusterUiAction
    data object DismissErrorDialog : AddClusterUiAction
}
