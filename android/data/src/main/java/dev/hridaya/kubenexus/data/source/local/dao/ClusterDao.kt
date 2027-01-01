package dev.hridaya.kubenexus.data.source.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ClusterDao : ClusterCleanupDao {

    @Query("SELECT * FROM clusters ORDER BY createdAt DESC")
    fun observeClusters(): Flow<List<ClusterEntity>>

    @Query("SELECT * FROM clusters WHERE isActive = 1 LIMIT 1")
    fun observeActiveCluster(): Flow<ClusterEntity?>

    @Query("SELECT * FROM clusters WHERE id = :id LIMIT 1")
    suspend fun getClusterById(id: String): ClusterEntity?

    @Query("SELECT * FROM clusters")
    suspend fun getAllClusters(): List<ClusterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCluster(cluster: ClusterEntity)

    @Update
    suspend fun updateCluster(cluster: ClusterEntity)

    /** Makes the cluster with [id] active and every other one inactive. */
    @Query("UPDATE clusters SET isActive = (id = :id)")
    suspend fun setActiveCluster(id: String)

    /**
     * Inserts [cluster], deactivating every other cluster if it is the active one. Both
     * happen in one transaction, so observers of the active cluster never see two.
     */
    @Transaction
    suspend fun addCluster(cluster: ClusterEntity) {
        insertCluster(cluster)
        if (cluster.isActive) {
            setActiveCluster(cluster.id)
        }
    }

    @Query("UPDATE clusters SET name = :name WHERE id = :id")
    suspend fun updateClusterName(id: String, name: String)
}
