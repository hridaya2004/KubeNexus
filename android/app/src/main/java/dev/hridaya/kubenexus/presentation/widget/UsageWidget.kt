package dev.hridaya.kubenexus.presentation.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.presentation.clusters.UsageStat
import dev.hridaya.kubenexus.presentation.clusters.usageStats
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

private val USAGE_SQUARE = DpSize(100.dp, 90.dp)
private val USAGE_WIDE = DpSize(220.dp, 90.dp)
private val USAGE_FULL = DpSize(220.dp, 190.dp)

data class ClusterUsage(
    /** Null when no cluster is active. */
    val cluster: Cluster? = null,
    /** Null when the cluster did not answer. */
    val nodes: ReadyNodes? = null,
    val stats: List<UsageStat> = emptyList(),
)

data class ReadyNodes(val ready: Int, val total: Int)

@Singleton
class ClusterUsageSource @Inject constructor(
    private val getActiveCluster: GetActiveClusterUseCase,
    private val getClusterInfo: GetClusterInfoUseCase,
    observeThemeSettings: ObserveThemeSettingsUseCase,
) : WidgetSource<ClusterUsage>(observeThemeSettings) {

    override suspend fun read(): ClusterUsage {
        val cluster = getActiveCluster().first() ?: return ClusterUsage()
        val info = getClusterInfo(cluster.id).getOrNull() ?: return ClusterUsage(cluster)
        return ClusterUsage(
            cluster = cluster,
            nodes = ReadyNodes(info.nodes.count { it.isReady }, info.nodes.size),
            stats = info.usageStats(),
        )
    }
}

/** How much of the active cluster's CPU, memory and room for pods is used. */
class UsageWidget :
    RefreshableWidget<ClusterUsage>(
        sample = ClusterUsage(
            cluster = sampleCluster,
            nodes = ReadyNodes(ready = 3, total = 3),
            stats = listOf(
                UsageStat(R.string.common_cpu, fraction = 0.42f, "5", "12"),
                UsageStat(R.string.common_memory, fraction = 0.68f, "32.6 GiB", "48 GiB"),
                UsageStat(R.string.common_pods, fraction = 0.25f, "82", "330"),
            ),
        ),
    ) {
    override val sizeMode = SizeMode.Responsive(setOf(USAGE_SQUARE, USAGE_WIDE, USAGE_FULL))
    override val previewSizeMode = SizeMode.Responsive(setOf(USAGE_FULL))

    override fun source(dependencies: WidgetEntryPoint) = dependencies.clusterUsage()

    @Composable
    override fun Content(state: WidgetUiState<ClusterUsage>) {
        val context = LocalContext.current
        val (cluster, nodes, stats) = state.content
        val title = clusterTitle(context, cluster)
        val summary = when {
            cluster == null -> null
            nodes == null -> context.getString(R.string.widget_couldnt_reach_the_cluster)
            else -> context.resources.getQuantityString(
                R.plurals.clusters_nodes_ready_count,
                nodes.total,
                nodes.total.toString(),
                nodes.ready.toString(),
            )
        }
        val colors = rememberWidgetColors(state.theme)
        WidgetScaffold(colors, openCluster(context, cluster)) {
            val size = LocalSize.current
            when {
                size == USAGE_SQUARE -> Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val fullest = stats.maxByOrNull { it.fraction }
                    if (fullest == null) {
                        CountShape(
                            null,
                            StatusTone.Unknown,
                            colors,
                            label = listOfNotNull(title, summary).joinToString(),
                        )
                    } else {
                        UsageRing(fullest, colors, size = 56.dp)
                    }
                }

                size == USAGE_WIDE && stats.isNotEmpty() ->
                    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        UsageRings(stats, colors, size = 56.dp)
                    }

                else -> Column(
                    GlanceModifier.fillMaxSize().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WidgetHeader(title, summary, colors, state.refresh) {
                        if (stats.isEmpty()) CountShape(null, StatusTone.Unknown, colors)
                    }
                    if (stats.isNotEmpty()) {
                        Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                            UsageRings(stats, colors, size = 72.dp, showsDetail = true)
                        }
                    }
                }
            }
        }
    }
}

class UsageWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = UsageWidget()
}

@Composable
private fun UsageRings(stats: List<UsageStat>, colors: WidgetColors, size: Dp, showsDetail: Boolean = false) {
    Row(GlanceModifier.fillMaxWidth()) {
        stats.forEach { stat ->
            Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                UsageRing(stat, colors, size, showsDetail)
            }
        }
    }
}

@Composable
private fun UsageRing(stat: UsageStat, colors: WidgetColors, size: Dp, showsDetail: Boolean = false) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            listOf(
                ringTrack(stat.fraction) to colors.of { secondaryContainer },
                usedRing(stat.fraction) to colors.of { primary },
            ).forEach { (bitmap, color) ->
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(color),
                    modifier = GlanceModifier.size(size),
                )
            }
            WidgetText(stat.percent, colors.of { onSurface }, 14.sp, FontWeight.Bold)
        }
        WidgetText(context.getString(stat.label), colors.of { onSurface }, 12.sp, FontWeight.Medium)
        if (showsDetail) {
            WidgetText(stat.detail.resolve(context.resources), colors.of { onSurfaceVariant }, 11.sp)
        }
    }
}
