package dev.hridaya.kubenexus.presentation.namespaces

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.KubeObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.usecase.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.SyncResourcesUseCase
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Everything inside one namespace: the cached objects of every namespaced kind the app lists,
 * grouped by kind. Synced when the cache has nothing to show, and after that only on [NamespaceResourcesUiAction.Refresh].
 */
@HiltViewModel(assistedFactory = NamespaceResourcesViewModel.Factory::class)
class NamespaceResourcesViewModel @AssistedInject constructor(
    @Assisted("clusterId") private val clusterId: String?,
    @Assisted("namespace") private val namespace: String,
    private val observeResources: ObserveResourcesUseCase,
    private val syncResources: SyncResourcesUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("clusterId") clusterId: String?,
            @Assisted("namespace") namespace: String,
        ): NamespaceResourcesViewModel
    }

    private val presentations = ResourceCatalog.all.filter { it.kind.type.namespaced }
    private val scope = NamespaceScope.Only(namespace)

    private val _uiState = MutableStateFlow(NamespaceResourcesUiState(namespace))
    val uiState: StateFlow<NamespaceResourcesUiState> = _uiState.asStateFlow()

    private var syncJob: Job? = null
    private var firstLoadDone = false

    init {
        observeCachedRows()
    }

    fun onAction(action: NamespaceResourcesUiAction) {
        when (action) {
            NamespaceResourcesUiAction.Refresh -> sync()
        }
    }

    private fun observeCachedRows() {
        viewModelScope.launch(dispatcherProvider.main) {
            combine(presentations.map(::rowsOf)) { rowsByKind ->
                presentations.zip(rowsByKind.toList())
                    .filter { (_, rows) -> rows.isNotEmpty() }
                    .map { (presentation, rows) -> NamespaceSection(presentation, rows) }
            }.flowOn(dispatcherProvider.default).collect { sections ->
                _uiState.update { it.copy(sections = sections, isCacheLoaded = true) }
                if (!firstLoadDone) {
                    firstLoadDone = true
                    if (sections.isEmpty()) sync()
                }
            }
        }
    }

    /** One request per kind, all at once; a failed kind keeps its cached objects. */
    private fun sync() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(isSyncing = true) }
            val failed = presentations
                .map { presentation ->
                    async {
                        syncResources(
                            clusterId,
                            presentation.kind,
                            scope
                        )
                    }
                }
                .awaitAll()
                .count { it is Result.Error }
            _uiState.update { it.copy(isSyncing = false, failedKinds = failed) }
        }
    }

    private fun rowsOf(presentation: ResourcePresentation<*>): Flow<List<ResourceRow>> =
        typedRowsOf(presentation)

    private fun <S : KubeObjectSummary> typedRowsOf(presentation: ResourcePresentation<S>): Flow<List<ResourceRow>> =
        observeResources(clusterId, presentation.kind, scope)
            .map { items -> items.map(presentation::row) }
}
