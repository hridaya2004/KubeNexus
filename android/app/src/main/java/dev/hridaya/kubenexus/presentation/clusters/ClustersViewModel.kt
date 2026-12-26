package dev.hridaya.kubenexus.presentation.clusters

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.onError
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.clusters.ClearCachedDataUseCase
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.clusters.DeleteClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClustersUseCase
import dev.hridaya.kubenexus.domain.clusters.UpdateClusterNameUseCase
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The saved clusters and everything that can be done with one, for every screen that shows them. */
@HiltViewModel
class ClustersViewModel @Inject constructor(
    private val activeCluster: ActiveCluster,
    private val getClusters: GetClustersUseCase,
    private val getClusterInfo: GetClusterInfoUseCase,
    private val updateClusterName: UpdateClusterNameUseCase,
    private val deleteCluster: DeleteClusterUseCase,
    private val clearCachedClusterData: ClearCachedDataUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ClustersUiState())
    val uiState: StateFlow<ClustersUiState> = _uiState.asStateFlow()

    /** [uiState] from the moment the saved clusters are known. */
    val loadedState: Flow<ClustersUiState> = uiState.filter { !it.isLoading }

    /** Its own state, so what waits for the clusters is not redrawn on every change of [uiState]. */
    val clustersLoaded: StateFlow<Boolean> = uiState
        .map { !it.isLoading }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var infoJob: Job? = null

    init {
        observeClusters()
        observeUsage()
    }

    private fun observeClusters() {
        viewModelScope.launch(dispatcherProvider.main) {
            combine(
                getClusters(),
                activeCluster.state.filter { it.isLoaded },
                ::Pair,
            ).catch { cause ->
                // The cluster list itself failed (e.g. the database). Keep the app usable.
                Log.w(TAG, LogSanitizer.withStackTrace("Could not load clusters", cause))
                _uiState.update { it.copy(isLoading = false) }
            }.collect { (clusters, active) ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        clusters = clusters,
                        activeCluster = active.cluster,
                        connectionStatus = active.status,
                        usage = if (it.activeCluster?.id == active.cluster?.id) it.usage else emptyList(),
                    )
                }
            }
        }
    }

    /**
     * Reads the active cluster's usage each time it becomes connected: when the app opens, after
     * every refresh and when it comes back. The last numbers stay up while it is only refreshing.
     */
    private fun observeUsage() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState
                .map { it.activeCluster?.id to it.connectionStatus }
                .distinctUntilChanged()
                .collectLatest { (clusterId, status) ->
                    when (status) {
                        ClusterConnectionStatus.CONNECTED -> if (clusterId != null) loadUsage(clusterId)
                        ClusterConnectionStatus.CONNECTING -> Unit
                        else -> _uiState.update { it.copy(usage = emptyList()) }
                    }
                }
        }
    }

    private suspend fun loadUsage(clusterId: String) {
        val info = getClusterInfo(clusterId).getOrNull()?.takeIf { it.hasMetrics }
        _uiState.update {
            // What was read from one cluster must not show once another is active.
            if (it.activeCluster?.id == clusterId) it.copy(usage = info?.usageStats().orEmpty()) else it
        }
    }

    fun onAction(action: ClustersUiAction) {
        when (action) {
            is ClustersUiAction.Select -> select(action.clusterId)
            is ClustersUiAction.Test -> test(action.clusterId)
            is ClustersUiAction.RequestRename -> _uiState.update { it.copy(renaming = action.cluster) }
            is ClustersUiAction.DismissRename -> _uiState.update { it.copy(renaming = null) }
            is ClustersUiAction.Rename -> rename(action.clusterId, action.newName)
            is ClustersUiAction.RequestDelete -> _uiState.update { it.copy(deleting = action.cluster) }
            is ClustersUiAction.DismissDelete -> _uiState.update { it.copy(deleting = null) }
            is ClustersUiAction.Delete -> delete(action.clusterId)
            is ClustersUiAction.ShowInfo -> showInfo(action.cluster)
            is ClustersUiAction.DismissInfo -> {
                infoJob?.cancel()
                _uiState.update { it.copy(info = null) }
            }

            is ClustersUiAction.DismissError -> _uiState.update { it.copy(error = null) }
            is ClustersUiAction.ClearCachedData -> clearCachedData()
        }
    }

    private fun select(clusterId: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            activeCluster.switchTo(clusterId).onError { error ->
                showError(
                    title = uiText(R.string.clusters_failed_to_activate_cluster),
                    message = uiText(R.string.clusters_could_not_establish_connection_to),
                    trace = error.message,
                )
            }
        }
    }

    private fun test(clusterId: String) {
        fun show(status: ClusterTestStatus) =
            _uiState.update { it.copy(testStatuses = it.testStatuses + (clusterId to status)) }

        show(ClusterTestStatus.TESTING)
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = activeCluster.test(clusterId)) {
                is Result.Success -> show(ClusterTestStatus.HEALTHY)
                is Result.Error -> {
                    show(ClusterTestStatus.UNHEALTHY)
                    showError(
                        title = uiText(R.string.clusters_connection_check_failed),
                        message = uiText(R.string.clusters_failed_to_connect_to_cluster),
                        trace = result.error.message,
                    )
                }
            }
            delay(TEST_RESULT_VISIBLE_MS)
            _uiState.update { it.copy(testStatuses = it.testStatuses - clusterId) }
        }
    }

    private fun showError(title: UiText, message: UiText, trace: String) =
        _uiState.update { it.copy(error = ErrorDialogData(title, message, trace)) }

    private fun rename(clusterId: String, newName: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            when (updateClusterName(clusterId, newName)) {
                is Result.Success -> _uiState.update { it.copy(renaming = null) }
                is Result.Error -> _messages.send(uiText(R.string.clusters_couldnt_rename_the_cluster))
            }
        }
    }

    private fun delete(clusterId: String) {
        _uiState.update { it.copy(deleting = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            _messages.send(
                when (deleteCluster(clusterId)) {
                    is Result.Success -> uiText(R.string.clusters_cluster_removed)
                    is Result.Error -> uiText(R.string.clusters_couldnt_remove_the_cluster_check)
                },
            )
        }
    }

    private fun showInfo(cluster: Cluster) {
        _uiState.update { it.copy(info = ClusterInfoUiState(cluster)) }
        infoJob?.cancel()
        infoJob = viewModelScope.launch(dispatcherProvider.io) {
            val result = getClusterInfo(cluster.id)
            _uiState.update {
                if (it.info == null) return@update it
                it.copy(
                    info = when (result) {
                        is Result.Success -> ClusterInfoUiState(cluster, false, info = result.data)
                        is Result.Error ->
                            ClusterInfoUiState(cluster, false, error = result.error.message)
                    },
                )
            }
        }
    }

    private fun clearCachedData() {
        viewModelScope.launch(dispatcherProvider.main) {
            _messages.send(
                when (clearCachedClusterData()) {
                    is Result.Success -> uiText(R.string.clusters_cached_cluster_data_cleared)
                    is Result.Error -> uiText(R.string.clusters_couldnt_clear_cached_data)
                },
            )
        }
    }

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/ClustersViewModel"
        const val TEST_RESULT_VISIBLE_MS = 2500L
    }
}
