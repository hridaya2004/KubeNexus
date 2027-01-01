package dev.hridaya.kubenexus.presentation.services.detail

import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.ResolveServiceForwardTargetUseCase
import dev.hridaya.kubenexus.domain.portforward.ServiceForward
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import dev.hridaya.kubenexus.domain.portforward.StartServicePortForwardUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.FakePortForwardSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ServicePortForwardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sessions = FakePortForwardSessionRepository()
    private val resources = FakeResourceRepository()
    private lateinit var viewModel: ServicePortForwardViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val dispatcherProvider = TestDispatcherProvider(testDispatcher)
        viewModel = ServicePortForwardViewModel(
            serviceName = "web-svc",
            namespace = "default",
            observeSessions = ObservePortForwardSessionsUseCase(sessions),
            resolveServiceForwardTargetUseCase = ResolveServiceForwardTargetUseCase(resources),
            startServicePortForward = StartServicePortForwardUseCase(sessions),
            activeCluster = activeClusterOf(testDispatcher),
            externalScope = TestScope(testDispatcher),
            dispatcherProvider = dispatcherProvider,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `start resolves target pod and opens tunnel`() = runTest(testDispatcher) {
        runCurrent()
        val service = ServiceDetails(
            name = "web-svc",
            namespace = "default",
            creationTimestampMillis = 1000L,
            type = "ClusterIP",
            clusterIP = "10.96.0.1",
            clusterIPs = listOf("10.96.0.1"),
            externalIPs = emptyList(),
            selector = mapOf("app" to "web"),
            ports = listOf(
                ServicePortDetail(
                    port = 80,
                    targetPort = 8080,
                    nodePort = null,
                    protocol = "TCP",
                    name = "http",
                ),
            ),
            labels = emptyMap(),
            annotations = emptyMap(),
        )
        resources.givenList(
            ResourceKinds.Pods,
            Result.Success(
                listOf(
                    Pod(
                        id = "1",
                        name = "web-pod-1",
                        namespace = "default",
                        status = PodStatus.RUNNING,
                        readyContainers = 1,
                        totalContainers = 1,
                    ),
                ),
            ),
        )

        viewModel.start(service, localPort = 3000, servicePort = 80)
        runCurrent()

        val state = viewModel.uiState.value
        assertFalse(state.isStarting)
        assertEquals(1, state.forwards.size)
        val forward = state.forwards.first()
        assertEquals("web-pod-1", forward.podName)
        assertEquals(3000, forward.localPort)
        assertEquals(80, forward.remotePort)
    }

    @Test
    fun `local ports held by forwards to other targets and clusters count as taken`() =
        runTest(testDispatcher) {
            runCurrent()
            sessions.start(
                clusterId = "another-cluster",
                forward = ServiceForward(
                    namespace = "other",
                    serviceName = "api",
                    localPort = 2080,
                    servicePort = 80,
                    target = ServiceForwardTarget(podName = "api-pod", podPort = 80),
                ),
            )
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(emptyList<Any>(), state.forwards)
            assertEquals(setOf(2080), state.takenLocalPorts)
        }

    @Test
    fun `a stopped forward stays listed for Undo but frees its local port`() =
        runTest(testDispatcher) {
            sessions.start(
                clusterId = "c-1",
                forward = ServiceForward(
                    namespace = "default",
                    serviceName = "web-svc",
                    localPort = 3000,
                    servicePort = 80,
                    target = ServiceForwardTarget(podName = "web-pod-1", podPort = 8080),
                ),
            )
            sessions.stop("pf-1")
            runCurrent()

            val state = viewModel.uiState.value
            assertTrue(state.forwards.single().isStopped)
            assertEquals(emptySet<Int>(), state.takenLocalPorts)
        }
}
