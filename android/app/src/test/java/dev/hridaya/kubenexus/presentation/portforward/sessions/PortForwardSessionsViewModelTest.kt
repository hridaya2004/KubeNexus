package dev.hridaya.kubenexus.presentation.portforward.sessions

import dev.hridaya.kubenexus.domain.portforward.DismissPortForwardUseCase
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.RestartPortForwardUseCase
import dev.hridaya.kubenexus.domain.portforward.ServiceForward
import dev.hridaya.kubenexus.domain.portforward.ServiceForwardTarget
import dev.hridaya.kubenexus.domain.portforward.StopPortForwardUseCase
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PortForwardSessionsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val sessions = FakePortForwardSessionRepository()
    private lateinit var viewModel: PortForwardSessionsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = PortForwardSessionsViewModel(
            observeSessions = ObservePortForwardSessionsUseCase(sessions),
            stopPortForward = StopPortForwardUseCase(sessions),
            restartPortForward = RestartPortForwardUseCase(sessions),
            dismissPortForward = DismissPortForwardUseCase(sessions),
            externalScope = TestScope(testDispatcher),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `observes sessions and updates active count`() =
        runTest(testDispatcher) {
            forward("svc-1", 8080)
            forward("svc-2", 9090)
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals(2, state.activeCount)
            assertEquals(2, state.sessions.size)
            assertTrue(state.canStopAll)
        }

    @Test
    fun `the last tunnel stays reachable until its stop can no longer be undone`() =
        runTest(testDispatcher) {
            forward("svc-1", 8080)
            viewModel.onAction(PortForwardSessionsUiAction.Stop("pf-1"))
            runCurrent()
            assertEquals(0, viewModel.uiState.value.badgeCount)

            viewModel.onAction(PortForwardSessionsUiAction.Restart("pf-1"))
            runCurrent()
            assertEquals(1, viewModel.uiState.value.badgeCount)

            viewModel.onAction(PortForwardSessionsUiAction.Stop("pf-1"))
            sessions.dismiss("pf-1")
            runCurrent()
            assertNull(viewModel.uiState.value.badgeCount)
        }

    @Test
    fun `dismiss removes a stopped row at once`() = runTest(testDispatcher) {
        forward("svc-1", 8080)
        sessions.stop("pf-1")
        viewModel.onAction(PortForwardSessionsUiAction.Dismiss("pf-1"))
        runCurrent()

        assertTrue(viewModel.uiState.value.sessions.isEmpty())
    }

    private suspend fun forward(serviceName: String, localPort: Int) = sessions.start(
        clusterId = "cluster-a",
        forward = ServiceForward(
            namespace = "default",
            serviceName = serviceName,
            localPort = localPort,
            servicePort = 80,
            target = ServiceForwardTarget(podName = "pod-1", podPort = 8080),
        ),
    )
}
