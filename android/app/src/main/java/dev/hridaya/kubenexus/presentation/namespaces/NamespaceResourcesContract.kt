package dev.hridaya.kubenexus.presentation.namespaces

import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/** The objects of one kind inside the namespace. */
data class NamespaceSection(
    val presentation: ResourcePresentation<*>,
    val rows: List<ResourceRow>,
)

data class NamespaceResourcesUiState(
    val namespace: String,
    /** Only the kinds that have objects in the namespace. */
    val sections: List<NamespaceSection> = emptyList(),
    val isCacheLoaded: Boolean = false,
    val isSyncing: Boolean = false,
    /** Kinds that could not be refreshed; their cached objects, if any, are still shown. */
    val failedKinds: Int = 0,
) {
    val isLoading: Boolean
        get() = sections.isEmpty() && (!isCacheLoaded || isSyncing)

    val isRefreshing: Boolean
        get() = isSyncing && sections.isNotEmpty()

    val objectCount: Int
        get() = sections.sumOf { it.rows.size }
}

sealed interface NamespaceResourcesUiAction {
    data object Refresh : NamespaceResourcesUiAction
}
