package dev.hridaya.kubenexus.presentation.resources.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.KubeObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.usecase.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.usecase.ObserveLastSyncedUseCase
import dev.hridaya.kubenexus.domain.usecase.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.usecase.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.SelectNamespacesUseCase
import dev.hridaya.kubenexus.domain.usecase.SetNamespacePinnedUseCase
import dev.hridaya.kubenexus.domain.usecase.SetShowSystemNamespacesUseCase
import dev.hridaya.kubenexus.domain.usecase.SyncResourcesUseCase
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The offline-first list behind every resource kind's list screen.
 *
 * The cache is the single source of truth: rows render from it immediately,
 * offline included, and a sync only ever writes to it. The visible namespace is
 * synced whenever the screen is shown ([ResourceListUiAction.Refresh], sent by
 * the route), on every filter change, and when the device comes back online.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel(assistedFactory = ResourceListViewModel.Factory::class)
class ResourceListViewModel @AssistedInject constructor(
    @Assisted private val presentation: ResourcePresentation<*>,
    @Assisted("clusterId") private val clusterId: String?,
    @Assisted("namespace") initialNamespace: String?,
    private val observeResources: ObserveResourcesUseCase,
    private val syncResources: SyncResourcesUseCase,
    private val observeLastSynced: ObserveLastSyncedUseCase,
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
        fun create(
            presentation: ResourcePresentation<*>,
            @Assisted("clusterId") clusterId: String?,
            @Assisted("namespace") namespace: String?,
        ): ResourceListViewModel
    }

    private val namespaced = presentation.kind.type.namespaced

    /** A cluster-scoped kind has no namespaces, so the cluster's selection never applies to it. */
    private val selection: Flow<Set<String>> =
        if (namespaced) {
            observeNamespaceFilter(clusterId).map { it.selected }.distinctUntilChanged()
        } else {
            flowOf(emptySet())
        }

    private val _uiState = MutableStateFlow(ResourceListUiState())
    val uiState: StateFlow<ResourceListUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null

    /** The cache stamps a whole kind, so a sync time only applies to the selection that earned it. */
    private val syncedAt = mutableMapOf<Set<String>, Long>()
    private var cachedKindSyncedAt: Long? = null
    private var openedSelection: Set<String>? = null

    init {
        initialNamespace?.takeIf { namespaced && it.isNotBlank() }
            ?.let { selectNamespaces(clusterId, setOf(it)) }
        observeFilter()
        observeCachedRows()
        observeNamespaces()
        syncOnNamespaceChange()
        resyncOnReconnect()
    }

    fun onAction(action: ResourceListUiAction) {
        when (action) {
            ResourceListUiAction.Refresh -> sync()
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
                    setShowSystemNamespaces(clusterId, action.show)
                }
        }
    }

    private fun observeFilter() {
        viewModelScope.launch(dispatcherProvider.main) {
            observeNamespaceFilter(clusterId).collect { filter ->
                val selected = if (namespaced) filter.selected else emptySet()
                if (openedSelection == null) openedSelection = selected
                _uiState.update {
                    it.copy(
                        selectedNamespaces = selected,
                        pinnedNamespaces = filter.pinned,
                        showSystemNamespaces = filter.showSystem,
                        lastSyncedAt = displayedSyncedAt(selected),
                    )
                }
            }
        }
    }

    private fun displayedSyncedAt(selected: Set<String>): Long? =
        syncedAt[selected] ?: cachedKindSyncedAt.takeIf { selected == openedSelection }

    private fun observeCachedRows() {
        viewModelScope.launch(dispatcherProvider.main) {
            selection
                .flatMapLatest { selected ->
                    combine(
                        rowsIn(presentation, selected),
                        observeLastSynced(clusterId, presentation.kind),
                    ) { rows, lastSyncedAt -> CachedRows(rows, lastSyncedAt) }
                }
                .collect { cached ->
                    cachedKindSyncedAt = cached.lastSyncedAt
                    _uiState.update { state ->
                        state.copy(
                            rows = cached.rows,
                            lastSyncedAt = displayedSyncedAt(state.selectedNamespaces),
                            isCacheLoaded = true,
                        )
                    }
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

    /**
     * The initial selection is synced when the screen is shown, so only later
     * selections are synced here. Quick successive taps on chips sync once.
     */
    private fun syncOnNamespaceChange() {
        viewModelScope.launch(dispatcherProvider.main) {
            selection.drop(1).debounce(SYNC_DEBOUNCE_MS).collect { sync() }
        }
    }

    private fun resyncOnReconnect() {
        viewModelScope.launch(dispatcherProvider.main) {
            var wasOffline = false
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOffline = !online) }
                if (online && wasOffline) sync()
                wasOffline = !online
            }
        }
    }

    /** Replaces any sync still running, whose namespace may no longer be the visible one. */
    private fun sync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(isSyncing = true, syncFailed = false) }
            val selected = selection.first()
            val scopes =
                selected.sorted().map(NamespaceScope::Only).ifEmpty { listOf(NamespaceScope.All) }
            val failures =
                scopes.count { syncResources(clusterId, presentation.kind, it) is Result.Error }
            if (failures == 0) syncedAt[selected] = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    syncFailed = failures > 0,
                    failedSyncCount = failures,
                    lastSyncedAt = displayedSyncedAt(it.selectedNamespaces),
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
        observeResources(
            clusterId,
            presentation.kind,
            scope
        ).map { items -> items.map(presentation::row) }

    private data class CachedRows(val rows: List<ResourceRow>, val lastSyncedAt: Long?)

    private companion object {
        const val SYNC_DEBOUNCE_MS = 300L
    }
}
