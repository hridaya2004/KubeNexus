package dev.hridaya.kubenexus.presentation.services.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.resources.detail.DetailLoaders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Detail screen for one Service, from where its ports can be forwarded. */
@HiltViewModel(assistedFactory = ServiceDetailViewModel.Factory::class)
class ServiceDetailViewModel @AssistedInject constructor(
    @Assisted("serviceName") serviceName: String,
    @Assisted("namespace") namespace: String,
    detailLoaders: DetailLoaders,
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

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            service.state.collect { detail -> _uiState.update { it.copy(detail = detail) } }
        }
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
        }
    }
}
