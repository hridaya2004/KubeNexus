package dev.hridaya.kubenexus.presentation.resources.list

import dev.hridaya.kubenexus.presentation.resources.ResourceRow

data class ResourceListUiState(
    val rows: List<ResourceRow> = emptyList(),
    val namespaces: List<String> = emptyList(),
    /** The namespaces the list is limited to; empty means every namespace. */
    val selectedNamespaces: Set<String> = emptySet(),
    val pinnedNamespaces: Set<String> = emptySet(),
    val showSystemNamespaces: Boolean = false,
    val lastSyncedAt: Long? = null,
    val isCacheLoaded: Boolean = false,
    val isSyncing: Boolean = false,
    val syncFailed: Boolean = false,
    /** Namespaces whose last sync failed; rows from the cache may still be on screen. */
    val failedSyncCount: Int = 0,
    val isOffline: Boolean = false,
) {
    /** Nothing to show yet: the cache is still loading, or empty while a sync runs. */
    val isLoading: Boolean
        get() = rows.isEmpty() && (!isCacheLoaded || isSyncing)

    /** A sync is refreshing rows that are already on screen. */
    val isRefreshing: Boolean
        get() = isSyncing && rows.isNotEmpty()

    /** The last sync failed and nothing is cached to fall back on. */
    val showsSyncError: Boolean
        get() = syncFailed && rows.isEmpty() && !isSyncing

    /** Some namespaces failed to refresh while rows from the cache are still shown. */
    val syncIssue: String?
        get() = when {
            failedSyncCount == 0 || showsSyncError -> null
            selectedNamespaces.size > 1 -> "$failedSyncCount of ${selectedNamespaces.size} namespaces didn't refresh"
            else -> "Couldn't refresh \u00b7 showing saved data"
        }

    /** Rows then come from several namespaces, so each shows its own. */
    val showsNamespaces: Boolean
        get() = selectedNamespaces.size != 1
}

sealed interface ResourceListUiAction {
    data object Refresh : ResourceListUiAction
    data class ToggleNamespace(val namespace: String) : ResourceListUiAction
    data class SetNamespaces(val namespaces: Set<String>) : ResourceListUiAction
    data class TogglePinned(val namespace: String) : ResourceListUiAction
    data class SetShowSystemNamespaces(val show: Boolean) : ResourceListUiAction
}
