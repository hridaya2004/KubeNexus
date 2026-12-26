package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.domain.clusters.NodeInfo

internal fun testNode(
    cpuUsed: Double?,
    cpuTotal: Double?,
    pods: Int? = null,
    podCapacity: Int? = null,
) = NodeInfo(
    name = "node",
    roles = emptyList(),
    isReady = true,
    isSchedulable = true,
    pressures = emptyList(),
    kubeletVersion = "v1.33.0",
    osImage = "linux",
    containerRuntime = "containerd",
    architecture = "amd64",
    internalIp = "10.0.0.1",
    cpuUsageCores = cpuUsed,
    cpuAllocatableCores = cpuTotal,
    memoryUsageBytes = null,
    memoryAllocatableBytes = null,
    podCount = pods,
    podCapacity = podCapacity,
)
