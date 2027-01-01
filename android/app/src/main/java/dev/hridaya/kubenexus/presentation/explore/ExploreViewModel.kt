package dev.hridaya.kubenexus.presentation.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.explore.GetApiResourcesUseCase
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.presentation.common.uiText
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val activeCluster: ActiveCluster,
    private val getApiResources: GetApiResourcesUseCase,
    private val explainResource: ExplainResourceUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ExploreUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var streamJob: Job? = null
    private var lastRefreshedJob: Job? = null
    private var explainJob: Job? = null
    private var refreshJob: Job? = null
    private var lastObservedClusterId: String? = null
    private var hasCheckedEmptyForCluster = false

    init {
        observeActiveCluster()
    }

    private fun observeActiveCluster() {
        viewModelScope.launch(dispatcherProvider.main) {
            activeCluster.state
                .filter { it.isLoaded }
                .map { it.cluster }
                .distinctUntilChanged()
                .collectLatest { cluster ->
                    _uiState.update { it.copy(activeCluster = cluster) }
                    subscribeToResources(cluster?.id)
                    subscribeToLastRefreshed(cluster?.id)
                }
        }
    }

    private fun subscribeToResources(clusterId: String?) {
        streamJob?.cancel()
        if (lastObservedClusterId != clusterId) {
            lastObservedClusterId = clusterId
            hasCheckedEmptyForCluster = false
            // A refresh still running for the previous cluster must not land on this one.
            refreshJob?.cancel()
            _uiState.update {
                it.copy(
                    isRefreshing = false,
                    isLoading = true,
                    errorMessage = null,
                )
            }
        }
        streamJob = viewModelScope.launch(dispatcherProvider.main) {
            getApiResources.getStream(clusterId).collectLatest { list ->
                _uiState.update { state ->
                    state.copy(
                        resources = list,
                        isLoading = state.isRefreshing && list.isEmpty(),
                    ).refiltered()
                }

                if (!hasCheckedEmptyForCluster) {
                    hasCheckedEmptyForCluster = true
                    if (list.isEmpty() && clusterId != null) {
                        refreshResources(clusterId)
                    }
                }
            }
        }
    }

    private fun subscribeToLastRefreshed(clusterId: String?) {
        lastRefreshedJob?.cancel()
        lastRefreshedJob = viewModelScope.launch(dispatcherProvider.main) {
            getApiResources.getLastRefreshedStream(clusterId).collectLatest { timestamp ->
                _uiState.update { it.copy(lastRefreshedAt = timestamp) }
            }
        }
    }

    fun onAction(action: ExploreUiAction) {
        when (action) {
            is ExploreUiAction.UpdateSearchQuery -> {
                _uiState.update { state ->
                    state.copy(
                        searchQuery = action.query,
                    ).refiltered()
                }
            }

            is ExploreUiAction.SelectCategory -> {
                _uiState.update { state ->
                    state.copy(
                        selectedCategory = action.category,
                    ).refiltered()
                }
            }

            is ExploreUiAction.Refresh -> {
                refreshResources(_uiState.value.activeCluster?.id)
            }

            is ExploreUiAction.SelectResource -> {
                loadExplain(action.resource)
            }

            is ExploreUiAction.DismissExplain -> {
                explainJob?.cancel()
                _uiState.update {
                    it.copy(
                        selectedResource = null,
                        explainDetails = null,
                        fieldSearchQuery = "",
                        filteredFields = emptyList(),
                        explainError = null,
                    )
                }
            }

            is ExploreUiAction.UpdateFieldSearchQuery -> {
                _uiState.update { state ->
                    val fields = state.explainDetails?.fields.orEmpty()
                    val filtered = filterFields(fields, action.query)
                    state.copy(
                        fieldSearchQuery = action.query,
                        filteredFields = filtered,
                    )
                }
            }

            is ExploreUiAction.RetryExplain -> {
                loadExplain(action.resource, forceRefresh = true)
            }
        }
    }

    private fun refreshResources(clusterId: String?) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    isLoading = it.resources.isEmpty(),
                    errorMessage = null,
                )
            }
            when (val result = getApiResources.refresh(clusterId)) {
                is Result.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            resources = result.data,
                            isRefreshing = false,
                            isLoading = false,
                        ).refiltered()
                    }
                }

                is Result.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            isRefreshing = false,
                            isLoading = false,
                            errorMessage = uiText(result.error.message),
                        )
                    }
                    _effects.send(
                        ExploreUiEffect.ShowMessage(
                            if (clusterId == null) {
                                uiText(R.string.explore_connect_to_a_cluster_first)
                            } else {
                                uiText(R.string.explore_couldnt_refresh_your_resources_check)
                            },
                        ),
                    )
                }
            }
        }
    }

    private fun ExploreUiState.refiltered(): ExploreUiState = copy(
        filteredResources = resources.filter(selectedCategory.matches),
        searchResults = search(resources, searchQuery),
    )

    private fun loadExplain(resource: ApiResource, forceRefresh: Boolean = false) {
        explainJob?.cancel()
        val clusterId = _uiState.value.activeCluster?.id

        explainJob = viewModelScope.launch(dispatcherProvider.main) {
            val cached =
                explainResource.getCached(clusterId, resource.name, resource.groupVersion)
            if (cached != null && !forceRefresh) {
                _uiState.update { state ->
                    state.copy(
                        selectedResource = resource,
                        explainDetails = cached,
                        filteredFields = filterFields(cached.fields, state.fieldSearchQuery),
                        isLoadingExplain = false,
                        explainError = null,
                        fieldSearchQuery = "",
                    )
                }
                return@launch
            }

            _uiState.update { state ->
                state.copy(
                    selectedResource = resource,
                    explainDetails = cached,
                    isLoadingExplain = true,
                    explainError = null,
                    fieldSearchQuery = "",
                    filteredFields = cached?.fields.orEmpty(),
                )
            }

            val result = explainResource(
                clusterId,
                resource.name,
                resource.groupVersion,
                forceRefresh,
            )
            showExplainResult(resource, result)
        }
    }

    private suspend fun showExplainResult(resource: ApiResource, result: Result<ResourceExplain>) {
        when (result) {
            is Result.Success -> {
                _uiState.update { state ->
                    state.copy(
                        selectedResource = resource,
                        explainDetails = result.data,
                        filteredFields = filterFields(
                            result.data.fields,
                            state.fieldSearchQuery,
                        ),
                        isLoadingExplain = false,
                        explainError = null,
                    )
                }
            }

            is Result.Error -> {
                _uiState.update { state ->
                    if (state.explainDetails == null) {
                        state.copy(
                            isLoadingExplain = false,
                            explainError = uiText(result.error.message),
                        )
                    } else {
                        state.copy(isLoadingExplain = false)
                    }
                }
                // With nothing on screen the error page already says why.
                if (_uiState.value.explainDetails != null) {
                    _effects.send(
                        ExploreUiEffect.ShowMessage(
                            uiText(R.string.explore_couldnt_load_details_for, resource.kind),
                        ),
                    )
                }
            }
        }
    }

    private fun search(resources: List<ApiResource>, query: String): List<ApiResource> {
        val trimmed = query.trim()
        return resources.filter { resource ->
            trimmed.isEmpty() ||
                resource.name.contains(trimmed, ignoreCase = true) ||
                resource.kind.contains(trimmed, ignoreCase = true) ||
                resource.groupVersion.contains(trimmed, ignoreCase = true) ||
                resource.singularName.contains(trimmed, ignoreCase = true) ||
                resource.shortNames.any { it.contains(trimmed, ignoreCase = true) } ||
                resource.categories.any { it.contains(trimmed, ignoreCase = true) }
        }
    }

    private fun filterFields(fields: List<ResourceField>, query: String): List<ResourceField> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return fields
        return fields.filter { field ->
            field.name.lowercase().contains(trimmed) ||
                field.type.lowercase().contains(trimmed) ||
                field.description.lowercase().contains(trimmed)
        }
    }
}
