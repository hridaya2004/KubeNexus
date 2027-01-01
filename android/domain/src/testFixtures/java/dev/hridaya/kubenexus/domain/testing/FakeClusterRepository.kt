package dev.hridaya.kubenexus.domain.testing

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterHealth
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.clusters.LimitedAccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * Holds its clusters in [clustersFlow], starting with one active cluster, "c-1". Operations
 * succeed unless a result is set: [addResult], [setActiveResult] and [testResult] replace the answer, and
 * [healthResult] is what every health check returns, after [healthDelayMs].
 */
class FakeClusterRepository(
    initialClusters: List<Cluster> = listOf(DEFAULT_CLUSTER),
) : ClusterRepository {

    val clustersFlow = MutableStateFlow(initialClusters)

    /** When set, [addCluster] returns it and stores nothing. */
    var addResult: Result<Cluster>? = null

    /** What [hasAdminAccess] answers. */
    var adminResult: Result<Boolean> = Result.Success(false)

    /** The access asked for in each [addCluster] call. */
    val requestedAccess = mutableListOf<LimitedAccess?>()

    /** When set, [setActiveCluster] returns it and switches nothing. */
    var setActiveResult: Result<Unit>? = null
    var testResult: Result<String> = Result.Success("OK")
    var healthResult: Result<ClusterHealth> = Result.Success(
        ClusterHealth(
            isLive = true,
            isReady = true,
            isHealthy = true,
            serverVersion = "v1.30.0",
            statusMessage = "Ready",
        ),
    )
    var healthDelayMs = 0L
    var healthChecks = 0
        private set
    var wasCacheCleared = false
        private set

    private var added = 0

    override fun getClustersStream(): Flow<List<Cluster>> = clustersFlow.asStateFlow()

    override fun getActiveClusterStream(): Flow<Cluster?> =
        clustersFlow.map { list -> list.firstOrNull { it.isActive } }

    override suspend fun hasAdminAccess(kubeconfigRaw: String): Result<Boolean> = adminResult

    override suspend fun addCluster(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean,
        limitedAccess: LimitedAccess?,
    ): Result<Cluster> {
        requestedAccess += limitedAccess
        addResult?.let { return it }
        val cluster = Cluster(
            id = "added-${++added}",
            name = customName ?: "test-cluster",
            serverUrl = "https://127.0.0.1:6443",
            contextName = "test-cluster",
            isActive = setAsActive,
        )
        clustersFlow.value =
            clustersFlow.value.map { if (setAsActive) it.copy(isActive = false) else it } + cluster
        return Result.Success(cluster)
    }

    override suspend fun setActiveCluster(id: String): Result<Unit> {
        setActiveResult?.let { return it }
        clustersFlow.value = clustersFlow.value.map { it.copy(isActive = it.id == id) }
        return Result.Success(Unit)
    }

    override suspend fun updateClusterName(id: String, newName: String): Result<Unit> {
        clustersFlow.value =
            clustersFlow.value.map { if (it.id == id) it.copy(name = newName) else it }
        return Result.Success(Unit)
    }

    override suspend fun deleteCluster(id: String): Result<Unit> {
        clustersFlow.value = clustersFlow.value.filterNot { it.id == id }
        return Result.Success(Unit)
    }

    override suspend fun clearCachedData(): Result<Unit> {
        wasCacheCleared = true
        return Result.Success(Unit)
    }

    override suspend fun testClusterById(id: String): Result<String> = testResult

    override suspend fun checkClusterHealth(id: String): Result<ClusterHealth> {
        healthChecks++
        delay(healthDelayMs)
        return healthResult
    }

    var infoResult: Result<ClusterInfo> = Result.Success(ClusterInfo(emptyList(), true))

    override suspend fun getClusterInfo(id: String): Result<ClusterInfo> = infoResult

    companion object {
        val DEFAULT_CLUSTER = Cluster(
            id = "c-1",
            name = "prod-cluster",
            serverUrl = "https://127.0.0.1:6443",
            contextName = "prod",
            isActive = true,
        )
    }
}
