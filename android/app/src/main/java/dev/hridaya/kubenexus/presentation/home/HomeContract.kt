package dev.hridaya.kubenexus.presentation.home

import dev.hridaya.kubenexus.presentation.resources.ResourceRow

data class HomeUiState(
    val isRefreshing: Boolean = false,
    val lastRefreshedAt: Long? = null,
    val showsFabMenu: Boolean = false,
    /** The pods that are not well, worst first, in the namespaces the lists are limited to. */
    val troubledPods: List<ResourceRow> = emptyList(),
)

sealed interface HomeUiAction {
    data object RefreshWorkloads : HomeUiAction
    data object OpenFabMenu : HomeUiAction
    data object DismissFabMenu : HomeUiAction
}
