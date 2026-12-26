package dev.hridaya.kubenexus.presentation.namespaces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.resources.GetNamespaceEventsUseCase
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.SyncResourcesUseCase
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.namespaces.map.ResourceMapUiState
import dev.hridaya.kubenexus.presentation.namespaces.map.buildMap
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.groupsWith
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Everything inside one namespace: the live objects of every namespaced kind the app lists,
 * grouped by kind, watched while the screen is shown. Synced when nothing is shown yet, and after that only on [NamespaceResourcesUiAction.Refresh].
 */
@HiltViewModel(assistedFactory = NamespaceResourcesViewModel.Factory::class)
class NamespaceResourcesViewModel @AssistedInject constructor(
    @Assisted private val namespace: String,
    activeCluster: ActiveCluster,
    private val observeResources: ObserveResourcesUseCase,
    private val observeLiveIssue: ObserveLiveIssueUseCase,
    private val syncResources: SyncResourcesUseCase,
    private val getNamespaceEvents: GetNamespaceEventsUseCase,
    customResourceCatalog: CustomResourceCatalog,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(namespace: String): NamespaceResourcesViewModel
    }

    private val clusterId = activeCluster.state.value.cluster?.id
    private val kinds = ResourceCatalog
        .groupsWith(customResourceCatalog.presentations.value)
        .map { group -> group.copy(resources = group.resources.filter { it.isNamespaced }) }
        .filter { it.resources.isNotEmpty() }
    private val presentations = kinds.flatMap { it.resources }
    private val scope = NamespaceScope.Only(namespace)

    private val _uiState = MutableStateFlow(
        NamespaceResourcesUiState(namespace, map = ResourceMapUiState(kinds = kinds)),
    )
    val uiState: StateFlow<NamespaceResourcesUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null
    private var eventsJob: Job? = null
    private var isFirstLoadDone = false

    init {
        observeSections()
        observeMap()
        observeMissingKinds()
    }

    fun onAction(action: NamespaceResourcesUiAction) {
        when (action) {
            NamespaceResourcesUiAction.Refresh ->
                if (_uiState.value.view == NamespaceView.Events) loadEvents() else sync()

            is NamespaceResourcesUiAction.ShowView -> {
                _uiState.update { it.copy(view = action.view) }
                if (action.view == NamespaceView.Events) loadEvents()
            }

            is NamespaceResourcesUiAction.ShowWarningsOnly ->
                _uiState.update { it.copy(showsWarningsOnly = action.showsWarningsOnly) }

            is NamespaceResourcesUiAction.ToggleGroup -> updateMap {
                val isExpanded = action.id in it.expandedGroups
                it.copy(
                    expandedGroups = if (isExpanded) it.expandedGroups - action.id else it.expandedGroups + action.id,
                    selectedId = null,
                )
            }

            is NamespaceResourcesUiAction.SelectNode -> updateMap { it.copy(selectedId = action.id) }
            is NamespaceResourcesUiAction.HideKinds -> updateMap { it.copy(hiddenKinds = action.keys) }
            is NamespaceResourcesUiAction.ShowLatestOnly ->
                updateMap { it.copy(showsLatestOnly = action.showsLatestOnly) }
        }
    }

    private fun updateMap(change: (ResourceMapUiState) -> ResourceMapUiState) =
        _uiState.update { it.copy(map = change(it.map)) }

    private fun observeSections() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                combine(presentations.map(::sectionOf)) { sections ->
                    sections.filter { it.rows.isNotEmpty() }
                }.flowOn(dispatcherProvider.default).collect { sections ->
                    _uiState.update { it.copy(sections = sections, isLoaded = true) }
                    if (!isFirstLoadDone) {
                        isFirstLoadDone = true
                        if (sections.isEmpty()) sync()
                    }
                }
            }
        }
    }

    /** Built only while the map is shown, since every change to an object builds it again. */
    private fun observeMap() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                _uiState
                    .filter { it.view == NamespaceView.Map }
                    .map { Triple(it.sections, it.map.hiddenKinds, it.map.showsLatestOnly) }
                    .distinctUntilChanged()
                    .map { (sections, hiddenKinds, latestOnly) ->
                        buildMap(sections, hiddenKinds, latestOnly)
                    }
                    .flowOn(dispatcherProvider.default)
                    .collect { groups -> updateMap { it.copy(groups = groups) } }
            }
        }
    }

    /** A kind that cannot be listed, such as Secrets without permission, would look like one with no objects. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeMissingKinds() {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                combine(presentations.map { observeLiveIssue(clusterId, it.kind, scope) }) { issues ->
                    presentations.filterIndexed { index, _ -> issues[index] != null }
                }
                    .combine(_uiState.map { it.sections }) { interrupted, sections ->
                        val listed = sections.map { it.presentation }
                        (interrupted - listed.toSet()).map { it.title }
                    }
                    .distinctUntilChanged()
                    // A watch that is re-opened at once is routine.
                    .transformLatest { missing ->
                        if (missing.isNotEmpty()) delay(LIVE_ISSUE_GRACE_MILLIS)
                        emit(missing)
                    }
                    .collect { missing -> updateMap { it.copy(missingKinds = missing) } }
            }
        }
    }

    private fun loadEvents() {
        eventsJob?.cancel()
        eventsJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(isLoadingEvents = true) }
            val result = getNamespaceEvents(clusterId, namespace)
            _uiState.update { it.copy(events = result, isLoadingEvents = false) }
        }
    }

    /** One request per kind, all at once; a failed kind keeps the objects already listed. */
    private fun sync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(isSyncing = true) }
            val failed = presentations
                .map { presentation -> async { syncResources(clusterId, presentation.kind, scope) } }
                .awaitAll()
                .count { it is Result.Error }
            _uiState.update { it.copy(isSyncing = false, failedKinds = failed) }
        }
    }

    private fun sectionOf(presentation: ResourcePresentation<*>): Flow<NamespaceSection> =
        typedSectionOf(presentation)

    private fun <S : KubeObjectSummary> typedSectionOf(presentation: ResourcePresentation<S>): Flow<NamespaceSection> =
        observeResources(clusterId, presentation.kind, scope)
            .map { items -> NamespaceSection(presentation, items.map(presentation::row), items) }

    private companion object {
        const val LIVE_ISSUE_GRACE_MILLIS = 3_000L
    }
}
