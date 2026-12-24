package dev.hridaya.kubenexus.presentation.argocd.detail

import dev.hridaya.kubenexus.domain.argocd.ApplicationDeployment
import dev.hridaya.kubenexus.domain.argocd.ApplicationRefresh
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import dev.hridaya.kubenexus.presentation.common.FieldChange
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

data class ArgoApplicationUiState(
    val id: ArgoApplicationId,
    val detail: DetailState<ArgoApplicationDetails> = DetailState(),
    /** The choices of the open sync dialog, or null while it is closed. */
    val syncOptions: SyncOptions? = null,
    /** The deployment a rollback is being asked about. */
    val rollbackTo: ApplicationDeployment? = null,
    /** Shown once it has loaded. */
    val comparison: ResourceComparison? = null,
    val isMutating: Boolean = false,
)

/** How one resource differs from what its source declares. */
data class ResourceComparison(
    val resource: ManagedResource,
    val isLoading: Boolean = true,
    val changes: List<FieldChange> = emptyList(),
    /** What to say instead of [changes], such as why there are none. */
    val note: UiText? = null,
)

sealed interface ArgoApplicationUiAction {
    /** Without a [mode] what Argo CD already knows is read again. */
    data class Refresh(val mode: ApplicationRefresh? = null) : ArgoApplicationUiAction
    data object OpenSyncDialog : ArgoApplicationUiAction
    data class SyncOptionsChanged(val options: SyncOptions) : ArgoApplicationUiAction
    data object DismissSyncDialog : ArgoApplicationUiAction
    data object ConfirmSync : ArgoApplicationUiAction
    data object StopSync : ArgoApplicationUiAction
    data class OpenRollbackDialog(val deployment: ApplicationDeployment) : ArgoApplicationUiAction
    data object DismissRollbackDialog : ArgoApplicationUiAction
    data object ConfirmRollback : ArgoApplicationUiAction
    data class Compare(val resource: ManagedResource) : ArgoApplicationUiAction
    data object DismissComparison : ArgoApplicationUiAction
}

sealed interface ArgoApplicationUiEffect {
    data class ShowSnackbar(val message: UiText) : ArgoApplicationUiEffect

    /** The sign-in ran out, and only the page before this one can renew it. */
    data object NavigateBack : ArgoApplicationUiEffect
}
