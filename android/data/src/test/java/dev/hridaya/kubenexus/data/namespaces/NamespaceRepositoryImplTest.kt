package dev.hridaya.kubenexus.data.namespaces

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.FakeKubeNexusNativeBridge
import dev.hridaya.kubenexus.data.testing.InMemoryClusterDao
import dev.hridaya.kubenexus.data.testing.InMemoryNamespaceDao
import dev.hridaya.kubenexus.domain.namespaces.Namespace
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class NamespaceRepositoryImplTest {

    private val testDispatcher = StandardTestDispatcher()
    private val encryptor = AesGcmKubeconfigEncryptor(AesGcmKubeconfigEncryptor.generateKey())
    private val clusterDao = InMemoryClusterDao().apply {
        seed(
            id = CLUSTER,
            rawKubeconfig = encryptor.encrypt("kubeconfig"),
        )
    }
    private val namespaceDao = InMemoryNamespaceDao()
    private var liveNamespaces: Result<List<Namespace>> = Result.Success(emptyList())

    private val bridge = object : FakeKubeNexusNativeBridge() {
        override fun listNamespaces(rawKubeconfig: String): Result<List<Namespace>> = liveNamespaces
    }

    private val repository = NamespaceRepositoryImpl(
        clusterCalls = ClusterCallRunner(
            clusterDao,
            encryptor,
            TestDispatcherProvider(testDispatcher),
        ),
        nativeBridge = bridge,
        namespaceDao = namespaceDao,
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun `offers the namespaces every cluster has until the first sync`() = runTest(testDispatcher) {
        assertEquals(listOf("default", "kube-system"), repository.observeNames(CLUSTER).first())
    }

    @Test
    fun `sync replaces the cached names, sorted`() = runTest(testDispatcher) {
        liveNamespaces =
            Result.Success(listOf(Namespace("team-b"), Namespace("default"), Namespace("team-a")))

        repository.sync(CLUSTER)

        assertEquals(
            listOf("default", "team-a", "team-b"),
            repository.observeNames(CLUSTER).first(),
        )
    }

    @Test
    fun `an empty answer keeps what is cached`() = runTest(testDispatcher) {
        liveNamespaces = Result.Success(listOf(Namespace("team-a")))
        repository.sync(CLUSTER)

        liveNamespaces = Result.Success(emptyList())
        repository.sync(CLUSTER)

        assertEquals(listOf("team-a"), repository.observeNames(CLUSTER).first())
    }

    private companion object {
        const val CLUSTER = "c-1"
    }
}
