package dev.hridaya.kubenexus.presentation.services.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.ResolveServiceForwardTargetUseCase
import dev.hridaya.kubenexus.domain.portforward.ServiceForward
import dev.hridaya.kubenexus.domain.portforward.StartServicePortForwardUseCase
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.presentation.portforward.PortForwardUiState
import dev.hridaya.kubenexus.presentation.portforward.takenLocalPorts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = ServicePortForwardViewModel.Factory::class)
class ServicePortForwardViewModel @AssistedInject constructor(
    @Assisted("serviceName") private val serviceName: String,
    @Assisted("namespace") private val namespace: String,
    observeSessions: ObservePortForwardSessionsUseCase,
    private val resolveServiceForwardTargetUseCase: ResolveServiceForwardTargetUseCase,
    private val startServicePortForward: StartServicePortForwardUseCase,
    private val activeCluster: ActiveCluster,
    @param:ApplicationScope private val externalScope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("serviceName") serviceName: String,
            @Assisted("namespace") namespace: String,
        ): ServicePortForwardViewModel
    }

    private val _uiState = MutableStateFlow(PortForwardUiState())
    val uiState: StateFlow<PortForwardUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            // Forwards are tracked process-wide; only show the ones opened on this cluster.
            combine(observeSessions(), activeCluster.state) { sessions, active ->
                sessions to active.cluster?.id
            }.collect { (sessions, clusterId) ->
                val serviceForwards = sessions.filter {
                    it.clusterId == clusterId &&
                        it.namespace == namespace &&
                        it.serviceName == serviceName
                }
                val takenLocalPorts = sessions.takenLocalPorts()
                _uiState.update {
                    it.copy(forwards = serviceForwards, takenLocalPorts = takenLocalPorts)
                }
            }
        }
    }

    fun start(service: ServiceDetails, localPort: Int, servicePort: Int) {
        if (_uiState.value.isStarting) return
        _uiState.update { it.copy(isStarting = true, error = null) }

        externalScope.launch(dispatcherProvider.io) {
            val clusterId = activeCluster.id()
            val result = resolveServiceForwardTargetUseCase(clusterId, service, servicePort)
                .flatMap { target ->
                    startServicePortForward(
                        clusterId = clusterId,
                        forward = ServiceForward(
                            namespace = namespace,
                            serviceName = serviceName,
                            localPort = localPort,
                            servicePort = servicePort,
                            target = target,
                        ),
                    )
                }
            _uiState.update {
                it.copy(isStarting = false, error = result.exceptionOrNull()?.message)
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}
