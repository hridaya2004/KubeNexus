package dev.hridaya.kubenexus.presentation.services.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Detail screen for one Service, from where its ports can be forwarded. */
@HiltViewModel(assistedFactory = ServiceDetailViewModel.Factory::class)
class ServiceDetailViewModel @AssistedInject constructor(
    @Assisted("serviceName") private val serviceName: String,
    @Assisted("namespace") private val namespace: String,
    private val activeCluster: ActiveCluster,
    detailLoaders: DetailLoaders,
    private val deleteResource: DeleteResourceUseCase,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("serviceName") serviceName: String,
            @Assisted("namespace") namespace: String,
        ): ServiceDetailViewModel
    }

    private val _uiState = MutableStateFlow(
        ServiceDetailUiState(
            serviceName = serviceName,
            namespace = namespace,
        ),
    )
    val uiState: StateFlow<ServiceDetailUiState> = _uiState.asStateFlow()

    private val service = detailLoaders.create(
        scope = viewModelScope,
        kind = ResourceKinds.Services,
        namespace = namespace,
        name = serviceName,
        withEvents = true,
    )

    private val _effects = Channel<ServiceDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<ServiceDetailUiEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            service.state.collect { detail -> _uiState.update { it.copy(detail = detail) } }
        }
        viewModelScope.launch(dispatcherProvider.main) { _uiState.whileSubscribed { service.follow() } }
        service.load()
    }

    fun onAction(action: ServiceDetailUiAction) {
        when (action) {
            ServiceDetailUiAction.Refresh -> service.load()
            ServiceDetailUiAction.LoadPods -> service.loadPods()
            ServiceDetailUiAction.LoadEvents -> service.loadEvents()
            is ServiceDetailUiAction.ShowPortForwardDialog -> _uiState.update {
                it.copy(showsPortForwardDialog = action.shouldShow)
            }

            is ServiceDetailUiAction.ShowDeleteDialog ->
                _uiState.update { it.copy(showsDeleteDialog = action.shouldShow) }

            ServiceDetailUiAction.ConfirmDelete -> delete()
        }
    }

    private fun delete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(showsDeleteDialog = false, isDeleting = true) }
        viewModelScope.launch {
            val result = deleteResource(activeCluster.id(), ResourceKinds.Services, namespace, serviceName)
            _uiState.update { it.copy(isDeleting = false) }
            when (result) {
                is Result.Success -> {
                    val message = uiText(R.string.resources_deleted_named, serviceName)
                    _effects.send(ServiceDetailUiEffect.ShowSnackbar(message))
                    _effects.send(ServiceDetailUiEffect.NavigateBack)
                }

                is Result.Error ->
                    _effects.send(ServiceDetailUiEffect.ShowSnackbar(uiText(result.error.message)))
            }
        }
    }
}
