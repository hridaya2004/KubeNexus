package dev.hridaya.kubenexus.data.argocd

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoApplicationDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoHealthDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoInitiatorDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoOperationStateDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoResourceDiffDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoSourceDto
import dev.hridaya.kubenexus.domain.argocd.ApplicationCondition
import dev.hridaya.kubenexus.domain.argocd.ApplicationDeployment
import dev.hridaya.kubenexus.domain.argocd.ApplicationSource
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ArgoResourceDiff
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOperation
import dev.hridaya.kubenexus.domain.argocd.SyncStatus

private val RUNNING_PHASES = setOf("Running", "Terminating")

internal fun ArgoApplicationDto.toArgoApplication(): ArgoApplication = ArgoApplication(
    id = ArgoApplicationId(metadata.namespace, metadata.name),
    project = spec.project,
    health = status.health.toDomain(),
    sync = syncStatusOf(status.sync.status),
    isSyncing = operation != null || status.operationState?.phase in RUNNING_PHASES,
    sources = spec.sources.ifEmpty { listOfNotNull(spec.source) }.map { it.toDomain() },
    createdAtMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp),
)

internal fun ArgoApplicationDto.toArgoApplicationDetails(): ArgoApplicationDetails =
    ArgoApplicationDetails(
        application = toArgoApplication(),
        healthMessage = status.health.message.ifBlank { null },
        destinationCluster = spec.destination.name.ifBlank { spec.destination.server },
        destinationNamespace = spec.destination.namespace,
        isAutoSynced = spec.syncPolicy.automated?.let { it.enabled != false } ?: false,
        revisions = revisionsOf(status.sync.revision, status.sync.revisions),
        operation = status.operationState?.toDomain(),
        resources = status.resources.map {
            ManagedResource(
                group = it.group,
                kind = it.kind,
                namespace = it.namespace,
                name = it.name,
                sync = syncStatusOf(it.status),
                health = it.health?.toDomain(),
                requiresPruning = it.requiresPruning,
            )
        },
        history = status.history.sortedByDescending { it.id }.map {
            ApplicationDeployment(
                historyId = it.id,
                revisions = revisionsOf(it.revision, it.revisions),
                deployedAtMillis = K8sTime.parseTimestampMillis(it.deployedAt),
                startedBy = it.initiatedBy.name(),
            )
        },
        conditions = status.conditions.map {
            ApplicationCondition(
                type = it.type,
                message = it.message,
                changedAtMillis = K8sTime.parseTimestampMillis(it.lastTransitionTime),
            )
        },
    )

internal fun ArgoResourceDiffDto.toDomain(): ArgoResourceDiff = ArgoResourceDiff(
    live = normalizedLiveState.takeIf { liveState.isObject() },
    desired = predictedLiveState.takeIf { targetState.isObject() },
)

private fun String.isObject() = isNotBlank() && this != "null"

private fun ArgoOperationStateDto.toDomain() = SyncOperation(
    phase = phase,
    message = message.ifBlank { null },
    startedBy = operation.initiatedBy.name(),
    startedAtMillis = K8sTime.parseTimestampMillis(startedAt),
    finishedAtMillis = K8sTime.parseTimestampMillis(finishedAt),
)

private fun ArgoSourceDto.toDomain() = ApplicationSource(
    repoUrl = repoURL,
    path = path.ifBlank { null },
    chart = chart.ifBlank { null },
    targetRevision = targetRevision.ifBlank { null },
)

private fun ArgoInitiatorDto.name(): String? =
    if (automated) "Automated sync" else username.ifBlank { null }

private fun revisionsOf(single: String, several: List<String>): List<String> =
    several.ifEmpty { listOf(single) }.filter { it.isNotBlank() }

private fun ArgoHealthDto.toDomain(): HealthStatus =
    HealthStatus.entries.find { it.name == status } ?: HealthStatus.Unknown

private fun syncStatusOf(status: String): SyncStatus =
    SyncStatus.entries.find { it.name == status } ?: SyncStatus.Unknown
