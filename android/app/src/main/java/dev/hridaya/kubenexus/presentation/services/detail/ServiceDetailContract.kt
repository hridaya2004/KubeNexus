package dev.hridaya.kubenexus.presentation.services.detail

import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

data class ServiceDetailUiState(
    val serviceName: String,
    val namespace: String,
    val detail: DetailState<ServiceDetails> = DetailState(),
    val showsPortForwardDialog: Boolean = false,
)

sealed interface ServiceDetailUiAction {
    data object Refresh : ServiceDetailUiAction
    data object LoadPods : ServiceDetailUiAction
    data object LoadEvents : ServiceDetailUiAction
    data class ShowPortForwardDialog(val shouldShow: Boolean) : ServiceDetailUiAction
}
