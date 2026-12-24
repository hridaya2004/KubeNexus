package dev.hridaya.kubenexus.presentation.argocd.applications

import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

/** The filter buttons above the list. */
enum class ApplicationFilter(val label: String, val matches: (ArgoApplication) -> Boolean) {
    All("All", { true }),
    OutOfSync("Out of sync", { it.sync == SyncStatus.OutOfSync }),
    Unhealthy("Unhealthy", { it.health == HealthStatus.Degraded || it.health == HealthStatus.Missing }),
    InProgress("In progress", { it.isSyncing || it.health == HealthStatus.Progressing }),
}

data class ArgoApplicationsUiState(
    val session: ArgoCdSession? = null,
    /** False until it is known whether there is a [session]. */
    val isSessionLoaded: Boolean = false,
    val applications: DetailState<List<ArgoApplication>> = DetailState(),
    val filter: ApplicationFilter = ApplicationFilter.All,
    /** What the info sheet tells, which opens once this has loaded. Null while it is closed. */
    val info: DetailState<ArgoCdAccountInfo>? = null,
    val showLogoutDialog: Boolean = false,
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
    data class ShowSnackbar(val message: String) : ArgoApplicationsUiEffect
}
