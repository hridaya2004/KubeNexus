package dev.hridaya.kubenexus.data.portforward

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionRepository
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

internal class PortForwardSessionRepositoryImpl @Inject constructor(
    private val sessionManager: PortForwardSessionManager,
    private val clusterCalls: ClusterCallRunner,
) : PortForwardSessionRepository {

    override val sessions: StateFlow<List<ActivePortForwardSession>> = sessionManager.sessions
    override val isForwarding: StateFlow<Boolean> = sessionManager.isForwarding

    override suspend fun start(
        clusterId: String?,
        namespace: String,
        serviceName: String,
        localPort: Int,
        servicePort: Int,
        target: ServiceForwardTarget,
    ): Result<String> = clusterCalls.resolve(clusterId).flatMap { cluster ->
        sessionManager.start(cluster, namespace, serviceName, localPort, servicePort, target)
    }

    override suspend fun stop(handleId: String): Result<Unit> = sessionManager.stop(handleId)

    override fun stopAll(message: String?) = sessionManager.stopAll(message)

    override suspend fun restart(handleId: String) {
        val clusterId = sessions.value.find { it.handleId == handleId }?.clusterId
        sessionManager.restart(handleId, clusterCalls.resolve(clusterId).getOrNull()?.kubeconfig)
    }

    override fun dismiss(handleId: String) = sessionManager.dismiss(handleId)
}
