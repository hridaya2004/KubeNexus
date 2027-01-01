package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.presentation.common.UiText

enum class ClusterTestStatus {
    IDLE,
    TESTING,
    HEALTHY,
    UNHEALTHY,
}

data class ErrorDialogData(val title: UiText, val errorMessage: UiText, val rawErrorTrace: String)

/** The Cluster information sheet for [cluster]: loading, then either [info] or [error]. */
data class ClusterInfoUiState(
    val cluster: Cluster,
    val isLoading: Boolean = true,
    val info: ClusterInfo? = null,
    val error: String? = null,
)

data class ClustersUiState(
    val isLoading: Boolean = true,
    /** The saved clusters could not be read, so an empty [clusters] does not mean there are none. */
    val hasLoadFailed: Boolean = false,
    val clusters: List<Cluster> = emptyList(),
    val activeCluster: Cluster? = null,
    val connectionStatus: ClusterConnectionStatus = ClusterConnectionStatus.OFFLINE,
    /** Live usage of the active cluster; empty when it cannot be read. */
    val usage: List<UsageStat> = emptyList(),
    val testStatuses: Map<String, ClusterTestStatus> = emptyMap(),
    val renaming: Cluster? = null,
    val deleting: Cluster? = null,
    val info: ClusterInfoUiState? = null,
    val error: ErrorDialogData? = null,
)

sealed interface ClustersUiAction {
    data class Select(val clusterId: String) : ClustersUiAction
    data class Test(val clusterId: String) : ClustersUiAction
    data class RequestRename(val cluster: Cluster) : ClustersUiAction
    data object DismissRename : ClustersUiAction
    data class Rename(val clusterId: String, val newName: String) : ClustersUiAction
    data class RequestDelete(val cluster: Cluster) : ClustersUiAction
    data object DismissDelete : ClustersUiAction
    data class Delete(val clusterId: String) : ClustersUiAction
    data class ShowInfo(val cluster: Cluster) : ClustersUiAction
    data object DismissInfo : ClustersUiAction
    data object DismissError : ClustersUiAction
    data object ClearCachedData : ClustersUiAction
}
