package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.source.remote.dto.DeploymentConditionDto
import dev.hridaya.kubenexus.data.source.remote.dto.DeploymentDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.domain.resources.DeploymentCondition
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.domain.resources.DeploymentSummary
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary

/**
 * Maps an event to the workload-detail event shape. Kubernetes populates
 * whichever of lastTimestamp/eventTime/firstTimestamp the emitting component
 * uses; the latest of the three is the one worth showing.
 */
internal fun EventDto.toEventSummary(): K8sEventSummary = K8sEventSummary(
    type = type.ifBlank { null },
    reason = reason.ifBlank { null },
    message = message.ifBlank { null },
    count = count,
    lastTimestampMillis =
        K8sTime.parseTimestampMillis(lastTimestamp ?: eventTime ?: firstTimestamp),
    involvedKind = involvedObject.kind.ifBlank { null },
    involvedName = involvedObject.name.ifBlank { null },
)

/** Lean list-row projection of a Deployment. */
internal fun DeploymentDto.toDeploymentSummary(): DeploymentSummary {
    val namespace = metadata.namespaceOrDefault
    return DeploymentSummary(
        id = "${namespace}_${metadata.name}",
        name = metadata.name,
        namespace = namespace,
        desiredReplicas = spec.replicas,
        readyReplicas = status.readyReplicas,
        availableReplicas = status.availableReplicas,
        images = images(),
        creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp) ?: 0L,
        links = metadata.toLinks(),
    )
}

/**
 * Builds the describe-view of a Deployment. [events] comes from a separate
 * field-selected API call and is passed in rather than fetched here so a
 * failure fetching events cannot lose the primary payload.
 */
internal fun DeploymentDto.toDeploymentDetails(events: List<EventDto>? = emptyList()): DeploymentDetails {
    val namespace = metadata.namespaceOrDefault
    return DeploymentDetails(
        name = metadata.name,
        namespace = namespace,
        creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp) ?: 0L,
        desiredReplicas = spec.replicas,
        readyReplicas = status.readyReplicas,
        availableReplicas = status.availableReplicas,
        updatedReplicas = status.updatedReplicas,
        strategyType = spec.strategy.type?.ifBlank { null },
        minReadySeconds = spec.minReadySeconds,
        selectorMatchLabels = spec.selector.matchLabels,
        labels = metadata.labels,
        annotations = metadata.annotations,
        conditions = status.conditions.map { it.toDomain() },
        images = images(),
        events = events?.map { it.toEventSummary() },
    )
}

private fun DeploymentDto.images(): List<String> =
    spec.template.spec.containers.map { it.image }.filter { it.isNotBlank() }

private fun DeploymentConditionDto.toDomain(): DeploymentCondition = DeploymentCondition(
    type = type,
    status = status,
    lastUpdateMillis = K8sTime.parseTimestampMillis(lastUpdateTime),
    reason = reason?.ifBlank { null },
    message = message?.ifBlank { null },
)
