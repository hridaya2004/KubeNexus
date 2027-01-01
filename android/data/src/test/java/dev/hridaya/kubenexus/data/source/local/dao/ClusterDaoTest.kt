package dev.hridaya.kubenexus.data.source.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.hridaya.kubenexus.data.source.local.KubeNexusDatabase
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.data.source.local.entity.NamespaceEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClusterDaoTest {

    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        KubeNexusDatabase::class.java,
    ).build()
    private val clusters = database.clusterDao()
    private val namespaces = database.namespaceDao()

    @After
    fun close() = database.close()

    @Test
    fun `only the last cluster made active is active`() = runTest {
        addBoth()
        assertEquals(listOf("b"), activeIds())

        clusters.setActiveCluster("a")
        assertEquals(listOf("a"), activeIds())
    }

    @Test
    fun `deleting a cluster keeps the others and their cached data`() = runTest {
        addBoth()

        clusters.deleteClusterWithCachedData("a")

        assertEquals(listOf("b"), clusters.getAllClusters().map { it.id })
        assertEquals(0, cachedNamespaces("a"))
        assertEquals(1, cachedNamespaces("b"))
    }

    @Test
    fun `clearing cached data empties it for every cluster and keeps the clusters`() = runTest {
        addBoth()

        clusters.clearCachedData()

        assertEquals(listOf("a", "b"), clusters.getAllClusters().map { it.id }.sorted())
        assertEquals(0, cachedNamespaces("a") + cachedNamespaces("b"))
    }

    private suspend fun addBoth() = listOf("a", "b").forEach { id ->
        clusters.addCluster(
            ClusterEntity(
                id = id,
                name = id,
                serverUrl = "https://k8s.example.com",
                rawKubeconfig = "",
                contextName = "ctx",
                userName = "admin",
                namespace = "default",
                isActive = true,
                createdAt = 1000L,
            ),
        )
        namespaces.insertNamespaces(listOf(NamespaceEntity(id = "$id-web", clusterId = id, name = "web")))
    }

    private suspend fun activeIds() = clusters.getAllClusters().filter { it.isActive }.map { it.id }

    private suspend fun cachedNamespaces(clusterId: String) =
        namespaces.getNamespacesStream(clusterId).first().size
}
