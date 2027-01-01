package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.KubeconfigEncryptor
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.source.local.dao.ClusterDao
import dev.hridaya.kubenexus.data.source.remote.dto.buildClusterInfo
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterHealth
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.clusters.LimitedAccess
import dev.hridaya.kubenexus.domain.resources.ResourceType
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class ClusterRepositoryImpl @Inject constructor(
    private val clusterDao: ClusterDao,
    private val clusterCalls: ClusterCallRunner,
    private val connectionTester: ClusterConnectionTester,
    private val nativeBridge: KubeNexusNativeBridge,
    private val encryptor: KubeconfigEncryptor,
    private val dispatcherProvider: DispatcherProvider,
) : ClusterRepository {

    override fun getClustersStream(): Flow<List<Cluster>> = clusterDao.observeClusters()
        .map { list -> list.map { it.toDomain(encryptor) } }
        .flowOn(dispatcherProvider.io)

    override fun getActiveClusterStream(): Flow<Cluster?> = clusterDao.observeActiveCluster()
        .map { it?.toDomain(encryptor) }
        .flowOn(dispatcherProvider.io)

    override suspend fun hasAdminAccess(kubeconfigRaw: String): Result<Boolean> =
        guarded(unknown("Failed to connect to the cluster.")) {
            val parsed = KubeconfigParser.parse(kubeconfigRaw)
            connectionTester.testConnection(parsed)
            // A reachable cluster that cannot answer this can still be added as it is.
            Result.Success(nativeBridge.hasAdminAccess(parsed.rawKubeconfig).getOrNull() == true)
        }

    override suspend fun addCluster(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean,
        limitedAccess: LimitedAccess?,
    ): Result<Cluster> = guarded(unknown("Failed to add cluster due to unknown error.")) {
        val given = KubeconfigParser.parse(kubeconfigRaw, customName)
        val parsed = if (limitedAccess == null) {
            given
        } else {
            when (val limited = nativeBridge.createLimitedKubeconfig(given.rawKubeconfig, limitedAccess)) {
                is Result.Success -> KubeconfigParser.parse(limited.data, customName)
                is Result.Error -> return@guarded limited
            }
        }
        connectionTester.testConnection(parsed)

        val clusterId = UUID.randomUUID().toString()
        val newCluster = Cluster(
            id = clusterId,
            name = parsed.clusterName,
            serverUrl = parsed.serverUrl,
            contextName = parsed.contextName,
            userName = parsed.userName,
            namespace = parsed.namespace,
            isActive = setAsActive,
            shouldSkipTlsVerify = parsed.shouldSkipTlsVerify,
            accessExpiresAt = parsed.tokenExpiresAt,
        )

        clusterDao.addCluster(
            newCluster.toEntity(parsed.rawKubeconfig, encryptor, System.currentTimeMillis()),
        )
        if (limitedAccess != null) nativeBridge.forgetClient(given.rawKubeconfig)

        Result.Success(newCluster)
    }

    override suspend fun setActiveCluster(id: String): Result<Unit> =
        clusterCalls.run(id, "Failed to switch active cluster.") { cluster ->
            clusterDao.setActiveCluster(cluster.id)
            Result.Success(Unit)
        }

    override suspend fun deleteCluster(id: String): Result<Unit> =
        guarded(prefixed("Failed to delete cluster")) {
            val cluster = clusterCalls.resolve(id).getOrNull()
            // Removes the cached workloads, namespaces, discovery, explains and
            // OpenAPI schema blob along with the cluster row.
            clusterDao.deleteClusterWithCachedData(id)
            cluster?.let { nativeBridge.forgetClient(it.kubeconfig) }
            Result.Success(Unit)
        }

    override suspend fun clearCachedData(): Result<Unit> = guarded(
        { message, _ -> AppError.Database("Failed to clear cached data: $message") },
    ) {
        clusterDao.clearCachedData()
        Result.Success(Unit)
    }

    override suspend fun testClusterById(id: String): Result<String> =
        clusterCalls.run(id, "Connection test failed.") { cluster ->
            Result.Success(connectionTester.testConnection(cluster.parsed()))
        }

    override suspend fun checkClusterHealth(id: String): Result<ClusterHealth> =
        clusterCalls.run(id, "Health check failed.") { nativeBridge.checkHealth(it.kubeconfig) }

    override suspend fun getClusterInfo(id: String): Result<ClusterInfo> =
        clusterCalls.run(id, "Failed to load cluster information.") { cluster ->
            fun list(type: ResourceType) =
                nativeBridge.listResources(cluster.kubeconfig, type, "")

            val nodes = when (val result = list(NODES)) {
                is Result.Success -> result.data
                is Result.Error -> return@run result
            }
            // Both are best effort: a cluster without a metrics server, or a user who may not
            // list every pod, still gets the node list.
            val metrics = list(NODE_METRICS).getOrNull()
            val pods = list(PODS).getOrNull()
            Result.Success(buildClusterInfo(nodes, metrics, pods))
        }

    override suspend fun updateClusterName(id: String, newName: String): Result<Unit> =
        guarded(prefixed("Failed to update cluster name")) {
            require(newName.isNotBlank()) { "Cluster name cannot be blank." }
            clusterDao.updateClusterName(id, newName.trim())
            Result.Success(Unit)
        }

    private fun ResolvedCluster.parsed() = KubeconfigParser.parse(kubeconfig, name)

    /**
     * Runs [block] on the IO dispatcher. Any failure other than cancellation becomes a
     * [Result.Error] built by [toError] from the sanitized message.
     */
    private suspend inline fun <T> guarded(
        crossinline toError: (message: String, cause: Throwable) -> AppError,
        crossinline block: suspend () -> Result<T>,
    ): Result<T> = withContext(dispatcherProvider.io) {
        try {
            block()
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            Result.Error(toError(LogSanitizer.sanitize(t.message), t))
        }
    }

    private fun unknown(fallback: String): (String, Throwable) -> AppError =
        { message, cause -> AppError.Unknown(message.ifEmpty { fallback }, cause) }

    private fun prefixed(prefix: String): (String, Throwable) -> AppError =
        { message, cause -> AppError.Unknown("$prefix: $message", cause) }
}

private val NODES = ResourceType(
    group = "",
    version = "v1",
    plural = "nodes",
    kind = "Node",
    isNamespaced = false,
)
private val NODE_METRICS = ResourceType(
    group = "metrics.k8s.io",
    version = "v1beta1",
    plural = "nodes",
    kind = "NodeMetrics",
    isNamespaced = false,
)
private val PODS = ResourceType(group = "", version = "v1", plural = "pods", kind = "Pod")
