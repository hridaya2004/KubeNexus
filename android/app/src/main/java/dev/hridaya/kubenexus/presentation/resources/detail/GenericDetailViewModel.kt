package dev.hridaya.kubenexus.presentation.resources.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.canLeadToPods
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The detail screen of any kind declared with `ResourceKinds.generic`. */
@HiltViewModel(assistedFactory = GenericDetailViewModel.Factory::class)
class GenericDetailViewModel @AssistedInject constructor(
    @Assisted private val kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
    @Assisted("namespace") namespace: String,
    @Assisted("name") name: String,
    detailLoaders: DetailLoaders,
    private val explainResource: ExplainResourceUseCase,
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
    }

    fun onAction(action: GenericDetailUiAction) {
        when (action) {
            GenericDetailUiAction.Refresh -> loader.load()
            GenericDetailUiAction.LoadEvents -> loader.loadEvents()
            GenericDetailUiAction.LoadPods -> loader.loadPods()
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
