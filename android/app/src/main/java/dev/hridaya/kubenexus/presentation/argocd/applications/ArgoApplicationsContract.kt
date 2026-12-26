package dev.hridaya.kubenexus.presentation.argocd.applications

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

/** The filter buttons above the list. */
enum class ApplicationFilter(@param:StringRes val label: Int, val matches: (ArgoApplication) -> Boolean) {
    All(R.string.common_all, { true }),
    OutOfSync(R.string.argocd_out_of_sync, { it.sync == SyncStatus.OutOfSync }),
    Unhealthy(R.string.common_unhealthy, { it.health == HealthStatus.Degraded || it.health == HealthStatus.Missing }),
    InProgress(R.string.argocd_in_progress, { it.isSyncing || it.health == HealthStatus.Progressing }),
}

data class ArgoApplicationsUiState(
    val session: ArgoCdSession? = null,
    /** False until it is known whether there is a [session]. */
    val isSessionLoaded: Boolean = false,
    val applications: DetailState<List<ArgoApplication>> = DetailState(),
    val filter: ApplicationFilter = ApplicationFilter.All,
    /** What the info sheet tells, which opens once this has loaded. Null while it is closed. */
    val info: DetailState<ArgoCdAccountInfo>? = null,
    val showsLogoutDialog: Boolean = false,
)

sealed interface ArgoApplicationsUiAction {
    data object Refresh : ArgoApplicationsUiAction
    data class SelectFilter(val filter: ApplicationFilter) : ArgoApplicationsUiAction
    data object OpenInfo : ArgoApplicationsUiAction
    data object DismissInfo : ArgoApplicationsUiAction
    data object OpenLogoutDialog : ArgoApplicationsUiAction
    data object DismissLogoutDialog : ArgoApplicationsUiAction
    data object ConfirmLogout : ArgoApplicationsUiAction
}

sealed interface ArgoApplicationsUiEffect {
    data class ShowSnackbar(val message: UiText) : ArgoApplicationsUiEffect
}
