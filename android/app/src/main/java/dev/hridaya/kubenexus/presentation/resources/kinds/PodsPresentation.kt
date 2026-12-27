package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.ui.icons.AppIcons

object PodsPresentation : ResourcePresentation<Pod> {

    override val kind: ResourceKind<Pod, *> = ResourceKinds.Pods
    override val title = "Pods"
    override val description = uiText(R.string.resources_container_instances_and_workload_state)
    override val icon: ImageVector = AppIcons.Outlined.Layers
    override val hasLogs = true
    override val isDeletable = true

    override fun row(item: Pod): ResourceRow {
        val tone = item.status.tone(allReady = item.areAllContainersReady)
        return ResourceRow(
            id = item.id,
            name = item.name,
            namespace = item.namespace,
            status = tone,
            statusLabel = if (item.status == PodStatus.RUNNING && tone == StatusTone.Warning) {
                uiText(R.string.resources_running_not_ready)
            } else {
                uiText(item.status.label)
            },
            details = listOfNotNull(
                RowDetail(
                    uiText(
                        R.string.resources_ready_restarts,
                        item.readyContainers,
                        item.totalContainers,
                        item.restarts,
                    ),
                ),
                item.ip?.let { RowDetail(it, label = uiText(R.string.resources_ip_label), isMonospace = true) },
            ),
            createdAtMillis = item.creationTimestampMillis,
            searchTerms = listOfNotNull(item.ip, item.node, item.status.label),
        )
    }
}

/** The pods that are not well, worst first, in the [namespaces]; none given means all of them. */
fun List<Pod>.troubled(namespaces: Set<String>): List<ResourceRow> =
    filter { namespaces.isEmpty() || it.namespace in namespaces }
        .map(PodsPresentation::row)
        .filter { it.status?.needsAttention == true }
        .sortedBy { it.status }

val PodStatus.label: String
    get() = when (this) {
        PodStatus.RUNNING -> "Running"
        PodStatus.PENDING -> "Pending"
        PodStatus.COMPLETED -> "Completed"
        PodStatus.FAILED -> "Failed"
        PodStatus.CRASH_LOOP -> "CrashLoopBackOff"
        PodStatus.UNKNOWN -> "Unknown"
    }

/** A running pod is only healthy once [allReady]; one that keeps crashing is a warning. */
fun PodStatus.tone(allReady: Boolean): StatusTone = when (this) {
    PodStatus.RUNNING -> if (allReady) StatusTone.Healthy else StatusTone.Warning
    PodStatus.CRASH_LOOP -> StatusTone.Warning
    PodStatus.PENDING -> StatusTone.Pending
    PodStatus.COMPLETED -> StatusTone.Completed
    PodStatus.FAILED -> StatusTone.Failed
    PodStatus.UNKNOWN -> StatusTone.Unknown
}
