package dev.hridaya.kubenexus.data.pods

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.AesGcmKubeconfigEncryptor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.FakeKubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.LogStreamHandle
import dev.hridaya.kubenexus.data.nativebridge.LogStreamListener
import dev.hridaya.kubenexus.data.testing.InMemoryClusterDao
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PodRepositoryImplTest {

    private val testDispatcher = StandardTestDispatcher()
    private val encryptor = AesGcmKubeconfigEncryptor(AesGcmKubeconfigEncryptor.generateKey())
    private val clusterDao = InMemoryClusterDao()
    private val bridge = RecordingPodBridge()

    private val repository = PodRepositoryImpl(
        clusterCalls = ClusterCallRunner(
            clusterDao,
            encryptor,
            TestDispatcherProvider(testDispatcher),
        ),
        nativeBridge = bridge,
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    private fun givenCluster() =
        clusterDao.seed(id = CLUSTER, rawKubeconfig = encryptor.encrypt(KUBECONFIG))

    @Test
    fun `logs are fetched with the decrypted kubeconfig and the requested container and tail`() =
        runTest(testDispatcher) {
            givenCluster()

            val result = repository.getPodLogs(CLUSTER, NGINX, tailLines = 50, isPrevious = false)

            assertEquals(Result.Success("log line"), result)
            assertEquals(Triple(KUBECONFIG, NGINX, 50L), bridge.lastLogsRequest)
        }

    @Test
    fun `single pod metrics pass through a missing sample`() = runTest(testDispatcher) {
        givenCluster()

        val result = repository.getSinglePodMetrics(CLUSTER, "web", "web-1")

        assertEquals(Result.Success(null), result)
    }

    @Test
    fun `metrics failures are reported as sanitized network errors`() = runTest(testDispatcher) {
        givenCluster()
        bridge.metricsResult =
            Result.Error(AppError.Unknown("metrics denied: token: secret-token-12345"))

        val result = repository.getSinglePodMetrics(CLUSTER, "web", "web-1")

        assertEquals(Result.Error(AppError.Network("metrics denied: token: [REDACTED]")), result)
    }

    @Test
    fun `a log stream without a cluster reports why instead of hanging`() =
        runTest(testDispatcher) {
            val (lines, failure) = streamedFrom(cluster = null)

            assertEquals(emptyList<String>(), lines)
            assertEquals("No cluster selected", failure?.message)
        }

    @Test
    fun `a log stream that fails to start reports a sanitized error`() = runTest(testDispatcher) {
        givenCluster()
        bridge.streamResult =
            Result.Error(AppError.Unknown("stream denied: token: secret-token-12345"))

        val (lines, failure) = streamedFrom(CLUSTER)

        assertEquals(emptyList<String>(), lines)
        assertEquals("stream denied: token: [REDACTED]", failure?.message)
    }

    @Test
    fun `a log stream that breaks delivers its lines first and then fails with the reason`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.onStream = { listener ->
                listener.onLine("GET /healthz 200")
                listener.onError("unexpected EOF")
                listener.onDone()
            }

            val (lines, failure) = streamedFrom(CLUSTER)

            assertEquals(listOf("GET /healthz 200"), lines)
            assertEquals("unexpected EOF", failure?.message)
        }

    @Test
    fun `a log stream ends without a failure when the container stops`() =
        runTest(testDispatcher) {
            givenCluster()
            bridge.onStream = { listener ->
                listener.onLine("bye")
                listener.onDone()
            }

            assertEquals(listOf("bye") to null, streamedFrom(CLUSTER))
        }

    /** Every line of a stream that ends by itself, and what it failed with, if anything. */
    private suspend fun streamedFrom(cluster: String?): Pair<List<String>, Throwable?> {
        val lines = mutableListOf<String>()
        var failure: Throwable? = null
        repository.streamPodLogs(cluster, NGINX, tailLines = 50)
            .catch { failure = it }
            .collect { lines += it }
        return lines to failure
    }

    private class RecordingPodBridge : FakeKubeNexusNativeBridge() {
        var lastLogsRequest: Triple<String, ContainerRef, Long>? = null
        var metricsResult: Result<PodMetricSample?> = Result.Success(null)
        var streamResult: Result<LogStreamHandle> = Result.Success(LogStreamHandle {})
        var onStream: (LogStreamListener) -> Unit = {}

        override fun getPodLogs(
            rawKubeconfig: String,
            container: ContainerRef,
            tailLines: Long,
            isPrevious: Boolean,
        ): Result<String> {
            lastLogsRequest = Triple(rawKubeconfig, container, tailLines)
            return Result.Success("log line")
        }

        override fun topPod(
            rawKubeconfig: String,
            namespace: String,
            podName: String,
        ): Result<PodMetricSample?> = metricsResult

        override fun streamPodLogs(
            rawKubeconfig: String,
            container: ContainerRef,
            tailLines: Long,
            listener: LogStreamListener,
        ): Result<LogStreamHandle> {
            onStream(listener)
            return streamResult
        }
    }

    private companion object {
        const val CLUSTER = "c-1"
        val NGINX = ContainerRef("web", "web-1", "nginx")
        const val KUBECONFIG =
            "apiVersion: v1\nkind: Config\nusers:\n- name: u\n  user:\n    token: secret-token-12345"
    }
}
