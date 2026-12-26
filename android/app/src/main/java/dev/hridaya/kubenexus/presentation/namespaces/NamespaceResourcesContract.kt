package dev.hridaya.kubenexus.presentation.namespaces

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.presentation.namespaces.map.ResourceMapUiState
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/** The objects of one kind inside the namespace. */
data class NamespaceSection(
    val presentation: ResourcePresentation<*>,
    /** What is listed for each of [objects], in the same order. */
    val rows: List<ResourceRow>,
    val objects: List<KubeObjectSummary>,
)

data class NamespaceResourcesUiState(
    val namespace: String,
    /** Only the kinds that have objects in the namespace. */
    val sections: List<NamespaceSection> = emptyList(),
    val isLoaded: Boolean = false,
    val isSyncing: Boolean = false,
    /** Kinds that could not be refreshed; objects already listed, if any, are still shown. */
    val failedKinds: Int = 0,
    val view: NamespaceView = NamespaceView.Resources,
    /** Null while loading. */
    val events: Result<List<K8sEventSummary>>? = null,
    val showsWarningsOnly: Boolean = false,
    val isLoadingEvents: Boolean = false,
    val map: ResourceMapUiState = ResourceMapUiState(),
) {
    val isLoading: Boolean
        get() = sections.isEmpty() && (!isLoaded || isSyncing)

    val isRefreshing: Boolean
        get() = isSyncing && sections.isNotEmpty()

    val objectCount: Int
        get() = sections.sumOf { it.rows.size }
}

enum class NamespaceView(@param:StringRes val label: Int) {
    Resources(R.string.common_resources),
    Map(R.string.namespaces_map),
    Events(R.string.common_events),
}

sealed interface NamespaceResourcesUiAction {
    data object Refresh : NamespaceResourcesUiAction
    data class ShowView(val view: NamespaceView) : NamespaceResourcesUiAction
    data class ShowWarningsOnly(val showsWarningsOnly: Boolean) : NamespaceResourcesUiAction

    /** Expands or collapses a group on the map. */
    data class ToggleGroup(val id: String) : NamespaceResourcesUiAction

    /** Selects an object on the map, or none when [id] is null. */
    data class SelectNode(val id: String?) : NamespaceResourcesUiAction

    /** Leaves the kinds with these keys off the map. */
    data class HideKinds(val keys: Set<String>) : NamespaceResourcesUiAction

    /** Leaves superseded ReplicaSets off the map, or shows them again. */
    data class ShowLatestOnly(val showsLatestOnly: Boolean) : NamespaceResourcesUiAction
}
