package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.coroutines.flow.Flow

interface ClusterRepository {
    fun getClustersStream(): Flow<List<Cluster>>
    fun getActiveClusterStream(): Flow<Cluster?>

    /** Connects with an unsaved kubeconfig and tells whether it has full control of the cluster. */
    suspend fun hasAdminAccess(kubeconfigRaw: String): Result<Boolean>

    /**
     * Saves a cluster once it answers. With [limitedAccess], [kubeconfigRaw] is only used to make
     * a service account in the cluster, and what is saved is a kubeconfig for that account.
     */
    suspend fun addCluster(
        kubeconfigRaw: String,
        customName: String?,
        setAsActive: Boolean = true,
        limitedAccess: LimitedAccess? = null,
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
