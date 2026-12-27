package dev.hridaya.kubenexus.presentation.widget

import androidx.compose.runtime.Composable
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationsUseCase
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.presentation.argocd.install.ArgoCdModule
import dev.hridaya.kubenexus.presentation.argocd.label
import dev.hridaya.kubenexus.presentation.argocd.tone
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.main.ACTION_OPEN_ARGO_CD
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

sealed interface ArgoCdContent {
    data object NotInstalled : ArgoCdContent
    data object SignedOut : ArgoCdContent
    data object Unreachable : ArgoCdContent

    /** The applications that are not well or not in sync, worst first. */
    data class Troubled(val applications: List<ArgoApplication>) : ArgoCdContent
}

@Singleton
class ArgoCdSource @Inject constructor(
    private val observeSession: ObserveArgoCdSessionUseCase,
    private val getApplications: GetArgoApplicationsUseCase,
    observeThemeSettings: ObserveThemeSettingsUseCase,
) : WidgetSource<ArgoCdContent>(observeThemeSettings) {

    override suspend fun read(): ArgoCdContent {
        if (!ArgoCdModule.isLoaded) return ArgoCdContent.NotInstalled
        if (!isSignedIn()) return ArgoCdContent.SignedOut
        val applications = getApplications().getOrNull()
        return when {
            applications != null -> ArgoCdContent.Troubled(
                applications.filter { it.widgetTone.needsAttention }.sortedBy { it.widgetTone },
            )

            // A refused read ends the session.
            isSignedIn() -> ArgoCdContent.Unreachable
            else -> ArgoCdContent.SignedOut
        }
    }

    private suspend fun isSignedIn() = observeSession().first()?.isSignedIn == true
}

/** Its health, except that one that runs well but not as declared is a warning. */
private val ArgoApplication.widgetTone: StatusTone
    get() = if (health.tone.needsAttention || sync == SyncStatus.Synced) health.tone else StatusTone.Warning

/** The Argo CD applications that need attention. */
class ArgoCdWidget :
    RefreshableWidget<ArgoCdContent>(
        sample = ArgoCdContent.Troubled(
            listOf(
                sampleApplication("payments", HealthStatus.Degraded, SyncStatus.Synced),
                sampleApplication("search", HealthStatus.Healthy, SyncStatus.OutOfSync),
                sampleApplication("website", HealthStatus.Progressing, SyncStatus.Synced),
            ),
        ),
    ) {
    override fun source(dependencies: WidgetEntryPoint) = dependencies.argoCd()

    @Composable
    override fun Content(state: WidgetUiState<ArgoCdContent>) {
        val context = LocalContext.current
        val content = state.content
        val applications = (content as? ArgoCdContent.Troubled)?.applications
        ListWidgetContent(
            theme = state.theme,
            title = context.getString(R.string.argocd_argo_cd),
            summary = when (content) {
                ArgoCdContent.NotInstalled -> context.getString(R.string.widget_not_installed)
                ArgoCdContent.SignedOut -> context.getString(R.string.widget_signed_out)
                ArgoCdContent.Unreachable -> context.getString(R.string.widget_couldnt_reach_the_server)
                is ArgoCdContent.Troubled -> context.resources.getQuantityString(
                    R.plurals.widget_applications_need_attention,
                    content.applications.size,
                )
            },
            count = applications?.size,
            rows = applications.orEmpty().map {
                WidgetRow(it.id.name, "${it.health.name} · ${it.sync.label}", it.widgetTone)
            },
            onClick = openApp(context, ACTION_OPEN_ARGO_CD),
            refresh = state.refresh,
        )
    }
}

private fun sampleApplication(name: String, health: HealthStatus, sync: SyncStatus) = ArgoApplication(
    id = ArgoApplicationId("argocd", name),
    project = "default",
    health = health,
    sync = sync,
    isSyncing = false,
    sources = emptyList(),
    createdAtMillis = null,
)

class ArgoCdWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ArgoCdWidget()
}
