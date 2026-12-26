package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.presentation.common.UiText

data class GenericDetailUiState(
    val name: String,
    val namespace: String,
    val detail: DetailState<GenericObjectDetails> = DetailState(),
    /** Which editor to open, or null while that is unknown or the kind cannot be edited. */
    val editMode: EditMode? = null,
    val canShowPods: Boolean = false,
    /** The change the user is asked to confirm, or null while none is. */
    val confirming: ObjectChange? = null,
    val isMutating: Boolean = false,
)

/** A change to an object that its page offers. */
enum class ObjectChange { Delete, }

/** The key/value editor suits a kind with a `data` map; any other kind is edited as JSON. */
enum class EditMode { DataEntries, Manifest }

sealed interface GenericDetailUiAction {
    data object Refresh : GenericDetailUiAction
    data object LoadEvents : GenericDetailUiAction
    data object LoadPods : GenericDetailUiAction
    data class AskToConfirm(val change: ObjectChange) : GenericDetailUiAction
    data object Dismiss : GenericDetailUiAction
    data object Confirm : GenericDetailUiAction
}

sealed interface GenericDetailUiEffect {
    data object NavigateBack : GenericDetailUiEffect
    data class ShowSnackbar(val message: UiText) : GenericDetailUiEffect
}
