package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.source.remote.dto.NAMED_PORT_UNRESOLVED
import dev.hridaya.kubenexus.data.source.remote.dto.ServiceDto
import dev.hridaya.kubenexus.data.source.remote.dto.ServicePortDto
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Builds the describe-view of a Service. */
internal fun ServiceDto.toServiceDetails(): ServiceDetails {
    val namespace = metadata.namespaceOrDefault
    return ServiceDetails(
        name = metadata.name,
        namespace = namespace,
        creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp) ?: 0L,
        type = spec.type,
        clusterIP = spec.clusterIP,
        clusterIPs = spec.clusterIPs.filter { it.isNotBlank() },
        externalIPs = externalIps(),
        selector = spec.selector,
        ports = spec.ports.map { it.toDomain() },
        labels = metadata.labels,
        annotations = metadata.annotations,
    )
}

/**
 * External IPs follow kubectl describe semantics: spec.externalIPs plus any
 * LoadBalancer ingress addresses, deduplicated in first-seen order.
 */
private fun ServiceDto.externalIps(): List<String> =
    buildList {
        addAll(spec.externalIPs)
        status.loadBalancer.ingress.forEach { ingress ->
            val address = ingress.ip?.ifBlank { null } ?: ingress.hostname?.ifBlank { null }
            if (address != null) add(address)
        }
    }.distinct()

internal fun ServicePortDto.toDomain(): ServicePortDetail {
    val numericTarget = targetPort.toTargetPortInt()
    return ServicePortDetail(
        port = port,
        targetPort = numericTarget,
        nodePort = nodePort,
        protocol = protocol,
        name = name?.ifBlank { null },
        targetPortName = if (numericTarget == NAMED_PORT_UNRESOLVED) {
            targetPort?.content?.trim()?.ifBlank { null }
        } else {
            null
        },
    )
}

private fun JsonPrimitive?.toTargetPortInt(): Int =
    this?.intOrNull ?: this?.content?.trim()?.toIntOrNull() ?: NAMED_PORT_UNRESOLVED

/** Lean list-row projection of a described Service. */
internal fun ServiceDto.toServiceSummary(): ServiceSummary {
    val namespace = metadata.namespaceOrDefault
    return ServiceSummary(
        id = "${namespace}_${metadata.name}",
        name = metadata.name,
        namespace = namespace,
        type = spec.type,
        clusterIP = spec.clusterIP,
        ports = spec.ports.map { it.toDomain() },
        creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp) ?: 0L,
        links = metadata.toLinks().copy(selector = spec.selector),
    )
}
