package dev.hridaya.kubenexus.data.portforward

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.data.clusters.ResolvedCluster
import dev.hridaya.kubenexus.data.nativebridge.FakeKubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.PodTunnel
import dev.hridaya.kubenexus.data.nativebridge.PortForwardListener
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardKeepAlive
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.portforward.ServiceForward
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PortForwardSessionManagerTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var bridge: PortForwardBridge
    private lateinit var manager: PortForwardSessionManager

    @Before
    fun setUp() {
        bridge = PortForwardBridge()
        manager = PortForwardSessionManager(
            nativeBridge = bridge,
            externalScope = TestScope(testDispatcher),
            dispatcherProvider = testDispatcherProvider,
            keepAlive = object : PortForwardKeepAlive {
                override fun start() = Unit

                override fun dismiss() = Unit
            },
            undoWindow = { UNDO_MILLIS },
        )
    }

    @Test
    fun `start records a READY session, because the handle only arrives once listening`() =
        runTest(testDispatcher) {
            val result = manager.start(
                cluster = ResolvedCluster("cluster-a", "cluster-a", kubeconfig = "test-kubeconfig"),
                forward = ServiceForward(
                    namespace = "prod",
                    serviceName = "web-svc",
                    localPort = 3000,
                    servicePort = 80,
                    target = ServiceForwardTarget(podName = "web-pod", podPort = 8080),
                ),
            )

            assertEquals(Result.Success("pf-1"), result)
            assertEquals(
                ActivePortForwardSession(
                    handleId = "pf-1",
                    clusterId = "cluster-a",
                    namespace = "prod",
                    serviceName = "web-svc",
                    podName = "web-pod",
                    localPort = 3000,
                    remotePort = 80,
                    podPort = 8080,
                    status = PortForwardSessionStatus.READY,
                ),
                manager.sessions.value.single(),
            )
            assertEquals(listOf("web-pod 3000:8080"), bridge.started)
        }

    // Go reports readiness before StartPortForward returns the handle, and a tunnel that
    // closes at once can report its error before the session is recorded. Neither may be lost.
    @Test
    fun `events that arrive before the session is recorded are applied to it`() =
        runTest(testDispatcher) {
            bridge.onStart = { listener ->
                listener.onPortForwardReady("pf-1", 8080)
                listener.onPortForwardError("pf-1", "pod is not running")
                listener.onPortForwardStopped("pf-1", "pod is not running")
            }

            forward("nginx", 8080)

            val session = manager.sessions.value.single()
            assertEquals(PortForwardSessionStatus.STOPPED, session.status)
            assertEquals("pod is not running", session.message)
            advanceUntilIdle()
            assertFalse(manager.isForwarding.value)
        }

    @Test
    fun `events for a handle no start recorded are not kept`() = runTest(testDispatcher) {
        bridge.onStart = { listener -> listener.onPortForwardStopped("pf-2", "gone") }
        forward("nginx", 8080)

        bridge.onStart = {}
        bridge.nextHandleId = "pf-2"
        forward("nginx", 8081)

        val second = manager.sessions.value.single { it.handleId == "pf-2" }
        assertEquals(PortForwardSessionStatus.READY, second.status)
    }

    @Test
    fun `the foreground service is needed while a forward is still dialing`() =
        runTest(testDispatcher) {
            var wasNeededWhileDialing = false
            bridge.onStart = {
                testDispatcher.scheduler.advanceUntilIdle()
                wasNeededWhileDialing = manager.isForwarding.value
            }

            forward("nginx", 8080)

            assertTrue(wasNeededWhileDialing)
            advanceUntilIdle()
            assertTrue(manager.isForwarding.value)

            manager.stop("pf-1")
            advanceUntilIdle()
            assertFalse(manager.isForwarding.value)
        }

    @Test
    fun `a failed start leaves nothing active`() = runTest(testDispatcher) {
        bridge.nextResult = Result.Error(AppError.Network("dial failed"))

        val result = forward("nginx", 8080)

        assertTrue(result is Result.Error)
        assertTrue(manager.sessions.value.isEmpty())
        advanceUntilIdle()
        assertFalse(manager.isForwarding.value)
    }

    @Test
    fun `stopAll marks every active session stopped immediately`() = runTest(testDispatcher) {
        forward("nginx", 8080)
        bridge.nextHandleId = "pf-2"
        forward("redis", 6379)

        manager.stopAll()

        assertTrue(manager.sessions.value.all { it.status == PortForwardSessionStatus.STOPPED })
        advanceUntilIdle()
        assertEquals(listOf("pf-1", "pf-2"), bridge.stopped.sorted())
    }

    @Test
    fun `stop updates session status to STOPPED`() = runTest(testDispatcher) {
        forward("nginx", 8080)

        val stopResult = manager.stop("pf-1")
        assertTrue(stopResult is Result.Success)
        assertEquals(PortForwardSessionStatus.STOPPED, manager.sessions.value.first().status)
    }

    @Test
    fun `a stopped session is forgotten once the undo window has passed`() =
        runTest(testDispatcher) {
            forward("nginx", 8080)
            manager.stop("pf-1")

            advanceTimeBy(UNDO_MILLIS)
            assertTrue(manager.sessions.value.single().isStopped)
            runCurrent()
            assertTrue(manager.sessions.value.isEmpty())
        }

    @Test
    fun `sessions that were not stopped by the user keep their reason and stay`() =
        runTest(testDispatcher) {
            forward("nginx", 8080)
            bridge.listener.onPortForwardError("pf-1", "pod not found")
            bridge.listener.onPortForwardStopped("pf-1", "pod not found")
            bridge.nextHandleId = "pf-2"
            forward("redis", 6379)
            manager.stopAll("time limit")
            advanceUntilIdle()

            assertEquals(
                listOf("pod not found", "time limit"),
                manager.sessions.value.map { it.message },
            )

            manager.dismiss("pf-1")
            assertEquals("pf-2", manager.sessions.value.single().handleId)
        }

    @Test
    fun `stopping a reconnecting session clears its error, and late errors do not revive it`() =
        runTest(testDispatcher) {
            forward("nginx", 8080)
            bridge.listener.onPortForwardError("pf-1", "lost; reconnecting")
            manager.stop("pf-1")
            bridge.listener.onPortForwardError("pf-1", "connection aborted")

            val session = manager.sessions.value.single()
            assertTrue(session.isStopped)
            assertNull(session.message)
        }

    // Go reports the stop from inside StopPortForward, before it returns.
    @Test
    fun `a user stop never shows as a failure while the tunnel is torn down`() =
        runTest(testDispatcher) {
            forward("nginx", 8080)
            var duringTeardown: ActivePortForwardSession? = null
            bridge.onStop = {
                bridge.listener.onPortForwardStopped(it, "stopped")
                duringTeardown = manager.sessions.value.single()
            }
            manager.stop("pf-1")

            assertEquals(PortForwardSessionStatus.STOPPED, duringTeardown?.status)
            assertNull(duringTeardown?.message)
        }

    @Test
    fun `restart reopens a service forward on the same local and pod port`() =
        runTest(testDispatcher) {
            manager.start(
                cluster = ResolvedCluster("cluster-a", "cluster-a", kubeconfig = "cfg"),
                forward = ServiceForward(
                    namespace = "prod",
                    serviceName = "web-svc",
                    localPort = 3000,
                    servicePort = 80,
                    target = ServiceForwardTarget(podName = "web-pod", podPort = 8080),
                ),
            )
            val original = manager.sessions.value.single()
            manager.stop("pf-1")
            bridge.nextHandleId = "pf-2"
            manager.restart("pf-1", "cfg")
            advanceUntilIdle()

            assertEquals(listOf("web-pod 3000:8080", "web-pod 3000:8080"), bridge.started)
            assertEquals(original.copy(handleId = "pf-2"), manager.sessions.value.single())
            assertTrue(manager.isForwarding.value)
        }

    @Test
    fun `a failed restart stays listed with its error and holds nothing open`() =
        runTest(testDispatcher) {
            forward("nginx", 8080)
            manager.stop("pf-1")
            bridge.nextResult = Result.Error(AppError.Network("port in use"))
            manager.restart("pf-1", "cfg")
            advanceUntilIdle()

            val session = manager.sessions.value.single()
            assertTrue(session.isStopped)
            assertEquals("port in use", session.message)
            assertFalse(manager.isForwarding.value)

            manager.restart("pf-1", null)
            assertTrue(manager.sessions.value.single().isStopped)
        }

    @Test
    fun `a stop while restarting closes the tunnel the restart opens`() = runTest(testDispatcher) {
        forward("nginx", 8080)
        manager.stop("pf-1")
        bridge.nextHandleId = "pf-2"
        bridge.onStart = { manager.stopAll() }
        manager.restart("pf-1", "cfg")

        assertTrue("pf-2" in bridge.stopped)
        assertTrue(manager.sessions.value.single().isStopped)
    }

    @Test
    fun `a new forward takes the place of a stopped one on its local port`() =
        runTest(testDispatcher) {
            forward("nginx", 8080)
            manager.stop("pf-1")
            bridge.nextHandleId = "pf-2"
            forward("redis", 8080)
            advanceUntilIdle()

            assertEquals("redis", manager.sessions.value.single().serviceName)
        }

    /** Opens a forward to [service], through a pod of the same name. */
    private suspend fun forward(service: String, localPort: Int): Result<String> = manager.start(
        cluster = ResolvedCluster("cluster-a", "cluster-a", kubeconfig = "cfg"),
        forward = ServiceForward(
            namespace = "default",
            serviceName = service,
            localPort = localPort,
            servicePort = 80,
            target = ServiceForwardTarget(podName = service, podPort = 80),
        ),
    )

    private class PortForwardBridge : FakeKubeNexusNativeBridge() {
        var nextHandleId = "pf-1"
        var nextResult: Result<String>? = null
        var onStart: (PortForwardListener) -> Unit = {}
        var onStop: (handleId: String) -> Unit = {}
        val started = mutableListOf<String>()
        val stopped = mutableListOf<String>()
        lateinit var listener: PortForwardListener

        override fun startPortForward(
            rawKubeconfig: String,
            tunnel: PodTunnel,
            listener: PortForwardListener,
        ): Result<String> {
            this.listener = listener
            started += "${tunnel.podName} ${tunnel.localPort}:${tunnel.podPort}"
            onStart(listener)
            return nextResult ?: Result.Success(nextHandleId)
        }

        override fun stopPortForward(handleId: String): Result<Unit> {
            stopped += handleId
            onStop(handleId)
            return Result.Success(Unit)
        }
    }

    private companion object {
        const val UNDO_MILLIS = 10_000L
    }
}
