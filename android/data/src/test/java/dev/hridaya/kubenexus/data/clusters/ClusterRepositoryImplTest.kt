package dev.hridaya.kubenexus.data.clusters

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.nativebridge.FakeKubeNexusNativeBridge
import dev.hridaya.kubenexus.data.source.local.entity.ClusterEntity
import dev.hridaya.kubenexus.data.testing.InMemoryClusterDao
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ClusterRepositoryImplTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeDao: InMemoryClusterDao
    private lateinit var encryptor: AesGcmKubeconfigEncryptor
    private lateinit var fakeTester: ClusterConnectionTester
    private var pingFailure: String? = null
    private lateinit var repository: ClusterRepositoryImpl

    private val sampleKubeconfig = """
        apiVersion: v1
        clusters:
        - cluster:
            certificate-authority-data: LS0tLS1CRUdJTi...
            server: https://192.168.49.2:8443
          name: minikube
        contexts:
        - context:
            cluster: minikube
            namespace: default
            user: minikube
          name: minikube
        current-context: minikube
        kind: Config
        preferences: {}
        users:
        - name: minikube
          user:
            client-certificate-data: LS0tLS1CRUdJTi...
            client-key-data: LS0tLS1CRUdJTi...
            token: secret-token-12345
    """.trimIndent()

    @Before
    fun setUp() {
        fakeDao = InMemoryClusterDao()
        val secretKey = AesGcmKubeconfigEncryptor.generateKey()
        encryptor = AesGcmKubeconfigEncryptor(secretKey)

        val fakeNativeBridge = FakeKubeNexusNativeBridge()

        fakeTester = object : ClusterConnectionTester(fakeNativeBridge) {
            override fun testConnection(parsed: ParsedKubeconfig): String {
                pingFailure?.let { throw Exception(it) }
                return "Reachable & Healthy (HTTP 200 OK)"
            }
        }

        repository = ClusterRepositoryImpl(
            clusterDao = fakeDao,
            clusterCalls = ClusterCallRunner(fakeDao, encryptor, testDispatcherProvider),
            connectionTester = fakeTester,
            nativeBridge = fakeNativeBridge,
            encryptor = encryptor,
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @Test
    fun `addCluster encrypts kubeconfig before persisting to DAO`() = runTest(testDispatcher) {
        val result = repository.addCluster(
            kubeconfigRaw = sampleKubeconfig,
            customName = "Encrypted Cluster",
            setAsActive = true,
        )

        assertTrue(result is Result.Success)
        val addedCluster = (result as Result.Success).data
        assertEquals("Encrypted Cluster", addedCluster.name)

        // Verify the persisted entity in DAO is encrypted
        val persistedEntity = fakeDao.getClusterById(addedCluster.id)
        assertNotNull(persistedEntity)
        assertTrue(persistedEntity!!.rawKubeconfig.startsWith("enc:v1:"))
        assertFalse(persistedEntity.rawKubeconfig.contains("secret-token-12345"))
        assertEquals(sampleKubeconfig, encryptor.decrypt(persistedEntity.rawKubeconfig))
    }

    @Test
    fun `adding an active cluster leaves it the only active one, and an inactive one changes nothing`() =
        runTest(testDispatcher) {
            val first = (
                repository.addCluster(
                    sampleKubeconfig,
                    "First",
                    setAsActive = true,
                ) as Result.Success
                ).data
            val second = (
                repository.addCluster(
                    sampleKubeconfig,
                    "Second",
                    setAsActive = true,
                ) as Result.Success
                ).data
            val third = (
                repository.addCluster(
                    sampleKubeconfig,
                    "Third",
                    setAsActive = false,
                ) as Result.Success
                ).data

            assertEquals(
                listOf(second.id),
                fakeDao.getAllClusters().filter { it.isActive }.map { it.id },
            )
            assertFalse(fakeDao.getClusterById(first.id)!!.isActive)
            assertFalse(fakeDao.getClusterById(third.id)!!.isActive)
        }

    @Test
    fun `getClustersStream decrypts stored encrypted kubeconfig`() =
        runTest(testDispatcher) {
            val encryptedKubeconfig = encryptor.encrypt(sampleKubeconfig)
            fakeDao.insertCluster(
                ClusterEntity(
                    id = "c-100",
                    name = "Test Prod",
                    serverUrl = "https://k8s.example.com",
                    rawKubeconfig = encryptedKubeconfig,
                    contextName = "prod-ctx",
                    userName = "admin",
                    namespace = "default",
                    isActive = true,
                    createdAt = 1000L,
                ),
            )

            val streamList = repository.getClustersStream().first()
            assertEquals(1, streamList.size)
            assertFalse(streamList[0].areCredentialsUnavailable)
        }

    @Test
    fun `checkClusterHealth queries health status successfully`() = runTest(testDispatcher) {
        val addResult = repository.addCluster(sampleKubeconfig, "Test Cluster")
        assertTrue(addResult is Result.Success)
        val clusterId = (addResult as Result.Success).data.id

        val healthResult = repository.checkClusterHealth(clusterId)
        assertTrue(healthResult is Result.Success)
        val health = (healthResult as Result.Success).data
        assertTrue(health.isLive)
        assertTrue(health.isReady)
        assertEquals("v1.30.0", health.serverVersion)
        assertEquals("Ready", health.statusMessage)
    }

    @Test
    fun `every call to a cluster that is no longer saved says so`() = runTest(testDispatcher) {
        val gone = Result.Error(AppError.NotFound("Cluster 'gone' not found"))

        assertEquals(gone, repository.setActiveCluster("gone"))
        assertEquals(gone, repository.testClusterById("gone"))
        assertEquals(gone, repository.checkClusterHealth("gone"))
        assertEquals(gone, repository.getClusterInfo("gone"))
    }

    @Test
    fun `a cluster that does not answer is not made active`() = runTest(testDispatcher) {
        repository.addCluster(sampleKubeconfig, "First")
        val second = repository.addCluster(sampleKubeconfig, "Second", setAsActive = false)
        pingFailure = "connection refused"

        val result = repository.setActiveCluster((second as Result.Success).data.id)

        assertTrue((result as Result.Error).error.message.contains("connection refused"))
        assertEquals("First", repository.getActiveClusterStream().first()?.name)
    }

    @Test
    fun `getClusterInfo lists nodes of a stored cluster`() = runTest(testDispatcher) {
        val clusterId = (repository.addCluster(sampleKubeconfig, "c") as Result.Success).data.id

        val result = repository.getClusterInfo(clusterId)

        assertEquals(Result.Success(ClusterInfo(emptyList(), hasMetrics = true)), result)
    }
}
