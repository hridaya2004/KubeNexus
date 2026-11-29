package dev.hridaya.kubenexus.presentation.resources.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The detail screen of any kind declared with `ResourceKinds.generic`.
 *
 * Nothing is cached or kept across process death: the describe result may hold a Secret's
 * values, so it lives only in this view model's state.
 */
@HiltViewModel(assistedFactory = GenericDetailViewModel.Factory::class)
class GenericDetailViewModel @AssistedInject constructor(
    @Assisted private val kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
    @Assisted("namespace") private val namespace: String,
    @Assisted("name") private val name: String,
    private val getActiveClusterUseCase: GetActiveClusterUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
            @Assisted("namespace") namespace: String,
            @Assisted("name") name: String,
        ): GenericDetailViewModel
    }

    private val _uiState = MutableStateFlow(GenericDetailUiState(name = name, namespace = namespace))
    val uiState: StateFlow<GenericDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun onAction(action: GenericDetailUiAction) {
        when (action) {
            GenericDetailUiAction.Refresh -> load()
        }
    }

    private fun load() {
        _uiState.update {
            it.copy(isRefreshing = it.details != null, isLoading = it.details == null, errorMessage = null)
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcherProvider.main) {
            val clusterId = getActiveClusterUseCase().firstOrNull()?.id
            when (val result = describeResource(clusterId, kind, namespace, name)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        details = result.data,
                        errorMessage = null,
                        staleNotice = null,
                    )
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        // The server's own reason, such as a forbidden Secret, is what helps.
                        errorMessage = if (it.details == null) result.error.message else null,
                        staleNotice = if (it.details != null) STALE_REFRESH_NOTICE else null,
                    )
                }

                is Result.Loading -> Unit
            }
        }
    }

    internal companion object {
        const val STALE_REFRESH_NOTICE = "Couldn't refresh. Showing the last known state."
    }
}
