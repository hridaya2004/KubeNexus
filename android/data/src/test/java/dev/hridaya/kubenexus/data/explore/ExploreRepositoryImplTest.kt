package dev.hridaya.kubenexus.data.explore

import android.database.sqlite.SQLiteBlobTooBigException
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.NoOpKubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.FakeKubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.NativeBridgeJsonParser
import dev.hridaya.kubenexus.data.source.local.dao.ApiResourceDao
import dev.hridaya.kubenexus.data.source.local.dao.ExplainedResourceDao
import dev.hridaya.kubenexus.data.source.local.dao.OpenApiSchemaDao
import dev.hridaya.kubenexus.data.source.local.entity.ApiResourceEntity
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.data.source.local.entity.ExplainedResourceEntity
import dev.hridaya.kubenexus.data.source.local.entity.OpenApiSchemaEntity
import dev.hridaya.kubenexus.data.source.local.entity.SyncMetadataEntity
import dev.hridaya.kubenexus.data.testing.InMemoryClusterDao
import dev.hridaya.kubenexus.domain.explore.ApiResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExploreRepositoryImplTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeClusterDao: InMemoryClusterDao
    private lateinit var fakeApiResourceDao: FakeApiResourceDao
    private lateinit var fakeExplainedResourceDao: FakeExplainedResourceDao
    private lateinit var fakeOpenApiSchemaDao: FakeOpenApiSchemaDao
    private lateinit var fakeNativeBridge: FakeNativeBridge
    private lateinit var repository: ExploreRepositoryImpl

    @Before
    fun setUp() {
        fakeClusterDao = InMemoryClusterDao()
        fakeApiResourceDao = FakeApiResourceDao()
        fakeExplainedResourceDao = FakeExplainedResourceDao()
        fakeOpenApiSchemaDao = FakeOpenApiSchemaDao()
        fakeNativeBridge = FakeNativeBridge()

        repository = ExploreRepositoryImpl(
            clusterCalls = ClusterCallRunner(
                fakeClusterDao,
                NoOpKubeconfigEncryptor,
                testDispatcherProvider,
            ),
            apiResourceDao = fakeApiResourceDao,
            explainedResourceDao = fakeExplainedResourceDao,
            openApiSchemaDao = fakeOpenApiSchemaDao,
            nativeBridge = fakeNativeBridge,
            jsonParser = NativeBridgeJsonParser(),
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @Test
    fun `fetchApiResources saves items to room and deletes removed items on subsequent fetch`() =
        runTest(testDispatcher) {
            val clusterId = "cluster-1"
            fakeClusterDao.insertCluster(
                ClusterEntity(
                    id = clusterId,
                    name = "test-cluster",
                    serverUrl = "https://127.0.0.1:6443",
                    rawKubeconfig = "raw",
                    contextName = "ctx",
                    userName = "user",
                    namespace = "default",
                    isActive = true,
                    createdAt = 1000L,
                ),
            )

            // First fetch with 3 resources
            fakeNativeBridge.mockResources = listOf(
                ApiResource(name = "pods", kind = "Pod", groupVersion = "v1"),
                ApiResource(name = "services", kind = "Service", groupVersion = "v1"),
                ApiResource(name = "deployments", kind = "Deployment", groupVersion = "apps/v1"),
            )

            val result1 = repository.fetchApiResources(clusterId)
            assertTrue(result1 is Result.Success)

            val streamed1 = repository.getApiResourcesStream(clusterId).first()
            assertEquals(3, streamed1.size)
            assertEquals(listOf("pods", "services", "deployments"), streamed1.map { it.name })

            val lastRefreshed1 = repository.getLastRefreshedStream(clusterId).first()
            assertNotNull(lastRefreshed1)

            // Also explain "services" and "pods"
            val explainResult = repository.explainResource(clusterId, "services", "v1")
            assertTrue(explainResult is Result.Success)
            assertNotNull(
                fakeExplainedResourceDao.getExplainedResource(
                    clusterId,
                    "services",
                    "v1",
                ),
            )

            // Second fetch where "services" is removed
            fakeNativeBridge.mockResources = listOf(
                ApiResource(name = "pods", kind = "Pod", groupVersion = "v1"),
                ApiResource(name = "deployments", kind = "Deployment", groupVersion = "apps/v1"),
            )

            val result2 = repository.fetchApiResources(clusterId)
            assertTrue(result2 is Result.Success)

            val streamed2 = repository.getApiResourcesStream(clusterId).first()
            assertEquals(2, streamed2.size)
            assertEquals(listOf("pods", "deployments"), streamed2.map { it.name })

            // "services" explained resource should now be deleted from Room DB
            assertNull(fakeExplainedResourceDao.getExplainedResource(clusterId, "services", "v1"))
        }

    @Test
    fun `explainResource caches in room and returns error on bridge failure`() =
        runTest(testDispatcher) {
            val clusterId = "cluster-1"
            fakeClusterDao.insertCluster(
                ClusterEntity(
                    id = clusterId,
                    name = "test-cluster",
                    serverUrl = "https://127.0.0.1:6443",
                    rawKubeconfig = "raw",
                    contextName = "ctx",
                    userName = "user",
                    namespace = "default",
                    isActive = true,
                    createdAt = 1000L,
                ),
            )

            val result = repository.explainResource(clusterId, "pods", "v1")
            assertTrue(result is Result.Success)
            val explainData = (result as Result.Success).data
            assertEquals("Pod", explainData.kind)
            assertEquals(1, explainData.fields.size)

            // Verify stored in Room
            val cached = fakeExplainedResourceDao.getExplainedResource(clusterId, "pods", "v1")
            assertNotNull(cached)
            assertEquals("Pod", cached!!.kind)

            // Now simulate a schema fetch failure on force refresh: explainResource should
            // return Error so failed refresh is not counted as success, and the cached
            // explanation must survive untouched.
            fakeNativeBridge.shouldFailSchema = true
            val failedResult =
                repository.explainResource(clusterId, "pods", "v1", forceRefresh = true)
            assertTrue(failedResult is Result.Error)

            // Test direct getCachedExplainedResource returns cached schema
            val directCached = repository.getCachedExplainedResource(clusterId, "pods", "v1")
            assertNotNull(directCached)
            assertEquals("Pod", directCached!!.kind)
            assertEquals("Pod is a collection of containers", directCached.description)
            assertEquals("spec", directCached.fields.first().name)
        }

    private class FakeExplainedResourceDao : ExplainedResourceDao {
        private val storage = mutableMapOf<String, ExplainedResourceEntity>()

        override suspend fun getExplainedResource(
            clusterId: String,
            resourceOrKind: String,
            groupVersion: String,
        ): ExplainedResourceEntity? {
            val rk = resourceOrKind.lowercase()
            return storage.values.firstOrNull { entity ->
                entity.clusterId == clusterId &&
                    (entity.resourceOrKind == rk || entity.kind.lowercase() == rk) &&
                    (groupVersion.isEmpty() || entity.groupVersion == groupVersion)
            }
        }

        override suspend fun insertExplainedResource(explained: ExplainedResourceEntity) {
            storage[explained.id] = explained
        }

        override suspend fun deleteExplainedResourcesForCluster(clusterId: String) {
            storage.entries.removeIf { it.value.clusterId == clusterId }
        }

        override suspend fun deleteOrphanedExplainedResources(
            clusterId: String,
            activeResources: List<String>,
        ) {
            val activeSet = activeResources.map { it.lowercase() }.toSet()
            storage.entries.removeIf { entry ->
                entry.value.clusterId == clusterId &&
                    entry.value.resourceOrKind !in activeSet &&
                    entry.value.kind.lowercase() !in activeSet
            }
        }
    }

    private class FakeApiResourceDao : ApiResourceDao {
        private val resourcesMap = mutableMapOf<String, List<ApiResourceEntity>>()
        private val resourcesFlow =
            MutableStateFlow<Map<String, List<ApiResourceEntity>>>(emptyMap())
        private val metadataMap = mutableMapOf<String, Long>()
        private val metadataFlow = MutableStateFlow<Map<String, Long>>(emptyMap())

        override fun getApiResourcesStream(clusterId: String): Flow<List<ApiResourceEntity>> = resourcesFlow.map {
            it[clusterId].orEmpty()
        }

        override suspend fun getApiResourcesList(clusterId: String): List<ApiResourceEntity> =
            resourcesMap[clusterId].orEmpty()

        override suspend fun getResourceIdsForCluster(clusterId: String): List<String> = resourcesMap[clusterId]?.map {
            it.id
        }.orEmpty()

        override suspend fun insertApiResources(resources: List<ApiResourceEntity>) {
            val clusterId = resources.firstOrNull()?.clusterId ?: return
            val existing = resourcesMap[clusterId]?.toMutableList() ?: mutableListOf()
            existing.addAll(resources)
            resourcesMap[clusterId] = existing
            resourcesFlow.value = resourcesMap.toMap()
        }

        override suspend fun deleteApiResourcesForCluster(clusterId: String) {
            resourcesMap.remove(clusterId)
            resourcesFlow.value = resourcesMap.toMap()
        }

        override suspend fun deleteApiResourcesByIds(ids: List<String>) {
            val idSet = ids.toSet()
            resourcesMap.keys.forEach { clusterId ->
                val list = resourcesMap[clusterId]?.filter { it.id !in idSet }.orEmpty()
                resourcesMap[clusterId] = list
            }
            resourcesFlow.value = resourcesMap.toMap()
        }

        override suspend fun syncApiResources(
            clusterId: String,
            resources: List<ApiResourceEntity>,
            timestamp: Long,
            chunkSize: Int,
        ) {
            resourcesMap[clusterId] = resources
            resourcesFlow.value = resourcesMap.toMap()

            metadataMap["${clusterId}_api_resources"] = timestamp
            metadataFlow.value = metadataMap.toMap()
        }

        override fun getSyncMetadataStream(key: String): Flow<Long?> = metadataFlow.map { it[key] }

        override suspend fun getLastRefreshedTime(key: String): Long? = metadataMap[key]

        override suspend fun insertSyncMetadata(metadata: SyncMetadataEntity) {
            metadataMap[metadata.key] = metadata.lastRefreshedAt
            metadataFlow.value = metadataMap.toMap()
        }
    }

    @Test
    fun `explainResource resolves custom resources through discovery GVKs`() =
        runTest(testDispatcher) {
            val clusterId = "cluster-1"
            fakeClusterDao.insertCluster(
                ClusterEntity(
                    id = clusterId,
                    name = "test-cluster",
                    serverUrl = "https://127.0.0.1:6443",
                    rawKubeconfig = "raw",
                    contextName = "ctx",
                    userName = "user",
                    namespace = "default",
                    isActive = true,
                    createdAt = 1000L,
                ),
            )

            fakeNativeBridge.mockResources = listOf(
                ApiResource(
                    name = "policies",
                    kind = "Policy",
                    group = "kyverno.io",
                    version = "v1",
                    groupVersion = "kyverno.io/v1",
                ),
            )
            assertTrue(repository.fetchApiResources(clusterId) is Result.Success)

            // Irregular plural: only the discovery GVK path can resolve this.
            val result = repository.explainResource(clusterId, "policies", "kyverno.io/v1")
            assertTrue(result is Result.Success)
            val explain = (result as Result.Success).data
            assertEquals("Policy", explain.kind)
            assertEquals("Kyverno policy rule set.", explain.description)
        }

    // A stored schema that can no longer be read must be dropped and fetched again, instead of
    // failing every explain for that cluster until the app is reinstalled.
    @Test
    fun `an unreadable stored schema is replaced by a fresh one`() = runTest(testDispatcher) {
        insertTestCluster("cluster-1")
        fakeOpenApiSchemaDao.storage["cluster-1"] =
            OpenApiSchemaEntity(clusterId = "cluster-1", schemaGzip = ByteArray(8), fetchedAt = 1L)
        fakeOpenApiSchemaDao.shouldFailReads = true

        val result = repository.explainResource("cluster-1", "pods", "v1")

        assertTrue(result is Result.Success)
        assertEquals("Pod", (result as Result.Success).data.kind)
    }

    @Test
    fun `a resource missing from a fresh schema does not download it again`() =
        runTest(testDispatcher) {
            insertTestCluster("cluster-1")

            val first = repository.explainResource("cluster-1", "widgets", "example.com/v1")
            val second = repository.explainResource("cluster-1", "widgets", "example.com/v1")

            assertTrue(first is Result.Error)
            assertTrue(second is Result.Error)
            assertEquals(1, fakeNativeBridge.schemaFetches)
        }

    @Test
    fun `a schema that cannot be parsed is an error, not a crash`() = runTest(testDispatcher) {
        insertTestCluster("cluster-1")
        fakeNativeBridge.mockSchemaJson = "{ this is not json"

        val result = repository.explainResource("cluster-1", "pods", "v1")

        assertTrue(result is Result.Error)
    }

    @Test
    fun `without a cluster nothing is read or fetched`() = runTest(testDispatcher) {
        fakeApiResourceDao.insertApiResources(
            listOf(ApiResource(name = "pods", kind = "Pod").toEntity("offline")),
        )

        assertTrue(repository.getApiResourcesStream(null).first().isEmpty())
        assertTrue(repository.fetchApiResources(null) is Result.Error)
        assertTrue(repository.explainResource(null, "pods", "v1") is Result.Error)
        assertEquals(0, fakeNativeBridge.schemaFetches)
    }

    @Test
    fun `an unknown cluster is not found and nothing is fetched`() = runTest(testDispatcher) {
        val resources = repository.fetchApiResources("gone")
        val explain = repository.explainResource("gone", "pods", "v1")

        assertTrue((resources as Result.Error).error is AppError.NotFound)
        assertTrue((explain as Result.Error).error is AppError.NotFound)
        assertEquals(0, fakeNativeBridge.schemaFetches)
    }

    @Test
    fun `explain picks the requested group when two share a name`() = runTest(testDispatcher) {
        insertTestCluster("cluster-1")
        fakeNativeBridge.mockSchemaJson = javaClass.classLoader!!
            .getResourceAsStream("openapi-pod-multiversion.json")!!.bufferedReader().readText()
        fakeNativeBridge.mockResources = listOf(
            ApiResource(name = "pods", kind = "Pod", version = "v1", groupVersion = "v1"),
            ApiResource(
                name = "pods",
                kind = "Pod",
                group = "something",
                version = "v2",
                groupVersion = "something/v2",
            ),
        )
        repository.fetchApiResources("cluster-1")

        val result = repository.explainResource("cluster-1", "pods", "something/v2")

        assertEquals("Something pod.", (result as Result.Success).data.description)
    }

    private suspend fun insertTestCluster(id: String) {
        fakeClusterDao.insertCluster(
            ClusterEntity(
                id = id,
                name = "test-cluster",
                serverUrl = "https://127.0.0.1:6443",
                rawKubeconfig = "raw",
                contextName = "ctx",
                userName = "user",
                namespace = "default",
                isActive = true,
                createdAt = 1000L,
            ),
        )
    }

    private class FakeNativeBridge : FakeKubeNexusNativeBridge() {
        var mockResources: List<ApiResource> = emptyList()
        var mockSchemaJson: String = loadSchemaFixture()
        var shouldFailSchema: Boolean = false

        override fun listApiResources(rawKubeconfig: String): Result<List<ApiResource>> =
            Result.Success(mockResources)

        var schemaFetches = 0

        override fun openApiSchemaJson(rawKubeconfig: String): Result<String> {
            schemaFetches++
            if (shouldFailSchema) {
                return Result.Error(AppError.Network("Network error"))
            }
            return Result.Success(mockSchemaJson)
        }

        private fun loadSchemaFixture(): String =
            javaClass.classLoader!!
                .getResourceAsStream("openapi-schema-test.json")!!
                .bufferedReader()
                .readText()
    }

    private class FakeOpenApiSchemaDao : OpenApiSchemaDao {
        val storage = mutableMapOf<String, OpenApiSchemaEntity>()

        /** Simulates a stored row larger than the 2 MB CursorWindow. */
        var shouldFailReads = false

        override suspend fun getForCluster(clusterId: String): OpenApiSchemaEntity? {
            if (shouldFailReads) throw SQLiteBlobTooBigException("Row too big to fit into CursorWindow")
            return storage[clusterId]
        }

        override suspend fun upsert(schema: OpenApiSchemaEntity) {
            storage[schema.clusterId] = schema
        }

        override suspend fun deleteForCluster(clusterId: String) {
            storage.remove(clusterId)
        }
    }
}
