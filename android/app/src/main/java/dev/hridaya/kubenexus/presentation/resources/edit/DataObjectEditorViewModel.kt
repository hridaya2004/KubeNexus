package dev.hridaya.kubenexus.presentation.resources.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.DataEntryDraft
import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.usecase.CreateDataObjectUseCase
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.UpdateDataObjectUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Creates or edits one object of a [GenericKind] that holds key/value data. With [editName]
 * set it loads that object and saves only what changed; without it the form starts empty.
 *
 * The form lives only in this view model, never in saved state, because a Secret's values
 * would otherwise be written to disk with the instance state.
 */
@HiltViewModel(assistedFactory = DataObjectEditorViewModel.Factory::class)
class DataObjectEditorViewModel @AssistedInject constructor(
    @Assisted private val kind: GenericKind,
    @Assisted("clusterId") private val clusterId: String?,
    @Assisted("namespace") initialNamespace: String,
    @Assisted("availableNamespaces") availableNamespaces: List<String>,
    @Assisted("name") private val editName: String?,
    private val describeResource: DescribeResourceUseCase,
    private val createDataObject: CreateDataObjectUseCase,
    private val updateDataObject: UpdateDataObjectUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: GenericKind,
            @Assisted("clusterId") clusterId: String?,
            @Assisted("namespace") namespace: String,
            @Assisted("availableNamespaces") availableNamespaces: List<String>,
            @Assisted("name") name: String?,
        ): DataObjectEditorViewModel
    }

    private val isEdit = editName != null
    private var nextId = 0
    private var original: GenericObjectDetails? = null

    private val _uiState = MutableStateFlow(
        DataObjectEditorUiState(
            kindName = kind.type.kind,
            sensitive = kind.sensitive,
            isEdit = isEdit,
            name = editName.orEmpty(),
            namespace = initialNamespace.ifBlank { DEFAULT_NAMESPACE },
            availableNamespaces = availableNamespaces.filter { it.isNotBlank() && it != ALL_NAMESPACES }
                .distinct(),
            type = if (kind.sensitive) DEFAULT_SECRET_TYPE else "",
            entries = if (isEdit) emptyList() else listOf(EntryField(nextId++, "", "")),
            isLoading = isEdit,
        ),
    )
    val uiState: StateFlow<DataObjectEditorUiState> = _uiState.asStateFlow()

    private val _effects = Channel<DataObjectEditorUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        if (isEdit) load()
    }

    fun onAction(action: DataObjectEditorUiAction) {
        when (action) {
            is DataObjectEditorUiAction.NameChanged -> edit { it.copy(name = action.name) }
            is DataObjectEditorUiAction.NamespaceChanged -> edit { it.copy(namespace = action.namespace) }
            is DataObjectEditorUiAction.TypeChanged -> edit { it.copy(type = action.type) }
            DataObjectEditorUiAction.AddEntry -> edit {
                it.copy(entries = it.entries + EntryField(nextId++, "", ""))
            }

            is DataObjectEditorUiAction.RemoveEntry -> edit {
                it.copy(entries = it.entries.filterNot { entry -> entry.id == action.id })
            }

            is DataObjectEditorUiAction.KeyChanged -> editEntry(action.id) { it.copy(key = action.key) }
            is DataObjectEditorUiAction.ValueChanged -> editEntry(action.id) { it.copy(value = action.value) }
            DataObjectEditorUiAction.Save -> save()
            DataObjectEditorUiAction.DismissError -> _uiState.update { it.copy(errorMessage = null) }
            DataObjectEditorUiAction.Retry -> load()
        }
    }

    private fun edit(change: (DataObjectEditorUiState) -> DataObjectEditorUiState) =
        _uiState.update { change(it).copy(fieldErrors = emptyMap()) }

    private fun editEntry(id: Int, change: (EntryField) -> EntryField) = edit { state ->
        state.copy(entries = state.entries.map { if (it.id == id) change(it) else it })
    }

    private fun load() {
        val name = editName ?: return
        _uiState.update { it.copy(isLoading = true, loadFailed = false, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            val result = describeResource(clusterId, kind, _uiState.value.namespace, name)
            when (result) {
                is Result.Success -> {
                    val details = result.data
                    original = details
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            type = details.type.orEmpty(),
                            entries = details.entries
                                .filter { entry -> entry.value != null }
                                .map { entry ->
                                    EntryField(
                                        nextId++,
                                        entry.key,
                                        entry.value.orEmpty()
                                    )
                                },
                            binaryEntries = details.entries.filter { entry -> entry.value == null },
                        )
                    }
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadFailed = true,
                        errorMessage = result.error.message
                    )
                }

                is Result.Loading -> Unit
            }
        }
    }

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.loadFailed) return
        val draft = DataObjectDraft(
            namespace = state.namespace,
            name = state.name,
            type = state.type,
            entries = state.entries.map { DataEntryDraft(it.key, it.value) },
        )
        val reserved = state.binaryEntries.map { it.key }.toSet()
        val errors = draft.validate(reservedKeys = reserved)
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            val before = original
            val result = if (before != null) {
                updateDataObject(clusterId, kind, before, draft)
            } else {
                createDataObject(clusterId, kind, draft)
            }
            when (result) {
                is Result.Success -> {
                    val message = if (isEdit) null else "${kind.type.kind} '${draft.name}' created"
                    _effects.send(DataObjectEditorUiEffect.Saved(message))
                    _uiState.update { it.copy(isSaving = false) }
                }

                is Result.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.error.message)
                }

                is Result.Loading -> Unit
            }
        }
    }

    private companion object {
        const val DEFAULT_NAMESPACE = "default"
        const val ALL_NAMESPACES = "All Namespaces"
        const val DEFAULT_SECRET_TYPE = "Opaque"
    }
}
