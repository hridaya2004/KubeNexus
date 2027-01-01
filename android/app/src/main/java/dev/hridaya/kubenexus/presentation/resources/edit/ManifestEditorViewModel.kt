package dev.hridaya.kubenexus.presentation.resources.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.explore.GetResourceSchemaUseCase
import dev.hridaya.kubenexus.domain.resources.EditableManifest
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GetEditableManifestUseCase
import dev.hridaya.kubenexus.domain.resources.ManifestEdit
import dev.hridaya.kubenexus.domain.resources.UpdateManifestUseCase
import dev.hridaya.kubenexus.presentation.common.diffJson
import dev.hridaya.kubenexus.presentation.common.uiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Edits any kind as a tree of its JSON. Saving sends only what changed, and the API server decides what is
 * allowed, so a field the kind cannot change comes back as an error, not a silent no-op.
 *
 * Like [DataObjectEditorViewModel], the text lives only here and never in saved state.
 */
@HiltViewModel(assistedFactory = ManifestEditorViewModel.Factory::class)
class ManifestEditorViewModel @AssistedInject constructor(
    @Assisted private val kind: GenericKind,
    @Assisted("namespace") private val namespace: String,
    @Assisted("name") private val name: String,
    activeCluster: ActiveCluster,
    private val getEditableManifest: GetEditableManifestUseCase,
    private val updateManifest: UpdateManifestUseCase,
    private val getResourceSchema: GetResourceSchemaUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            kind: GenericKind,
            @Assisted("namespace") namespace: String,
            @Assisted("name") name: String,
        ): ManifestEditorViewModel
    }

    private val clusterId = activeCluster.state.value.cluster?.id
    private var original: EditableManifest? = null
    private var originalRoot: JsonObject = JsonObject(emptyMap())
    private val history = ArrayDeque<JsonObject>()

    private val _uiState = MutableStateFlow(ManifestEditorUiState(kindName = kind.type.kind))
    val uiState: StateFlow<ManifestEditorUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ManifestEditorUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        load()
        loadSchema()
    }

    /** Editing works without the schema, so a failure is not worth reporting. */
    private fun loadSchema() {
        viewModelScope.launch(dispatcherProvider.main) {
            val schema = getResourceSchema(clusterId, kind.type)
            if (schema is Result.Success) _uiState.update { it.copy(schema = schema.data) }
        }
    }

    fun onAction(action: ManifestEditorUiAction) {
        when (action) {
            is ManifestEditorUiAction.Changed -> {
                val state = _uiState.value
                // An edit made while saving would be lost when the screen closes.
                if (!state.isSaving && action.root != state.root) {
                    history.addLast(state.root)
                    show(action.root)
                }
            }

            ManifestEditorUiAction.Undo -> {
                if (!_uiState.value.isSaving) history.removeLastOrNull()?.let(::show)
            }

            ManifestEditorUiAction.Save -> review()
            ManifestEditorUiAction.ConfirmReview -> {
                _uiState.update { it.copy(review = null) }
                save()
            }

            ManifestEditorUiAction.DismissReview -> _uiState.update { it.copy(review = null) }
            ManifestEditorUiAction.DismissError -> _uiState.update { it.copy(errorMessage = null) }
            ManifestEditorUiAction.Retry -> load()
        }
    }

    private fun show(root: JsonObject) {
        _uiState.update {
            it.copy(
                root = root,
                hasChanges = root != originalRoot,
                changeCount = diffJson(originalRoot, root).size,
                canUndo = history.isNotEmpty(),
            )
        }
    }

    private fun parse(manifest: EditableManifest): JsonObject? =
        try {
            Json.parseToJsonElement(manifest.text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }

    private fun load() {
        _uiState.update { it.copy(isLoading = true, hasLoadFailed = false, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = getEditableManifest(clusterId, kind, namespace, name)) {
                is Result.Success -> {
                    val root = parse(result.data)
                    if (root == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                hasLoadFailed = true,
                                errorMessage = uiText(R.string.resources_could_not_read_the, kind.type.kind),
                            )
                        }
                    } else {
                        original = result.data
                        originalRoot = root
                        history.clear()
                        _uiState.update { it.copy(isLoading = false, isOutdated = false) }
                        show(root)
                    }
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasLoadFailed = true,
                        errorMessage = uiText(result.error.message),
                    )
                }
            }
        }
    }

    /** Asks the user to confirm the changes, or saves at once when there are none to show. */
    private fun review() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.hasLoadFailed) return
        val changes = diffJson(originalRoot, state.root)
        if (changes.isEmpty()) save() else _uiState.update { it.copy(review = changes) }
    }

    private fun save() {
        val before = original ?: return
        val state = _uiState.value
        if (state.isSaving || state.isLoading || state.hasLoadFailed) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            val editedText = state.root.toString()
            var result = updateManifest(clusterId, kind, namespace, name, ManifestEdit(before, editedText))
            var isOutdated = false
            if ((result as? Result.Error)?.error is AppError.Conflict) {
                // A version conflict would fail forever. A newer version that reads the same
                // only had its status touched, so the edit is still safe to send against it.
                val latest =
                    (getEditableManifest(clusterId, kind, namespace, name) as? Result.Success)?.data
                if (latest != null) {
                    if (parse(latest) == originalRoot) {
                        original = latest
                        result = updateManifest(
                            clusterId,
                            kind,
                            namespace,
                            name,
                            ManifestEdit(latest, editedText),
                        )
                    } else {
                        isOutdated = true
                    }
                }
            }
            when (val saved = result) {
                is Result.Success -> {
                    _effects.send(ManifestEditorUiEffect.Saved)
                    _uiState.update { it.copy(isSaving = false) }
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        isOutdated = isOutdated,
                        errorMessage = if (isOutdated) {
                            uiText(R.string.resources_this_changed_on_the_cluster, kind.type.kind)
                        } else {
                            uiText(saved.error.message)
                        },
                    )
                }
            }
        }
    }
}
