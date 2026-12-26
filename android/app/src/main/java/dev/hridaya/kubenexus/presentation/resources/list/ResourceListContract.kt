package dev.hridaya.kubenexus.presentation.resources.list

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

data class ResourceListUiState(
    val rows: List<ResourceRow> = emptyList(),
    val namespaces: List<String> = emptyList(),
    /** The namespaces the list is limited to; empty means every namespace. */
    val selectedNamespaces: Set<String> = emptySet(),
    val pinnedNamespaces: Set<String> = emptySet(),
    val showsSystemNamespaces: Boolean = false,
    val isLoaded: Boolean = false,
    val isSyncing: Boolean = false,
    val hasSyncFailed: Boolean = false,
    /** Namespaces whose last sync failed; rows already listed may still be on screen. */
    val failedSyncCount: Int = 0,
    val isOffline: Boolean = false,
    /** Why the list has stopped following the cluster live, while it is still showing what it had. */
    val liveIssue: String? = null,
    /** The outcome of an action, to show once. */
    val message: UiText? = null,
) {
    /** Nothing to show yet: the first list is still loading, or empty while a sync runs. */
    val isLoading: Boolean
        get() = rows.isEmpty() && (!isLoaded || isSyncing)

    /** A sync is refreshing rows that are already on screen. */
    val isRefreshing: Boolean
        get() = isSyncing && rows.isNotEmpty()

    /** The last sync failed and nothing was listed to fall back on. */
    val showsSyncError: Boolean
        get() = hasSyncFailed && rows.isEmpty() && !isSyncing

    /** Some namespaces failed to refresh while rows already listed are still shown. */
    val syncIssue: UiText?
        get() = when {
            failedSyncCount == 0 || showsSyncError -> null
            selectedNamespaces.size > 1 -> uiText(
                R.string.resources_of_namespaces_didnt_refresh,
                failedSyncCount,
                selectedNamespaces.size,
            )

            else -> uiText(R.string.resources_couldnt_refresh_showing_saved_data)
        }

    /** The banner above the rows: a failed refresh, else a watch that has stopped. */
    val banner: UiText?
        get() = syncIssue ?: liveIssue?.let { uiText(R.string.resources_live_updates_paused, it) }

    /** Rows then come from several namespaces, so each shows its own. */
    val showsNamespaces: Boolean
        get() = selectedNamespaces.size != 1
}

sealed interface ResourceListUiAction {
    data object Refresh : ResourceListUiAction
    data class Delete(val namespace: String, val name: String) : ResourceListUiAction
    data object MessageShown : ResourceListUiAction
    data class ToggleNamespace(val namespace: String) : ResourceListUiAction
    data class SetNamespaces(val namespaces: Set<String>) : ResourceListUiAction
    data class TogglePinned(val namespace: String) : ResourceListUiAction
    data class SetShowSystemNamespaces(val shouldShow: Boolean) : ResourceListUiAction
}
