package dev.hridaya.kubenexus.domain.clusters

/**
 * Represents cluster health inspection results retrieved from Kubernetes health endpoints.
 */
data class ClusterHealth(
    val isLive: Boolean = false,
    val isReady: Boolean = false,
    val isHealthy: Boolean = false,
    val serverVersion: String = "",
    val statusMessage: String = "",
)
