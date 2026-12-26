package dev.hridaya.kubenexus.presentation.clusters

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.NodeInfo
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.formatBytes
import dev.hridaya.kubenexus.presentation.common.formatCores
import dev.hridaya.kubenexus.presentation.common.uiText

/**
 * CPU, memory and pods across the cluster, summed over the nodes that report each. One that no
 * node reports is left out rather than shown as zero.
 */
fun ClusterInfo.usageStats(): List<UsageStat> = listOfNotNull(
    nodes.usage(R.string.common_cpu, { it.cpuUsageCores }, { it.cpuAllocatableCores }, ::formatCores),
    nodes.usage(
        R.string.common_memory,
        { it.memoryUsageBytes?.toDouble() },
        { it.memoryAllocatableBytes?.toDouble() },
    ) { formatBytes(it.toLong()) },
    nodes.usage(
        R.string.common_pods,
        { it.podCount?.toDouble() },
        { it.podCapacity?.toDouble() },
    ) { "${it.toInt()}" },
)

/** How much of one resource a cluster's nodes use; [fraction] is 0 to 1. */
data class UsageStat(@param:StringRes val label: Int, val fraction: Float, val used: String, val total: String) {
    val percent: String get() = "${(fraction * 100).toInt()}%"
    val detail: UiText get() = uiText(R.string.clusters_used_of_total, used, total)
}

private fun List<NodeInfo>.usage(
    @StringRes label: Int,
    used: (NodeInfo) -> Double?,
    total: (NodeInfo) -> Double?,
    format: (Double) -> String,
): UsageStat? {
    val reporting = mapNotNull { node -> used(node)?.let { part -> total(node)?.let { whole -> part to whole } } }
    val usedSum = reporting.sumOf { it.first }
    val totalSum = reporting.sumOf { it.second }
    if (totalSum <= 0) return null
    return UsageStat(
        label = label,
        fraction = (usedSum / totalSum).toFloat().coerceIn(0f, 1f),
        used = format(usedSum),
        total = format(totalSum),
    )
}
