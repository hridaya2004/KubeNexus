package dev.hridaya.kubenexus.presentation.home

data class HomeUiState(
    val isRefreshing: Boolean = false,
    val lastRefreshedAt: Long? = null,
    val showsFabMenu: Boolean = false,
)

sealed interface HomeUiAction {
    data object RefreshWorkloads : HomeUiAction
    data object OpenFabMenu : HomeUiAction
    data object DismissFabMenu : HomeUiAction
}
