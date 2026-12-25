package dev.hridaya.kubenexus.presentation.create

import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.presentation.common.UiText

/** The two steps of the flow: fill in the form, then review the manifest. */
enum class CreateStep {
    FORM,
    REVIEW,
}

/** The dialog that adds a namespace without leaving the form. */
data class NewNamespaceUiState(
    val name: String = "",
    val error: UiText? = null,
    val isCreating: Boolean = false,
)

data class CreateResourceUiState(
    val draft: ManifestDraft,
    /** What the cluster says the kind can hold, or null while, or if, that is not known. */
    val schema: SchemaNode? = null,
    /** Whether what to ask for is still being read from the cluster. */
    val isLoadingFields: Boolean = false,
    /** The cluster the object will land on. */
    val clusterName: String? = null,
    val namespaces: List<String> = emptyList(),
    val step: CreateStep = CreateStep.FORM,
    /** Whether a preview was asked for, after which empty fields are reported too. */
    val hasSubmitted: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Exactly what the editor shows; it is applied as it is. */
    val reviewedYaml: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: UiText? = null,
    val newNamespace: NewNamespaceUiState? = null,
)

sealed interface CreateResourceUiAction {
    data class DraftChanged(val draft: ManifestDraft) : CreateResourceUiAction
    data object PreviewSubmitted : CreateResourceUiAction
    data object BackToFormClicked : CreateResourceUiAction
    data class ReviewedYamlChanged(val value: String) : CreateResourceUiAction
    data object ApplySubmitted : CreateResourceUiAction
    data object DismissError : CreateResourceUiAction
    data object CreateNamespaceClicked : CreateResourceUiAction
    data class NewNamespaceNameChanged(val value: String) : CreateResourceUiAction
    data object CreateNamespaceSubmitted : CreateResourceUiAction
    data object DismissCreateNamespaceClicked : CreateResourceUiAction
}

sealed interface CreateResourceUiEffect {
    val message: UiText

    /** The object exists, so there is nothing left to do here. */
    data class Created(override val message: UiText) : CreateResourceUiEffect
    data class NamespaceCreated(override val message: UiText) : CreateResourceUiEffect
}
