package dev.hridaya.kubenexus.data.testing

import dev.hridaya.kubenexus.data.source.local.dao.ClusterDao
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Holds clusters in memory; cached-data cleanup is a no-op. */
internal class InMemoryClusterDao : ClusterDao {

    private val clusters = MutableStateFlow<Map<String, ClusterEntity>>(emptyMap())

    /** Adds an active cluster whose stored kubeconfig is [rawKubeconfig]. */
    fun seed(id: String, rawKubeconfig: String) {
        clusters.value += id to ClusterEntity(
            id = id,
            name = "Test Cluster",
            serverUrl = "https://k8s.example.com",
            rawKubeconfig = rawKubeconfig,
            contextName = "ctx",
            userName = "admin",
            namespace = "default",
            isActive = true,
            createdAt = 1000L,
        )
    }

    override fun observeClusters(): Flow<List<ClusterEntity>> = clusters.map { it.values.toList() }

    override fun observeActiveCluster(): Flow<ClusterEntity?> =
        clusters.map { it.values.firstOrNull { cluster -> cluster.isActive } }

    override suspend fun getClusterById(id: String): ClusterEntity? = clusters.value[id]

    override suspend fun getAllClusters(): List<ClusterEntity> = clusters.value.values.toList()

    override suspend fun insertCluster(cluster: ClusterEntity) {
        clusters.value += cluster.id to cluster
    }

    override suspend fun updateCluster(cluster: ClusterEntity) = insertCluster(cluster)

    override suspend fun deleteCluster(id: String) {
        clusters.value -= id
    }

    override suspend fun deleteNamespaces(clusterId: String?) = Unit
    override suspend fun deleteApiResources(clusterId: String?) = Unit
    override suspend fun deleteExplainedResources(clusterId: String?) = Unit
    override suspend fun deleteOpenApiSchemas(clusterId: String?) = Unit
    override suspend fun deleteSyncMetadata(clusterId: String?) = Unit

    override suspend fun setActiveCluster(id: String) {
        clusters.value = clusters.value.mapValues { (key, cluster) -> cluster.copy(isActive = key == id) }
    }

    override suspend fun updateClusterName(id: String, name: String) {
        clusters.value[id]?.let { clusters.value += id to it.copy(name = name) }
    }
}
