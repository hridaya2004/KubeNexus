package dev.hridaya.kubenexus.presentation.resources.edit

import dev.hridaya.kubenexus.domain.resources.DataEntry
import dev.hridaya.kubenexus.presentation.common.FieldChange
import dev.hridaya.kubenexus.presentation.common.UiText

data class EntryField(val id: Int, val key: String, val value: String)

data class DataObjectEditorUiState(
    val kindName: String,
    val isSensitive: Boolean,
    val isEdit: Boolean,
    val name: String = "",
    val namespace: String = "",
    val availableNamespaces: List<String> = emptyList(),
    val type: String = "",
    val entries: List<EntryField> = emptyList(),
    val binaryEntries: List<DataEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val fieldErrors: Map<String, String> = emptyMap(),
    val errorMessage: String? = null,
    val hasLoadFailed: Boolean = false,
    /** False for an edit that still matches what was loaded; a new object can always be saved. */
    val hasChanges: Boolean = true,
    /** What saving an edit would change, while the user is asked to confirm it. */
    val review: List<FieldChange>? = null,
)

sealed interface DataObjectEditorUiAction {
    data class NameChanged(val name: String) : DataObjectEditorUiAction
    data class NamespaceChanged(val namespace: String) : DataObjectEditorUiAction
    data class TypeChanged(val type: String) : DataObjectEditorUiAction
    data object AddEntry : DataObjectEditorUiAction
    data class RemoveEntry(val id: Int) : DataObjectEditorUiAction
    data class KeyChanged(val id: Int, val key: String) : DataObjectEditorUiAction
    data class ValueChanged(val id: Int, val value: String) : DataObjectEditorUiAction
    data object Save : DataObjectEditorUiAction
    data object ConfirmReview : DataObjectEditorUiAction
    data object DismissReview : DataObjectEditorUiAction
    data object DismissError : DataObjectEditorUiAction
    data object Retry : DataObjectEditorUiAction
}

sealed interface DataObjectEditorUiEffect {
    data class Saved(val message: UiText?) : DataObjectEditorUiEffect
}
