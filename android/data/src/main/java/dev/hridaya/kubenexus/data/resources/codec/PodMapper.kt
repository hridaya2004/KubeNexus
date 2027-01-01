package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.source.remote.dto.ContainerDto
import dev.hridaya.kubenexus.data.source.remote.dto.ContainerStateDto
import dev.hridaya.kubenexus.data.source.remote.dto.ContainerStatusDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.PodConditionDto
import dev.hridaya.kubenexus.data.source.remote.dto.PodDto
import dev.hridaya.kubenexus.domain.resources.ContainerDetail
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodConditionDetail
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.domain.resources.PodEventDetail
import dev.hridaya.kubenexus.domain.resources.PodStatus

private const val CRASH_LOOP_BACK_OFF = "CrashLoopBackOff"

/**
 * Derives the displayed status from phase plus container state.
 *
 * The Kubernetes phase alone can never yield [PodStatus.CRASH_LOOP], because
 * CrashLoopBackOff is a container waiting reason rather than a pod phase.
 */
private fun derivePodStatus(dto: PodDto): PodStatus {
    val allStatuses = dto.status.containerStatuses + dto.status.initContainerStatuses
    val isCrashLooping = allStatuses.any { containerStatus ->
        containerStatus.state?.waiting?.reason
            ?.equals(CRASH_LOOP_BACK_OFF, ignoreCase = true) == true
    }
    if (isCrashLooping) return PodStatus.CRASH_LOOP

    return when (dto.status.phase.lowercase()) {
        "running" -> PodStatus.RUNNING
        "pending" -> PodStatus.PENDING
        "succeeded", "completed" -> PodStatus.COMPLETED
        "failed" -> PodStatus.FAILED
        else -> PodStatus.UNKNOWN
    }
}

/** Sums restarts across containers, matching kubectl's RESTARTS column. */
private fun totalRestarts(dto: PodDto): Int =
    dto.status.containerStatuses.sumOf { it.restartCount }

internal fun PodDto.toDomain(): Pod = Pod(
    id = "${metadata.namespaceOrDefault}_${metadata.name}",
    name = metadata.name,
    namespace = metadata.namespaceOrDefault,
    status = derivePodStatus(this),
    readyContainers = status.containerStatuses.count { it.ready },
    totalContainers = spec.containers.size,
    restarts = totalRestarts(this),
    creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp),
    ip = status.podIP?.ifBlank { null },
    node = spec.nodeName?.ifBlank { null },
    image = spec.containers.firstOrNull()?.image?.ifBlank { null },
    namedContainerPorts = spec.containers
        .flatMap { it.ports }
        .filter { it.containerPort > 0 }
        .mapNotNull { port -> port.name?.ifBlank { null }?.let { it to port.containerPort } }
        .toMap(),
    containerNames = spec.containers.map { it.name },
    links = metadata.toLinks().copy(labels = metadata.labels, uses = spec.references()),
)

internal fun PodDto.toDetails(
    events: List<EventDto>? = emptyList(),
    nowMillis: Long = System.currentTimeMillis(),
): PodDetails = PodDetails(
    name = metadata.name,
    namespace = metadata.namespaceOrDefault,
    status = derivePodStatus(this),
    node = spec.nodeName?.ifBlank { null },
    ip = status.podIP?.ifBlank { null },
    hostIp = status.hostIP?.ifBlank { null },
    restartPolicy = spec.restartPolicy ?: "Always",
    startTime = status.startTime,
    containers = spec.containers.map { it.toDomain(status.containerStatuses) },
    initContainers = spec.initContainers.map { it.toDomain(status.initContainerStatuses) },
    conditions = status.conditions.map { it.toDomain() },
    events = events?.map { it.toDomain(nowMillis) },
    labels = metadata.labels,
    annotations = metadata.annotations,
    volumes = spec.volumes.map { it.name },
)

private fun ContainerDto.toDomain(statuses: List<ContainerStatusDto>): ContainerDetail {
    val containerStatus = statuses.firstOrNull { it.name == name }
    return ContainerDetail(
        name = name,
        image = image,
        isReady = containerStatus?.ready ?: false,
        restartCount = containerStatus?.restartCount ?: 0,
        state = formatContainerState(containerStatus?.state),
    )
}

private fun formatContainerState(state: ContainerStateDto?): String = when {
    state == null -> "Unknown"
    state.running != null -> "Running"
    state.waiting != null -> "Waiting (${state.waiting.reason ?: "Unknown"})"
    state.terminated != null -> "Terminated (exit ${state.terminated.exitCode})"
    else -> "Unknown"
}

internal fun PodConditionDto.toDomain(): PodConditionDetail = PodConditionDetail(
    type = type,
    status = status,
    lastTransitionMillis = K8sTime.parseTimestampMillis(lastTransitionTime),
    reason = reason?.ifBlank { null },
    message = message?.ifBlank { null },
)

internal fun EventDto.toDomain(nowMillis: Long = System.currentTimeMillis()): PodEventDetail {
    // Kubernetes populates whichever of these the emitting component uses.
    val timestamp = lastTimestamp ?: eventTime ?: firstTimestamp
    return PodEventDetail(
        type = type.ifBlank { "Normal" },
        reason = reason,
        message = message,
        age = K8sTime.formatAge(K8sTime.parseTimestampMillis(timestamp), nowMillis),
    )
}
