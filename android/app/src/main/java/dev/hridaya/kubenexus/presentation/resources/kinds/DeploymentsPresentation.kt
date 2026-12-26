package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.DeploymentSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.shortImageName
import dev.hridaya.kubenexus.ui.icons.AppIcons

object DeploymentsPresentation : ResourcePresentation<DeploymentSummary> {

    override val kind: ResourceKind<DeploymentSummary, *> = ResourceKinds.Deployments
    override val title = "Deployments"
    override val description = uiText(R.string.resources_declarative_updates_for_pods_and)
    override val icon: ImageVector = AppIcons.Outlined.Apps
    override val hasLogs = true
    override val isDeletable = true
    override val deletedWith = R.string.resources_with_all_its_pods

    override fun row(item: DeploymentSummary): ResourceRow {
        val readiness = "${item.readyReplicas}/${item.desiredReplicas}"
        val health =
            DeploymentHealth.of(item.desiredReplicas, item.readyReplicas, item.availableReplicas)
        return ResourceRow(
            id = item.id,
            name = item.name,
            namespace = item.namespace,
            status = health.tone,
            statusLabel = uiText(health.label),
            details = listOf(RowDetail(uiText(R.string.resources_ready, readiness))) + item.images.map { image ->
                RowDetail(shortImageName(image), isMonospace = true, spokenText = image)
            },
            createdAtMillis = item.creationTimestampMillis,
            searchTerms = item.images + readiness,
        )
    }
}

enum class DeploymentHealth(@param:StringRes val label: Int, val tone: StatusTone) {
    Healthy(R.string.resources_healthy, StatusTone.Healthy),
    Degraded(R.string.resources_degraded, StatusTone.Warning),
    Unhealthy(R.string.common_unhealthy, StatusTone.Failed),
    ScaledDown(R.string.resources_scaled_to_zero, StatusTone.Unknown),
    ;

    companion object {
        fun of(desired: Int, ready: Int, available: Int): DeploymentHealth = when {
            desired <= 0 -> ScaledDown
            ready >= desired && available >= desired -> Healthy
            ready > 0 -> Degraded
            else -> Unhealthy
        }
    }
}
