package dev.hridaya.kubenexus.presentation.explore

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.presentation.common.UiText

/** The filter chips above the resource list. */
enum class ExploreCategory(@param:StringRes val label: Int, val matches: (ApiResource) -> Boolean) {
    All(R.string.common_all, { true }),
    Namespaced(R.string.explore_namespaced, { it.isNamespaced }),
    Cluster(R.string.common_cluster, { !it.isNamespaced }),
    Core(R.string.explore_core_v1, { it.group.isEmpty() || it.groupVersion == "v1" }),
    Apps(R.string.explore_apps, { it.group.equals("apps", ignoreCase = true) }),
    Batch(R.string.explore_batch, { it.group.equals("batch", ignoreCase = true) }),
    Networking(R.string.common_networking, { it.group.contains("networking", ignoreCase = true) }),
}

data class ExploreUiState(
    val resources: List<ApiResource> = emptyList(),
    val filteredResources: List<ApiResource> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExploreCategory = ExploreCategory.All,
    /** Matches for [searchQuery] across every resource, whatever the selected category. */
    val searchResults: List<ApiResource> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val activeCluster: Cluster? = null,
    val selectedResource: ApiResource? = null,
    val explainDetails: ResourceExplain? = null,
    val fieldSearchQuery: String = "",
    val filteredFields: List<ResourceField> = emptyList(),
    val isLoadingExplain: Boolean = false,
    val explainError: UiText? = null,
    val errorMessage: UiText? = null,
    val lastRefreshedAt: Long? = null,
)

sealed interface ExploreUiAction {
    data class UpdateSearchQuery(val query: String) : ExploreUiAction
    data class SelectCategory(val category: ExploreCategory) : ExploreUiAction
    data object Refresh : ExploreUiAction
    data class SelectResource(val resource: ApiResource) : ExploreUiAction
    data object DismissExplain : ExploreUiAction
    data class UpdateFieldSearchQuery(val query: String) : ExploreUiAction
    data class RetryExplain(val resource: ApiResource) : ExploreUiAction
}

sealed interface ExploreUiEffect {
    data class ShowMessage(val message: UiText) : ExploreUiEffect
}
