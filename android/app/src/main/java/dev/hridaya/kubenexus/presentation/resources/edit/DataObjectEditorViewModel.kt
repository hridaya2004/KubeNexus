package dev.hridaya.kubenexus.presentation.resources.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.resources.CreateDataObjectUseCase
import dev.hridaya.kubenexus.domain.resources.DataEntryDraft
import dev.hridaya.kubenexus.domain.resources.DataObjectDraft
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.UpdateDataObjectUseCase
import dev.hridaya.kubenexus.presentation.common.diffJson
import dev.hridaya.kubenexus.presentation.common.uiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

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
    @Assisted("namespace") editNamespace: String?,
    @Assisted("name") private val editName: String?,
    activeCluster: ActiveCluster,
    private val getNamespaces: GetNamespacesUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val createDataObject: CreateDataObjectUseCase,
    private val updateDataObject: UpdateDataObjectUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: GenericKind,
            @Assisted("namespace") namespace: String?,
            @Assisted("name") name: String?,
        ): DataObjectEditorViewModel
    }

    private val clusterId = activeCluster.state.value.cluster?.id
    private val isEdit = editName != null
    private var nextId = 0
    private var original: GenericObjectDetails? = null

    private val _uiState = MutableStateFlow(
        DataObjectEditorUiState(
            kindName = kind.type.kind,
            isSensitive = kind.isSensitive,
            isEdit = isEdit,
            name = editName.orEmpty(),
            namespace = editNamespace ?: K8sNames.DEFAULT_NAMESPACE,
            type = if (kind.isSensitive) DEFAULT_SECRET_TYPE else "",
            entries = if (isEdit) emptyList() else listOf(EntryField(nextId++, "", "")),
            isLoading = isEdit,
            hasChanges = !isEdit,
        ),
    )
    val uiState: StateFlow<DataObjectEditorUiState> = _uiState.asStateFlow()

    private val _effects = Channel<DataObjectEditorUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        if (isEdit) load() else observeNamespaces()
    }

    private fun observeNamespaces() {
        viewModelScope.launch(dispatcherProvider.main) {
            getNamespaces(clusterId).collect { names ->
                _uiState.update { it.copy(availableNamespaces = names) }
            }
        }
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
            DataObjectEditorUiAction.Save -> requestSave()
            DataObjectEditorUiAction.ConfirmReview -> {
                _uiState.update { it.copy(review = null) }
                save()
            }

            DataObjectEditorUiAction.DismissReview -> _uiState.update { it.copy(review = null) }
            DataObjectEditorUiAction.DismissError -> _uiState.update { it.copy(errorMessage = null) }
            DataObjectEditorUiAction.Retry -> load()
        }
    }

    private fun edit(change: (DataObjectEditorUiState) -> DataObjectEditorUiState) =
        _uiState.update { state ->
            val edited = change(state)
            edited.copy(
                fieldErrors = emptyMap(),
                hasChanges = !isEdit || changesOf(edited).isNotEmpty(),
            )
        }

    /** What saving [state] would change; empty for an object that is not being edited. */
    private fun changesOf(state: DataObjectEditorUiState) =
        original?.let { diffJson(snapshot(it), snapshot(draftOf(state))) }.orEmpty()

    private fun editEntry(id: Int, change: (EntryField) -> EntryField) = edit { state ->
        state.copy(entries = state.entries.map { if (it.id == id) change(it) else it })
    }

    private fun load() {
        val name = editName ?: return
        _uiState.update { it.copy(isLoading = true, hasLoadFailed = false, errorMessage = null) }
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
                                        entry.value.orEmpty(),
                                    )
                                },
                            binaryEntries = details.entries.filter { entry -> entry.value == null },
                        )
                    }
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadFailed = true,
                        errorMessage = result.error.message,
                    )
                }
            }
        }
    }

    private fun draftOf(state: DataObjectEditorUiState) = DataObjectDraft(
        namespace = state.namespace,
        name = state.name,
        type = state.type,
        entries = state.entries.map { DataEntryDraft(it.key, it.value) },
    )

    /** Checks the form, then asks the user to confirm an edit's changes before saving. */
    private fun requestSave() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.hasLoadFailed) return
        val errors =
            draftOf(state).validate(reservedKeys = state.binaryEntries.map { it.key }.toSet())
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(fieldErrors = errors) }
            return
        }
        val changes = changesOf(state)
        if (changes.isEmpty()) save() else _uiState.update { it.copy(review = changes) }
    }

    private fun snapshot(details: GenericObjectDetails) = JsonObject(
        mapOf(
            "type" to JsonPrimitive(details.type.orEmpty()),
            "data" to JsonObject(
                details.entries.filter { it.value != null }
                    .associate { it.key to JsonPrimitive(it.value) },
            ),
        ),
    )

    private fun snapshot(draft: DataObjectDraft) = JsonObject(
        mapOf(
            "type" to JsonPrimitive(draft.type),
            "data" to JsonObject(draft.entries.associate { it.key to JsonPrimitive(it.value) }),
        ),
    )

    private fun save() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.hasLoadFailed) return
        val draft = draftOf(state)
        val errors = draft.validate(reservedKeys = state.binaryEntries.map { it.key }.toSet())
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
                    val message = if (isEdit) null else uiText(R.string.common_created, kind.type.kind, draft.name)
                    _effects.send(DataObjectEditorUiEffect.Saved(message))
                    _uiState.update { it.copy(isSaving = false) }
                }

                is Result.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.error.message)
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_SECRET_TYPE = "Opaque"
    }
}
