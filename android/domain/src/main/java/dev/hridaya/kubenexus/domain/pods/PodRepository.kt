package dev.hridaya.kubenexus.domain.pods

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

/**
 * Pod behavior that has no generic counterpart: metrics, logs and exec.
 * Listing, describing, creating and deleting pods go through `ResourceRepository`.
 */
interface PodRepository {

    /** Usage for a single pod. */
    suspend fun getSinglePodMetrics(
        clusterId: String?,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?>

    /** The newest [tailLines] lines that [container] wrote, or if [isPrevious], its run before the last restart. */
    suspend fun getPodLogs(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String>

    /**
     * Follows [container] from its newest [tailLines] lines on. The flow completes when the
     * container stops, and fails with the reason when its logs cannot be opened or read.
     */
    fun streamPodLogs(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
    ): Flow<String>

    /** Runs [command], usually a shell, in [container] with a terminal attached. */
    suspend fun startExecSession(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession>
}
