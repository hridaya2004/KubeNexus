package dev.hridaya.kubenexus.presentation.services.detail

import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

data class ServiceDetailUiState(
    val serviceName: String,
    val namespace: String,
    val detail: DetailState<ServiceDetails> = DetailState(),
    val showsPortForwardDialog: Boolean = false,
    val showsDeleteDialog: Boolean = false,
    val isDeleting: Boolean = false,
)

sealed interface ServiceDetailUiAction {
    data object Refresh : ServiceDetailUiAction
    data object LoadPods : ServiceDetailUiAction
    data object LoadEvents : ServiceDetailUiAction
    data class ShowPortForwardDialog(val shouldShow: Boolean) : ServiceDetailUiAction
    data class ShowDeleteDialog(val shouldShow: Boolean) : ServiceDetailUiAction
    data object ConfirmDelete : ServiceDetailUiAction
}

sealed interface ServiceDetailUiEffect {
    data object NavigateBack : ServiceDetailUiEffect
    data class ShowSnackbar(val message: UiText) : ServiceDetailUiEffect
}
