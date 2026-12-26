package dev.hridaya.kubenexus.presentation.deployments.detail

import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

data class DeploymentDetailUiState(
    val deploymentName: String,
    val namespace: String,
    val detail: DetailState<DeploymentDetails> = DetailState(),
    val associatedPods: List<Pod> = emptyList(),
    val isPodsLoading: Boolean = false,
    val podsErrorMessage: String? = null,
    val showsScaleDialog: Boolean = false,
    val scaleInput: Int = 1,
    val showsRestartDialog: Boolean = false,
    val showsDeleteDialog: Boolean = false,
    val isMutating: Boolean = false,
)

sealed interface DeploymentDetailUiAction {
    data object Refresh : DeploymentDetailUiAction
    data object OpenScaleDialog : DeploymentDetailUiAction
    data object DismissScaleDialog : DeploymentDetailUiAction
    data class ScaleInputChanged(val replicas: Int) : DeploymentDetailUiAction
    data object ConfirmScale : DeploymentDetailUiAction
    data object OpenRestartDialog : DeploymentDetailUiAction
    data object DismissRestartDialog : DeploymentDetailUiAction
    data object ConfirmRestart : DeploymentDetailUiAction
    data object OpenDeleteDialog : DeploymentDetailUiAction
    data object DismissDeleteDialog : DeploymentDetailUiAction
    data object ConfirmDelete : DeploymentDetailUiAction
}

sealed interface DeploymentDetailUiEffect {
    data object NavigateBack : DeploymentDetailUiEffect
    data class ShowSnackbar(val message: UiText) : DeploymentDetailUiEffect
}
