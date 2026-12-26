package dev.hridaya.kubenexus.presentation.resources.edit

import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.presentation.common.FieldChange
import dev.hridaya.kubenexus.presentation.common.UiText
import kotlinx.serialization.json.JsonObject

data class ManifestEditorUiState(
    val kindName: String,
    val root: JsonObject = JsonObject(emptyMap()),
    /** What the cluster says the kind can hold, or null while, or if, that is not known. */
    val schema: SchemaNode? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val hasLoadFailed: Boolean = false,
    /** Whether the tree differs from what was loaded; saving makes no sense before that. */
    val hasChanges: Boolean = false,
    val changeCount: Int = 0,
    val canUndo: Boolean = false,
    /** The object changed on the cluster under these edits, so only reloading can help. */
    val isOutdated: Boolean = false,
    val errorMessage: UiText? = null,
    /** What saving would change, while the user is asked to confirm it. */
    val review: List<FieldChange>? = null,
)

sealed interface ManifestEditorUiAction {
    data class Changed(val root: JsonObject) : ManifestEditorUiAction
    data object Save : ManifestEditorUiAction
    data object Undo : ManifestEditorUiAction
    data object ConfirmReview : ManifestEditorUiAction
    data object DismissReview : ManifestEditorUiAction
    data object DismissError : ManifestEditorUiAction
    data object Retry : ManifestEditorUiAction
}

sealed interface ManifestEditorUiEffect {
    data object Saved : ManifestEditorUiEffect
}
