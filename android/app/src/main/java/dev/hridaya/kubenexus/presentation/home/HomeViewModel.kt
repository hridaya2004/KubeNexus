package dev.hridaya.kubenexus.presentation.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.onError
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.clusters.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObserveLastSyncedUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.kinds.troubled
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val activeCluster: ActiveCluster,
    private val observeLastSynced: ObserveLastSyncedUseCase,
    private val observeLiveIssue: ObserveLiveIssueUseCase,
    private val observeResources: ObserveResourcesUseCase,
    private val observeNamespaceFilter: ObserveNamespaceFilterUseCase,
    customResourceCatalog: CustomResourceCatalog,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val customResources = customResourceCatalog.presentations
    val allKinds = customResourceCatalog.allKinds

    private val _messages = Channel<UiText>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var refreshJob: Job? = null

    init {
        observeLastRefresh()
        observeTroubledPods()
        observeConnection()
    }

    /** Follows when the active cluster's pods were last read, and reads them the first time. */
    private fun observeLastRefresh() {
        viewModelScope.launch(dispatcherProvider.main) {
            activeCluster.state.map { it.cluster?.id }.distinctUntilChanged().collectLatest { clusterId ->
                _uiState.update {
                    it.copy(isRefreshing = false, lastRefreshedAt = null, troubledPods = emptyList())
                }
                if (clusterId == null) return@collectLatest
                val lastRefresh =
                    observeLastSynced(clusterId, ResourceKinds.Pods).catch { cause ->
                        Log.w(TAG, LogSanitizer.withStackTrace("Could not load workloads", cause))
                    }
                if (lastRefresh.firstOrNull() == null) refresh(showIndicator = false)
                lastRefresh.filterNotNull().collect { time ->
                    _uiState.update { it.copy(lastRefreshedAt = time) }
                }
            }
        }
    }

    /** Only while a tab that uses this is shown, as it keeps a watch on the cluster open. */
    private fun observeTroubledPods() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                activeCluster.state.map { it.cluster?.id }.distinctUntilChanged()
                    .flatMapLatest { clusterId -> if (clusterId == null) emptyFlow() else troubledPods(clusterId) }
                    .collect { pods -> _uiState.update { it.copy(troubledPods = pods) } }
            }
        }
    }

    /**
     * Asks whether the cluster answers when the app is shown, and when the watch [observeTroubledPods]
     * holds open breaks or recovers. Nothing is asked in between.
     */
    private fun observeConnection() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                activeCluster.state.mapNotNull { it.cluster?.id }.distinctUntilChanged()
                    .flatMapLatest { observeLiveIssue(it, ResourceKinds.Pods, NamespaceScope.All) }
                    .map { issue -> issue != null }
                    .distinctUntilChanged()
                    .collect {
                        // While connecting, the cluster is already being asked.
                        if (activeCluster.state.value.status != ClusterConnectionStatus.CONNECTING) {
                            activeCluster.recheck()
                        }
                    }
            }
        }
    }

    private fun troubledPods(clusterId: String): Flow<List<ResourceRow>> =
        combine(
            observeResources(clusterId, ResourceKinds.Pods, NamespaceScope.All),
            observeNamespaceFilter(clusterId).map { it.selected },
        ) { pods, selected ->
            pods.troubled(selected).map { it.withStatus() }
        }.distinctUntilChanged()

    /** Says what is wrong with the pod, in place of the address its list gives. */
    private fun ResourceRow.withStatus(): ResourceRow =
        copy(details = listOfNotNull(statusLabel?.let { RowDetail(it) }) + details.take(1))

    fun onAction(action: HomeUiAction) {
        when (action) {
            is HomeUiAction.RefreshWorkloads -> refresh()
            is HomeUiAction.OpenFabMenu -> _uiState.update { it.copy(showsFabMenu = true) }
            is HomeUiAction.DismissFabMenu -> _uiState.update { it.copy(showsFabMenu = false) }
        }
    }

    /**
     * Fetches the cluster's workloads. A first load passes [showIndicator] false, as the cluster
     * card already says it is connecting.
     */
    private fun refresh(showIndicator: Boolean = true) {
        val clusterId = activeCluster.state.value.cluster?.id ?: return
        _uiState.update { it.copy(isRefreshing = showIndicator) }
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(dispatcherProvider.main) {
            val result = activeCluster.refresh()
            if (activeCluster.state.value.cluster?.id != clusterId) return@launch
            _uiState.update { it.copy(isRefreshing = false) }
            result.onError { error ->
                _messages.send(
                    if (error is AppError.Forbidden) {
                        uiText(error.message)
                    } else {
                        uiText(R.string.home_couldnt_refresh_the_cluster_check)
                    },
                )
            }
        }
    }

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/HomeViewModel"
    }
}
