package dev.hridaya.kubenexus.presentation.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.resources.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.kinds.troubled
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

data class ClusterPods(
    /** Null when no cluster is active. */
    val cluster: Cluster? = null,
    /** The pods that are not well, worst first. Null when the cluster did not answer. */
    val troubled: List<ResourceRow>? = null,
)

@Singleton
class ClusterPodsSource @Inject constructor(
    private val getActiveCluster: GetActiveClusterUseCase,
    private val observeNamespaceFilter: ObserveNamespaceFilterUseCase,
    private val listResources: ListResourcesUseCase,
    observeThemeSettings: ObserveThemeSettingsUseCase,
) : WidgetSource<ClusterPods>(observeThemeSettings) {

    override suspend fun read(): ClusterPods {
        val cluster = getActiveCluster().first() ?: return ClusterPods()
        val namespaces = observeNamespaceFilter(cluster.id).first().selected
        val pods = listResources(cluster.id, ResourceKinds.Pods, NamespaceScope.All, emptyMap())
        return ClusterPods(cluster, pods.getOrNull()?.troubled(namespaces))
    }
}

internal val sampleCluster = Cluster(id = "", name = "production", serverUrl = "", contextName = "")

/** The pods of the active cluster that need attention. */
class ClusterWidget :
    RefreshableWidget<ClusterPods>(
        sample = ClusterPods(
            cluster = sampleCluster,
            troubled = listOf(
                Pod("1", "payments-7d9f6c", "shop", PodStatus.FAILED),
                Pod("2", "search-0", "shop", PodStatus.CRASH_LOOP),
                Pod("3", "web-5c8b7d", "website", PodStatus.PENDING),
            ).troubled(emptySet()),
        ),
    ) {
    override fun source(dependencies: WidgetEntryPoint) = dependencies.clusterPods()

    @Composable
    override fun Content(state: WidgetUiState<ClusterPods>) {
        val context = LocalContext.current
        val (cluster, pods) = state.content
        ListWidgetContent(
            theme = state.theme,
            title = clusterTitle(context, cluster),
            summary = when {
                cluster == null -> null
                pods == null -> context.getString(R.string.widget_couldnt_reach_the_cluster)
                else -> context.resources.getQuantityString(R.plurals.widget_pods_need_attention, pods.size)
            },
            count = pods?.size,
            rows = pods.orEmpty().map { pod ->
                WidgetRow(
                    title = pod.name,
                    detail = listOfNotNull(pod.statusLabel?.resolve(context.resources), pod.namespace)
                        .joinToString(" · "),
                    tone = pod.status ?: StatusTone.Unknown,
                )
            },
            onClick = openCluster(context, cluster),
            refresh = state.refresh,
        )
    }
}

class ClusterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ClusterWidget()
}

internal fun clusterTitle(context: Context, cluster: Cluster?): String =
    cluster?.name ?: context.getString(R.string.common_no_active_cluster)
