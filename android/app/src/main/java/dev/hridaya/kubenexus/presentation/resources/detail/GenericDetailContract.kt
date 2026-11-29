package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails

data class GenericDetailUiState(
    val name: String,
    val namespace: String,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val details: GenericObjectDetails? = null,
    val errorMessage: String? = null,
    /** Set when a refresh failed but [details] from an earlier load are still shown. */
    val staleNotice: String? = null,
)

sealed interface GenericDetailUiAction {
    data object Refresh : GenericDetailUiAction
}
