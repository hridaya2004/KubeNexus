package dev.hridaya.kubenexus.presentation.create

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
import dev.hridaya.kubenexus.domain.create.CreateDraft
import dev.hridaya.kubenexus.domain.create.CreateResourceUseCase
import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.create.hasStarter
import dev.hridaya.kubenexus.domain.create.withRequired
import dev.hridaya.kubenexus.domain.explore.GetResourceSchemaUseCase
import dev.hridaya.kubenexus.domain.namespaces.CreateNamespaceUseCase
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.presentation.common.NamespaceNameValidator
import dev.hridaya.kubenexus.presentation.common.uiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Creates one object in the active cluster: fill in the form that [blank] starts, review its
 * manifest, then apply exactly that text.
 */
@HiltViewModel(assistedFactory = CreateResourceViewModel.Factory::class)
class CreateResourceViewModel @AssistedInject constructor(
    @Assisted blank: CreateDraft,
    private val activeCluster: ActiveCluster,
    private val getNamespaces: GetNamespacesUseCase,
    private val createNewNamespace: CreateNamespaceUseCase,
    private val createResource: CreateResourceUseCase,
    private val getResourceSchema: GetResourceSchemaUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(blank: CreateDraft): CreateResourceViewModel
    }

    private val cluster = activeCluster.state.value.cluster

    private val _uiState =
        MutableStateFlow(CreateResourceUiState(draft = blank, clusterName = cluster?.name))
    val uiState: StateFlow<CreateResourceUiState> = _uiState.asStateFlow()

    private val _effects = Channel<CreateResourceUiEffect>(Channel.BUFFERED)
    val effects: Flow<CreateResourceUiEffect> = _effects.receiveAsFlow()

    private val customType = (blank as? ManifestDraft)?.takeUnless { it.hasStarter }?.type
    private var check: Job? = null

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            getNamespaces(cluster?.id).collect { names ->
                _uiState.update { it.copy(namespaces = names) }
            }
        }
        if (blank is ManifestDraft) loadSchema(blank)
    }

    /** The form works without the schema, so a failure is not worth reporting. */
    private fun loadSchema(draft: ManifestDraft) {
        _uiState.update { it.copy(isLoadingFields = !draft.hasStarter) }
        viewModelScope.launch(dispatcherProvider.main) {
            val schema = (getResourceSchema(cluster?.id, draft.type) as? Result.Success)?.data
            _uiState.update {
                val current = it.draft
                it.copy(
                    schema = schema,
                    isLoadingFields = false,
                    draft = if (schema != null && current is ManifestDraft && !current.hasStarter) {
                        current.withRequired(schema)
                    } else {
                        current
                    },
                )
            }
        }
    }

    fun onAction(action: CreateResourceUiAction) {
        when (action) {
            is CreateResourceUiAction.DraftChanged -> _uiState.update { it.with(action.draft) }
            CreateResourceUiAction.PreviewSubmitted -> preview()
            CreateResourceUiAction.BackToFormClicked -> {
                check?.cancel()
                _uiState.update { it.copy(step = CreateStep.FORM, errorMessage = null) }
            }

            is CreateResourceUiAction.ReviewedYamlChanged -> {
                check?.cancel()
                _uiState.update { it.copy(reviewedYaml = action.value) }
            }

            CreateResourceUiAction.ApplySubmitted -> applyReviewedYaml()
            CreateResourceUiAction.DismissError -> _uiState.update { it.copy(errorMessage = null) }
            CreateResourceUiAction.CreateNamespaceClicked -> _uiState.update {
                it.copy(newNamespace = NewNamespaceUiState())
            }

            is CreateResourceUiAction.NewNamespaceNameChanged -> updateNewNamespace {
                it.copy(name = action.value, error = NamespaceNameValidator.errorFor(action.value))
            }

            CreateResourceUiAction.CreateNamespaceSubmitted -> createNamespace()
            CreateResourceUiAction.DismissCreateNamespaceClicked -> updateNewNamespace { dialog ->
                dialog.takeIf { it.isCreating }
            }
        }
    }

    /** Every edit checks the whole draft, so errors clear as the user types. */
    private fun CreateResourceUiState.with(draft: CreateDraft) =
        copy(draft = draft, fieldErrors = draft.validate(requireAll = hasSubmitted))

    private fun updateNewNamespace(change: (NewNamespaceUiState) -> NewNamespaceUiState?) =
        _uiState.update { it.copy(newNamespace = it.newNamespace?.let(change)) }

    private fun preview() {
        _uiState.update(::previewed)
        val state = _uiState.value
        if (state.step == CreateStep.REVIEW) checkOnCluster(state.reviewedYaml)
    }

    /**
     * Asks the cluster about the manifest while it is being reviewed. Its answer only informs:
     * a cluster may refuse the check itself, as some admission webhooks do, but not the object.
     */
    private fun checkOnCluster(manifest: String) {
        check?.cancel()
        check = viewModelScope.launch(dispatcherProvider.main) {
            val result = createResource.check(cluster?.id, manifest, customType)
            if (result is Result.Error) _uiState.update {
                it.copy(errorMessage = uiText(R.string.create_cluster_check, result.error.message))
            }
        }
    }

    private fun previewed(state: CreateResourceUiState): CreateResourceUiState =
        when (val manifest = createResource.preview(state.draft)) {
            is Result.Success -> state.copy(
                step = CreateStep.REVIEW,
                reviewedYaml = manifest.data,
                errorMessage = null,
            )

            is Result.Error -> state.copy(
                hasSubmitted = true,
                fieldErrors = state.draft.validate(),
                errorMessage = uiText(R.string.create_fix_the_highlighted_fields_to),
            )
        }

    /** On failure the review step, the edited YAML and the form are kept for another try. */
    private fun applyReviewedYaml() {
        val state = _uiState.value
        if (state.isSubmitting || state.reviewedYaml.isBlank()) return
        check?.cancel()

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch(dispatcherProvider.main) {
            val kind = state.draft.kind
            when (val result = createResource(cluster?.id, state.reviewedYaml, customType)) {
                is Result.Success -> {
                    val message = uiText(R.string.common_created, kind, state.draft.name)
                    _effects.send(CreateResourceUiEffect.Created(message))
                    activeCluster.refresh()
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = result.error.message.takeIf(String::isNotBlank)?.let(::uiText)
                            ?: uiText(R.string.create_couldnt_create_the, kind.lowercase()),
                    )
                }
            }
        }
    }

    private fun createNamespace() {
        val dialog = _uiState.value.newNamespace ?: return
        if (dialog.isCreating) return
        val name = dialog.name.trim()
        val error = NamespaceNameValidator.errorFor(name)
        updateNewNamespace { it.copy(isCreating = error == null, error = error) }
        if (error != null) return

        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = createNewNamespace(cluster?.id, name)) {
                is Result.Success -> {
                    _uiState.update {
                        it.with(it.draft.inNamespace(name)).copy(
                            newNamespace = null,
                            namespaces = (it.namespaces + name).distinct(),
                        )
                    }
                    _effects.send(CreateResourceUiEffect.NamespaceCreated(uiText(R.string.create_namespace_created)))
                }

                is Result.Error -> updateNewNamespace {
                    it.copy(
                        isCreating = false,
                        error = result.error.message.takeIf(String::isNotBlank)?.let(::uiText)
                            ?: uiText(R.string.create_couldnt_create_that_namespace),
                    )
                }
            }
        }
    }
}
