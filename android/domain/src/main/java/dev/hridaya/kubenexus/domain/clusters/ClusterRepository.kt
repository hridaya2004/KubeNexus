package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

interface ClusterRepository {
    fun getClustersStream(): Flow<List<Cluster>>
    fun getActiveClusterStream(): Flow<Cluster?>
    suspend fun addCluster(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean = true,
    ): Result<Cluster>

    suspend fun setActiveCluster(id: String): Result<Unit>
    suspend fun deleteCluster(id: String): Result<Unit>

    /** Deletes cached cluster data for every cluster, keeping the clusters and credentials. */
    suspend fun clearCachedData(): Result<Unit>
    suspend fun testClusterById(id: String): Result<String>
    suspend fun checkClusterHealth(id: String): Result<ClusterHealth>

    /** Lists the cluster's nodes with their live usage. Reads only; nothing is stored. */
    suspend fun getClusterInfo(id: String): Result<ClusterInfo>
    suspend fun updateClusterName(id: String, newName: String): Result<Unit>
}
