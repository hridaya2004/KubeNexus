package dev.hridaya.kubenexus.presentation.resources.detail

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
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.RestartWorkloadUseCase
import dev.hridaya.kubenexus.domain.resources.ScaleWorkloadUseCase
import dev.hridaya.kubenexus.domain.resources.SetCronJobSuspendedUseCase
import dev.hridaya.kubenexus.domain.resources.SetNodeCordonedUseCase
import dev.hridaya.kubenexus.domain.resources.StartCronJobUseCase
import dev.hridaya.kubenexus.domain.resources.canLeadToPods
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.resources.ObjectChange
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The detail screen of any kind declared with `ResourceKinds.generic`. */
@HiltViewModel(assistedFactory = GenericDetailViewModel.Factory::class)
class GenericDetailViewModel @AssistedInject constructor(
    @Assisted private val kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
    @Assisted("namespace") private val namespace: String,
    @Assisted("name") private val name: String,
    private val activeCluster: ActiveCluster,
    detailLoaders: DetailLoaders,
    private val explainResource: ExplainResourceUseCase,
    private val deleteResource: DeleteResourceUseCase,
    private val scaleWorkload: ScaleWorkloadUseCase,
    private val restartWorkload: RestartWorkloadUseCase,
    private val startCronJob: StartCronJobUseCase,
    private val setCronJobSuspended: SetCronJobSuspendedUseCase,
    private val setNodeCordoned: SetNodeCordonedUseCase,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
            @Assisted("namespace") namespace: String,
            @Assisted("name") name: String,
        ): GenericDetailViewModel
    }

    private val _uiState =
        MutableStateFlow(
            GenericDetailUiState(
                name = name,
                namespace = namespace,
                canShowPods = kind.type.canLeadToPods,
            ),
        )
    val uiState: StateFlow<GenericDetailUiState> = _uiState.asStateFlow()

    private val _effects = Channel<GenericDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<GenericDetailUiEffect> = _effects.receiveAsFlow()

    private var isSchemaChecked = false

    private val loader = detailLoaders.create(
        scope = viewModelScope,
        kind = kind,
        namespace = namespace,
        name = name,
        withEvents = true,
        onLoaded = ::chooseEditor,
    )

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            loader.state.collect { detail -> _uiState.update { it.copy(detail = detail) } }
        }
        viewModelScope.launch(dispatcherProvider.main) { _uiState.whileSubscribed { loader.follow() } }
    }

    fun onAction(action: GenericDetailUiAction) {
        when (action) {
            GenericDetailUiAction.Refresh -> loader.load()
            GenericDetailUiAction.LoadEvents -> loader.loadEvents()
            GenericDetailUiAction.LoadPods -> loader.loadPods()
            is GenericDetailUiAction.Choose -> choose(action.change)

            is GenericDetailUiAction.ScaleInputChanged ->
                _uiState.update { it.copy(scaleInput = action.replicas) }

            GenericDetailUiAction.Dismiss -> _uiState.update { it.copy(confirming = null) }
            GenericDetailUiAction.Confirm -> _uiState.value.confirming?.let(::perform)
        }
    }

    private fun choose(change: ObjectChange) {
        if (change.needsNoQuestion) {
            perform(change)
            return
        }
        _uiState.update {
            val replicas = it.detail.details?.status as? ObjectStatus.Replicas
            it.copy(confirming = change, scaleInput = replicas?.desired ?: 1)
        }
    }

    private fun perform(change: ObjectChange) = when (change) {
        ObjectChange.Scale -> {
            val replicas = _uiState.value.scaleInput
            mutate(
                successMessage = { uiText(R.string.resources_scaled_to_replicas, name, replicas) },
                afterSuccess = loader::load,
            ) { clusterId -> scaleWorkload(clusterId, kind, namespace, name, replicas) }
        }

        ObjectChange.Restart -> mutate(
            successMessage = { uiText(R.string.resources_restarting, name) },
            afterSuccess = loader::load,
        ) { clusterId -> restartWorkload(clusterId, kind, namespace, name) }

        ObjectChange.RunNow -> mutate(
            successMessage = { job -> uiText(R.string.resources_started_job, job) },
            afterSuccess = loader::load,
        ) { clusterId -> startCronJob(clusterId, namespace, name) }

        ObjectChange.Suspend -> setSuspended(true)

        ObjectChange.Resume -> setSuspended(false)

        ObjectChange.Cordon -> setCordoned(true)

        ObjectChange.Uncordon -> setCordoned(false)

        ObjectChange.Delete -> mutate(
            successMessage = { uiText(R.string.resources_deleted_named, name) },
            afterSuccess = { _effects.send(GenericDetailUiEffect.NavigateBack) },
        ) { clusterId -> deleteResource(clusterId, kind, namespace, name) }
    }

    private fun setSuspended(isSuspended: Boolean) = mutate(
        successMessage = {
            uiText(if (isSuspended) R.string.resources_suspended_named else R.string.resources_resumed_named, name)
        },
        afterSuccess = loader::load,
    ) { clusterId -> setCronJobSuspended(clusterId, namespace, name, isSuspended) }

    private fun setCordoned(isCordoned: Boolean) = mutate(
        successMessage = {
            uiText(if (isCordoned) R.string.resources_cordoned_named else R.string.resources_uncordoned_named, name)
        },
        afterSuccess = loader::load,
    ) { clusterId -> setNodeCordoned(clusterId, name, isCordoned) }

    /** Runs one change to the object, says how it went and, on success, runs [afterSuccess]. */
    private fun <T> mutate(
        successMessage: (T) -> UiText,
        afterSuccess: suspend () -> Unit,
        call: suspend (clusterId: String?) -> Result<T>,
    ) {
        if (_uiState.value.isMutating) return
        _uiState.update { it.copy(confirming = null, isMutating = true) }
        viewModelScope.launch {
            val result = call(activeCluster.id())
            _uiState.update { it.copy(isMutating = false) }
            when (result) {
                is Result.Success -> {
                    _effects.send(GenericDetailUiEffect.ShowSnackbar(successMessage(result.data)))
                    afterSuccess()
                }

                is Result.Error ->
                    _effects.send(GenericDetailUiEffect.ShowSnackbar(uiText(result.error.message)))
            }
        }
    }

    /**
     * A kind whose schema has a `data` map is edited as entries; any other as JSON. Secrets are
     * only ever edited as entries, so one without a schema has no editor.
     */
    private suspend fun chooseEditor(clusterId: String?, details: GenericObjectDetails) {
        if (isSchemaChecked) return
        val result = explainResource(clusterId, kind.type.kind, kind.type.apiVersion)
        isSchemaChecked = true
        val hasData = result is Result.Success &&
            result.data.fields.any { it.name == "data" && it.type.startsWith("object") }
        val mode = when {
            hasData -> EditMode.DataEntries
            details.isSensitive -> null
            else -> EditMode.Manifest
        }
        _uiState.update { it.copy(editMode = mode) }
    }
}
