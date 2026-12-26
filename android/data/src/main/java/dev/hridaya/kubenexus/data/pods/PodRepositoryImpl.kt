package dev.hridaya.kubenexus.data.pods

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.LogStreamListener
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import dev.hridaya.kubenexus.domain.pods.PodRepository
import dev.hridaya.kubenexus.domain.pods.TerminalListener
import dev.hridaya.kubenexus.domain.pods.TerminalSession
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

internal class PodRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val nativeBridge: KubeNexusNativeBridge,
    private val dispatcherProvider: DispatcherProvider,
) : PodRepository {

    override suspend fun getSinglePodMetrics(
        clusterId: String?,
        namespace: String,
        podName: String,
    ): Result<PodMetricSample?> =
        clusterCalls.run(clusterId, "Failed to fetch metrics for pod '$podName'") { cluster ->
            nativeBridge.topPod(cluster.kubeconfig, namespace, podName)
        }

    override suspend fun getPodLogs(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
        isPrevious: Boolean,
    ): Result<String> =
        clusterCalls.run(
            clusterId,
            "Failed to fetch logs for pod '${container.podName}'",
        ) { cluster ->
            nativeBridge.getPodLogs(cluster.kubeconfig, container, tailLines, isPrevious)
        }

    override fun streamPodLogs(
        clusterId: String?,
        container: ContainerRef,
        tailLines: Long,
    ): Flow<String> = callbackFlow {
        val cluster = when (val resolved = clusterCalls.resolve(clusterId)) {
            is Result.Success -> resolved.data
            is Result.Error -> {
                close(IOException(resolved.error.message))
                return@callbackFlow
            }
        }

        // Callbacks arrive on a native thread. trySendBlocking applies backpressure to
        // the Go reader instead of dropping lines once the channel buffer is full, and
        // fails fast once the flow is cancelled and the channel closed.
        val listener = object : LogStreamListener {
            override fun onLine(line: String) {
                trySendBlocking(line)
            }

            override fun onError(message: String) {
                close(IOException(message))
            }

            override fun onDone() {
                close()
            }
        }

        when (
            val started =
                nativeBridge.streamPodLogs(cluster.kubeconfig, container, tailLines, listener)
        ) {
            is Result.Success -> awaitClose { started.data.cancel() }
            is Result.Error -> close(IOException(LogSanitizer.sanitize(started.error.message)))
        }
    }.flowOn(dispatcherProvider.io)

    override suspend fun startExecSession(
        clusterId: String?,
        container: ContainerRef,
        command: String,
        listener: TerminalListener,
    ): Result<TerminalSession> =
        clusterCalls.run(
            clusterId,
            "Failed to start exec session in pod '${container.podName}'",
        ) { cluster ->
            nativeBridge.startExecSession(cluster.kubeconfig, container, command, listener)
        }
}
