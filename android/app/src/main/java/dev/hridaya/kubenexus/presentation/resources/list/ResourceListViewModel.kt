package dev.hridaya.kubenexus.presentation.resources.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.namespaces.SelectNamespacesUseCase
import dev.hridaya.kubenexus.domain.namespaces.SetNamespacePinnedUseCase
import dev.hridaya.kubenexus.domain.namespaces.SetShowSystemNamespacesUseCase
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.SyncResourcesUseCase
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The live list behind every resource kind's list screen.
 *
 * Rows come from the observed list, which the cluster keeps current through a watch while
 * the screen is shown, so rows only appear once the cluster has answered. A selection is synced on its
 * own only while it shows nothing; after that, only on [ResourceListUiAction.Refresh].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = ResourceListViewModel.Factory::class)
class ResourceListViewModel @AssistedInject constructor(
    @Assisted private val presentation: ResourcePresentation<*>,
    activeCluster: ActiveCluster,
    private val observeResources: ObserveResourcesUseCase,
    private val observeLiveIssue: ObserveLiveIssueUseCase,
    private val syncResources: SyncResourcesUseCase,
    private val deleteResource: DeleteResourceUseCase,
    private val getNamespaces: GetNamespacesUseCase,
    private val observeNamespaceFilter: ObserveNamespaceFilterUseCase,
    private val selectNamespaces: SelectNamespacesUseCase,
    private val setNamespacePinned: SetNamespacePinnedUseCase,
    private val setShowSystemNamespaces: SetShowSystemNamespacesUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(presentation: ResourcePresentation<*>): ResourceListViewModel
    }

    private val clusterId = activeCluster.state.value.cluster?.id
    private val isNamespaced = presentation.isNamespaced

    /** A cluster-scoped kind has no namespaces, so the cluster's selection never applies to it. */
    private val selection: Flow<Set<String>> =
        if (isNamespaced) {
            observeNamespaceFilter(clusterId).map { it.selected }.distinctUntilChanged()
        } else {
            flowOf(emptySet())
        }

    private val _uiState = MutableStateFlow(ResourceListUiState())
    val uiState: StateFlow<ResourceListUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null

    private val autoSynced = mutableSetOf<Set<String>>()

    init {
        observeFilter()
        observeRows()
        observeLiveIssues()
        observeNamespaces()
        observeConnectivity()
    }

    fun onAction(action: ResourceListUiAction) {
        when (action) {
            ResourceListUiAction.Refresh -> sync()
            is ResourceListUiAction.Delete -> delete(action.namespace, action.name)
            ResourceListUiAction.MessageShown -> _uiState.update { it.copy(message = null) }
            is ResourceListUiAction.ToggleNamespace -> selectNamespaces(
                clusterId,
                _uiState.value.selectedNamespaces.let {
                    if (action.namespace in it) it - action.namespace else it + action.namespace
                },
            )

            is ResourceListUiAction.SetNamespaces -> selectNamespaces(clusterId, action.namespaces)
            is ResourceListUiAction.TogglePinned -> viewModelScope.launch(dispatcherProvider.main) {
                setNamespacePinned(
                    clusterId,
                    action.namespace,
                    action.namespace !in _uiState.value.pinnedNamespaces,
                )
            }

            is ResourceListUiAction.SetShowSystemNamespaces ->
                viewModelScope.launch(dispatcherProvider.main) {
                    setShowSystemNamespaces(clusterId, action.shouldShow)
                }
        }
    }

    private fun delete(namespace: String, name: String) {
        viewModelScope.launch(dispatcherProvider.main) {
            val result = deleteResource(clusterId, presentation.kind, namespace, name)
            _uiState.update {
                it.copy(
                    message = when (result) {
                        is Result.Success -> uiText(R.string.resources_deleted_named, name)
                        is Result.Error -> uiText(R.string.resources_couldnt_delete, name, result.error.message)
                    },
                )
            }
            if (result is Result.Success) sync()
        }
    }

    private fun observeFilter() {
        viewModelScope.launch(dispatcherProvider.main) {
            observeNamespaceFilter(clusterId).collect { filter ->
                val selected = if (isNamespaced) filter.selected else emptySet()
                _uiState.update {
                    it.copy(
                        selectedNamespaces = selected,
                        pinnedNamespaces = filter.pinned,
                        showsSystemNamespaces = filter.showsSystem,
                    )
                }
            }
        }
    }

    private fun observeRows() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                selection
                    .flatMapLatest { selected ->
                        rowsIn(presentation, selected).map { rows -> ObservedRows(selected, rows) }
                    }
                    .collect { observed ->
                        if (observed.rows.isEmpty() && autoSynced.add(observed.selected)) sync()
                        _uiState.update { state ->
                            state.copy(
                                rows = observed.rows,
                                isLoaded = true,
                            )
                        }
                    }
            }
        }
    }

    /** Only while the screen is shown, like the rows: a list nobody watches has no watch to fail. */
    private fun observeLiveIssues() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                selection
                    .flatMapLatest { selected ->
                        val scopes = selected.sorted().map(NamespaceScope::Only)
                            .ifEmpty { listOf(NamespaceScope.All) }
                        combine(scopes.map { observeLiveIssue(clusterId, presentation.kind, it) }) { issues ->
                            issues.firstOrNull { it != null }
                        }
                    }
                    // A watch that expires and is re-opened at once is routine, so only a
                    // failure that lasts is worth a banner.
                    .transformLatest { issue ->
                        if (issue != null) delay(LIVE_ISSUE_GRACE_MILLIS)
                        emit(issue)
                    }
                    .collect { issue -> _uiState.update { it.copy(liveIssue = issue) } }
            }
        }
    }

    private fun observeNamespaces() {
        viewModelScope.launch(dispatcherProvider.main) {
            getNamespaces(clusterId).collect { namespaces ->
                _uiState.update {
                    it.copy(namespaces = namespaces.filter(String::isNotBlank).distinct().sorted())
                }
            }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch(dispatcherProvider.main) {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOffline = !online) }
            }
        }
    }

    /** Replaces any sync still running, whose namespace may no longer be the visible one. */
    private fun sync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(isSyncing = true, hasSyncFailed = false) }
            val selected = selection.first()
            val scopes =
                selected.sorted().map(NamespaceScope::Only).ifEmpty { listOf(NamespaceScope.All) }
            val failures =
                scopes.count { syncResources(clusterId, presentation.kind, it) is Result.Error }
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    hasSyncFailed = failures > 0,
                    failedSyncCount = failures,
                )
            }
        }
    }

    /** One namespace's flow per selected namespace, merged; every namespace when none is selected. */
    private fun rowsIn(
        presentation: ResourcePresentation<*>,
        selected: Set<String>,
    ): Flow<List<ResourceRow>> =
        if (selected.isEmpty()) {
            rowsIn(presentation, NamespaceScope.All)
        } else {
            combine(selected.map { rowsIn(presentation, NamespaceScope.Only(it)) }) {
                it.toList().flatten()
            }
        }

    private fun <S : KubeObjectSummary> rowsIn(
        presentation: ResourcePresentation<S>,
        scope: NamespaceScope,
    ): Flow<List<ResourceRow>> =
        observeResources(clusterId, presentation.kind, scope)
            .map { items -> items.map(presentation::row) }

    private companion object {
        const val LIVE_ISSUE_GRACE_MILLIS = 3_000L
    }

    private data class ObservedRows(
        val selected: Set<String>,
        val rows: List<ResourceRow>,
    )
}
