package dev.hridaya.kubenexus.data.source.local.dao

import androidx.room.Query
import androidx.room.Transaction

/**
 * Deletes clusters and what is cached from them. The child tables carry a plain `clusterId`
 * column with no foreign key, so nothing cascades. Each cache query takes one cluster, or null
 * for all of them.
 */
internal interface ClusterCleanupDao {

    @Query("DELETE FROM clusters WHERE id = :id")
    suspend fun deleteCluster(id: String)

    @Query("DELETE FROM namespaces WHERE :clusterId IS NULL OR clusterId = :clusterId")
    suspend fun deleteNamespaces(clusterId: String?)

    @Query("DELETE FROM api_resources WHERE :clusterId IS NULL OR clusterId = :clusterId")
    suspend fun deleteApiResources(clusterId: String?)

    @Query("DELETE FROM explained_resources WHERE :clusterId IS NULL OR clusterId = :clusterId")
    suspend fun deleteExplainedResources(clusterId: String?)

    @Query("DELETE FROM open_api_schemas WHERE :clusterId IS NULL OR clusterId = :clusterId")
    suspend fun deleteOpenApiSchemas(clusterId: String?)

    @Query("DELETE FROM sync_metadata WHERE :clusterId IS NULL OR clusterId = :clusterId")
    suspend fun deleteSyncMetadata(clusterId: String?)

    /**
     * Removes everything cached from the cluster (namespaces, discovery, explains, schemas and
     * sync timestamps), or from every cluster if null. It is all fetched again on the next
     * refresh. The clusters themselves stay, credentials included.
     */
    @Transaction
    suspend fun clearCachedData(clusterId: String? = null) {
        deleteNamespaces(clusterId)
        deleteApiResources(clusterId)
        deleteExplainedResources(clusterId)
        deleteOpenApiSchemas(clusterId)
        deleteSyncMetadata(clusterId)
    }

    @Transaction
    suspend fun deleteClusterWithCachedData(id: String) {
        clearCachedData(id)
        deleteCluster(id)
    }
}
