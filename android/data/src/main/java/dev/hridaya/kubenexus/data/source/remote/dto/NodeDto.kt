package dev.hridaya.kubenexus.data.source.remote.dto

import dev.hridaya.kubenexus.core.common.util.QuantityParser
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.NodeInfo
import kotlinx.serialization.Serializable

@Serializable
internal data class NodeListDto(val items: List<NodeDto> = emptyList())

@Serializable
internal data class NodeDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: NodeSpecDto = NodeSpecDto(),
    val status: NodeStatusDto = NodeStatusDto(),
) : KubeObjectDto {
    val roles: List<String>
        get() = metadata.labels.keys
            .filter { it.startsWith(ROLE_LABEL_PREFIX) }
            .map { it.removePrefix(ROLE_LABEL_PREFIX) }
            .sorted()

    val isReady: Boolean
        get() = status.conditions.any { it.type == "Ready" && it.status == "True" }
}

@Serializable
internal data class NodeSpecDto(val unschedulable: Boolean = false)

@Serializable
internal data class NodeStatusDto(
    val conditions: List<NodeConditionDto> = emptyList(),
    val addresses: List<NodeAddressDto> = emptyList(),
    val allocatable: Map<String, String> = emptyMap(),
    val nodeInfo: NodeSystemInfoDto = NodeSystemInfoDto(),
)

@Serializable
internal data class NodeConditionDto(val type: String = "", val status: String = "")

@Serializable
internal data class NodeAddressDto(val type: String = "", val address: String = "")

@Serializable
internal data class NodeSystemInfoDto(
    val kubeletVersion: String = "",
    val osImage: String = "",
    val containerRuntimeVersion: String = "",
    val architecture: String = "",
)

@Serializable
internal data class NodeMetricsListDto(val items: List<NodeMetricsDto> = emptyList())

@Serializable
internal data class NodeMetricsDto(
    val metadata: ObjectMetaDto = ObjectMetaDto(),
    val usage: ContainerUsageDto = ContainerUsageDto(),
)

/** Just enough of a pod to count it against its node. */
@Serializable
internal data class NodePodListDto(val items: List<NodePodDto> = emptyList())

@Serializable
internal data class NodePodDto(
    val spec: NodePodSpecDto = NodePodSpecDto(),
    val status: NodePodStatusDto = NodePodStatusDto(),
)

@Serializable
internal data class NodePodSpecDto(val nodeName: String = "")

@Serializable
internal data class NodePodStatusDto(val phase: String = "")

private const val ROLE_LABEL_PREFIX = "node-role.kubernetes.io/"
private val PRESSURE_CONDITIONS =
    setOf("MemoryPressure", "DiskPressure", "PIDPressure", "NetworkUnavailable")

/**
 * Builds the cluster view from the raw lists. [metricsJson] and [podsJson] are null when the
 * call failed; the matching figures are then left unknown rather than shown as zero.
 */
internal fun buildClusterInfo(nodesJson: String, metricsJson: String?, podsJson: String?): ClusterInfo {
    val nodes = K8sJson.decodeFromString<NodeListDto>(nodesJson).items
    val usage = metricsJson
        ?.let { K8sJson.decodeFromString<NodeMetricsListDto>(it).items }
        ?.associateBy { it.metadata.name }
    val podsPerNode = podsJson
        ?.let { K8sJson.decodeFromString<NodePodListDto>(it).items }
        ?.filter { it.status.phase != "Succeeded" && it.status.phase != "Failed" }
        ?.groupingBy { it.spec.nodeName }
        ?.eachCount()

    return ClusterInfo(
        nodes = nodes.map { node ->
            val used = usage?.get(node.metadata.name)?.usage
            val allocatable = node.status.allocatable
            NodeInfo(
                name = node.metadata.name,
                roles = node.roles,
                isReady = node.isReady,
                isSchedulable = !node.spec.unschedulable,
                pressures = node.status.conditions
                    .filter { it.type in PRESSURE_CONDITIONS && it.status == "True" }
                    .map { it.type },
                kubeletVersion = node.status.nodeInfo.kubeletVersion,
                osImage = node.status.nodeInfo.osImage,
                containerRuntime = node.status.nodeInfo.containerRuntimeVersion,
                architecture = node.status.nodeInfo.architecture,
                internalIp = node.status.addresses.firstOrNull { it.type == "InternalIP" }
                    ?.address.orEmpty(),
                cpuUsageCores = QuantityParser.parseCores(used?.cpu),
                cpuAllocatableCores = QuantityParser.parseCores(allocatable["cpu"]),
                memoryUsageBytes = QuantityParser.parseBytes(used?.memory),
                memoryAllocatableBytes = QuantityParser.parseBytes(allocatable["memory"]),
                podCount = podsPerNode?.let { it[node.metadata.name] ?: 0 },
                podCapacity = allocatable["pods"]?.toIntOrNull(),
            )
        },
        hasMetrics = usage != null,
    )
}
