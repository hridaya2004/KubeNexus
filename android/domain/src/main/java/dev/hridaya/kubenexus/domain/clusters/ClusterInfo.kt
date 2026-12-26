package dev.hridaya.kubenexus.domain.clusters

/**
 * The nodes of a cluster, as `kubectl get nodes` and `kubectl top nodes` show them.
 *
 * [hasMetrics] is false when the cluster has no metrics server or denies reading it; every
 * node's usage is then null.
 */
data class ClusterInfo(
    val nodes: List<NodeInfo>,
    val hasMetrics: Boolean,
)

data class NodeInfo(
    val name: String,
    val roles: List<String>,
    val isReady: Boolean,
    /** False once the node is cordoned. */
    val isSchedulable: Boolean,
    /** Conditions that are currently true and unhealthy, such as `MemoryPressure`. */
    val pressures: List<String>,
    val kubeletVersion: String,
    val osImage: String,
    val containerRuntime: String,
    val architecture: String,
    val internalIp: String,
    val cpuUsageCores: Double?,
    val cpuAllocatableCores: Double?,
    val memoryUsageBytes: Long?,
    val memoryAllocatableBytes: Long?,
    /** Pods scheduled here that have not finished; null when pods could not be listed. */
    val podCount: Int?,
    val podCapacity: Int?,
)
