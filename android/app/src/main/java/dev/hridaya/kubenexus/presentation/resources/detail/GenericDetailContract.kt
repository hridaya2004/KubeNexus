package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails

data class GenericDetailUiState(
    val name: String,
    val namespace: String,
    val detail: DetailState<GenericObjectDetails> = DetailState(),
    /** Which editor to open, or null while that is unknown or the kind cannot be edited. */
    val editMode: EditMode? = null,
    val canShowPods: Boolean = false,
)

/** The key/value editor suits a kind with a `data` map; any other kind is edited as JSON. */
enum class EditMode { DataEntries, Manifest }

sealed interface GenericDetailUiAction {
    data object Refresh : GenericDetailUiAction
    data object LoadEvents : GenericDetailUiAction
    data object LoadPods : GenericDetailUiAction
}
