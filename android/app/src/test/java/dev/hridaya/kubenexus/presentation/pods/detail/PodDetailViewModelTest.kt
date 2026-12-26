package dev.hridaya.kubenexus.presentation.pods.detail

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.ClusterHealth
import dev.hridaya.kubenexus.domain.pods.GetPodMetricsUseCase
import dev.hridaya.kubenexus.domain.pods.StartExecSessionUseCase
import dev.hridaya.kubenexus.domain.resources.ContainerDetail
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.PodConditionDetail
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.domain.resources.PodEventDetail
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.logs.LogsUiAction
import dev.hridaya.kubenexus.presentation.testing.EnglishContext
import dev.hridaya.kubenexus.presentation.testing.FakePodRepository
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import dev.hridaya.kubenexus.presentation.testing.english
import dev.hridaya.kubenexus.presentation.testing.logReadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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

/**
 * Why not [kotlinx.coroutines.test.advanceUntilIdle]: open-ended work such as a
 * followed log stream (and metrics polling, once the screen starts it) never
 * finishes, so idle-based waiting would hang.
 *
 * Every test therefore:
 *  1. advances virtual time in fixed slices ([idleNow]) - bounded, deterministic;
 *  2. cancels viewModelScope in a finally INSIDE the test body, so runTest's own
 *     end-of-test quiescence check finds an empty scheduler instead of waiting
 *     on the immortal poller.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PodDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeClusterRepository: FakeClusterRepository
    private lateinit var fakePodRepository: FakePodRepository
    private val resources = FakeResourceRepository()
    private val network = FakeNetworkMonitor()
    private lateinit var viewModel: PodDetailViewModel

    private fun fetchedContainers() = fakePodRepository.fetches.map { it.container.container }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeClusterRepository = FakeClusterRepository()
        fakePodRepository = FakePodRepository()
        resources.givenDescribe(
            ResourceKinds.Pods,
            Result.Success(podDetails("test-pod-1", "default")),
        )
        val activeCluster =
            activeClusterOf(testDispatcher, fakeClusterRepository, network = network)
        viewModel = PodDetailViewModel(
            podName = "test-pod-1",
            namespace = "default",
            activeCluster = activeCluster,
            detailLoaders = detailLoadersOf(testDispatcher, resources, activeCluster, network),
            getPodMetrics = GetPodMetricsUseCase(fakePodRepository),
            startExecSession = StartExecSessionUseCase(fakePodRepository),
            deleteResource = DeleteResourceUseCase(resources),
            logReaders = logReadersOf(testDispatcher, activeCluster, fakePodRepository, network = network),
            networkMonitor = network,
            dispatcherProvider = testDispatcherProvider,
            context = EnglishContext,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vmTest(block: suspend TestScope.() -> Unit) = runTest(testDispatcher) {
        try {
            block()
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    /**
     * Runs everything scheduled at the current virtual time, then moves time
     * forward in 1s slices (30 steps = 30s virtual). Longest real wait in the
     * ViewModel is the 500ms shell-attach delay, so this always settles the
     * pending work while guaranteeing termination despite the metrics poller.
     */
    private fun TestScope.idleNow(steps: Int = 30) {
        repeat(steps) {
            runCurrent()
            advanceTimeBy(1_000)
        }
    }

    @Test
    fun `the first container of the pod is selected`() =
        vmTest {
            idleNow()

            val state = viewModel.uiState.value
            assertEquals("test-pod-1", state.podDetails?.name)
            assertEquals("container-app", state.selectedContainer)
            assertTrue(state.isConnected)
        }

    @Test
    fun `opening the logs tab reads the selected container`() = vmTest {
        idleNow()
        assertEquals("nobody asked for logs yet", emptyList<String?>(), fetchedContainers())

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()

        assertEquals(PodDetailTab.LOGS, viewModel.uiState.value.selectedTab)
        assertEquals(listOf("container-app one", "container-app two"), viewModel.logs.state.value.lines)
    }

    // "View logs" in the list opens this screen on the Logs tab, before anything is loaded.
    // Without a name the server refuses pods with several containers.
    @Test
    fun `logs opened before the pod is described wait for its container`() = vmTest {
        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()

        assertEquals(listOf("container-app"), fetchedContainers())
    }

    @Test
    fun `logs of a pod that cannot be described are still asked for`() {
        resources.givenDescribe(ResourceKinds.Pods, Result.Error(AppError.Forbidden("no pods for you")))
        vmTest {
            viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
            idleNow()

            assertEquals(listOf<String?>(null), fetchedContainers())
        }
    }

    @Test
    fun `switching tab to TERMINAL updates selected tab`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.TERMINAL))
        idleNow()

        assertEquals(PodDetailTab.TERMINAL, viewModel.uiState.value.selectedTab)
    }

    @Test
    fun `interactive terminal attaches the first available shell and stops`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()
        assertTrue(viewModel.uiState.value.isTerminalActive)
        assertEquals("bash", viewModel.uiState.value.activeShellCommand)
        assertEquals(listOf("/bin/bash"), fakePodRepository.execCommands)

        viewModel.onAction(PodDetailUiAction.StopInteractiveTerminal)
        idleNow()
        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertEquals("Terminal disconnected", viewModel.uiState.value.terminalNotice?.english)
        assertTrue(fakePodRepository.sessions.single().isClosed)
    }

    // With direct exec, a missing shell is reported by the container runtime.
    @Test
    fun `a missing shell falls back to the next one and closes the failed session`() = vmTest {
        idleNow()
        fakePodRepository.missingShells += listOf("/bin/bash", "/bin/sh")

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()

        val state = viewModel.uiState.value
        assertTrue(state.isTerminalActive)
        assertEquals("sh", state.activeShellCommand)
        assertEquals(listOf("/bin/bash", "/bin/sh", "/busybox/sh"), fakePodRepository.execCommands)
        assertTrue(fakePodRepository.sessions.dropLast(1).all { it.isClosed })
        assertFalse(fakePodRepository.sessions.last().isClosed)
    }

    // On a slow connection the report comes long after the terminal was opened.
    @Test
    fun `a shell reported missing late still falls back to the next one`() = vmTest {
        idleNow()
        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()

        fakePodRepository.sessions.single().reportMissing()
        idleNow()

        assertTrue(viewModel.uiState.value.isTerminalActive)
        assertEquals("sh", viewModel.uiState.value.activeShellCommand)
        assertEquals(listOf("/bin/bash", "/bin/sh"), fakePodRepository.execCommands)
        assertTrue(fakePodRepository.sessions.first().isClosed)
        assertFalse(fakePodRepository.sessions.last().isClosed)
    }

    @Test
    fun `a shell refused at once says why`() = vmTest {
        idleNow()
        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        runCurrent() // the session is open, the attach probe is still waiting

        fakePodRepository.sessions.single().refuse("pods/exec is forbidden")
        idleNow()

        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertEquals("Shell error: pods/exec is forbidden", viewModel.uiState.value.terminalNotice?.english)
        assertEquals(listOf("/bin/bash"), fakePodRepository.execCommands)
    }

    @Test
    fun `no available shell ends the attempt with a notice`() = vmTest {
        idleNow()
        fakePodRepository.missingShells += listOf("/bin/bash", "/bin/sh", "/busybox/sh")

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isTerminalActive)
        assertTrue(state.terminalNotice?.english.orEmpty().startsWith("No shell found"))
        assertTrue(fakePodRepository.sessions.all { it.isClosed })
    }

    @Test
    fun `stopping while the shell is still attaching closes it and never attaches`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        runCurrent() // the session is open, the attach probe is still waiting
        viewModel.onAction(PodDetailUiAction.StopInteractiveTerminal)
        idleNow()

        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertTrue(fakePodRepository.sessions.single().isClosed)
    }

    @Test
    fun `a shell that exits by itself marks the terminal inactive`() = vmTest {
        idleNow()
        viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
        idleNow()
        assertTrue(viewModel.uiState.value.isTerminalActive)

        fakePodRepository.sessions.single().remoteExit()
        idleNow()

        assertFalse(viewModel.uiState.value.isTerminalActive)
        assertEquals("Session closed", viewModel.uiState.value.terminalNotice?.english)
    }

    // "View logs" on a container card selects it while the Describe tab is still open.
    @Test
    fun `opening the logs tab refetches when the logs belong to another container`() = vmTest {
        idleNow()
        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.DESCRIBE))
        viewModel.onAction(PodDetailUiAction.SelectContainer("sidecar"))
        idleNow()
        assertEquals("only an open tab is read", listOf("container-app"), fetchedContainers())

        viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
        idleNow()
        assertEquals(listOf("container-app", "sidecar"), fetchedContainers())
    }

    @Test
    fun `a live stream moves on to a newly selected container`() = vmTest {
        idleNow()
        viewModel.logs.onAction(LogsUiAction.ToggleStream)
        idleNow()

        viewModel.onAction(PodDetailUiAction.SelectContainer("sidecar"))
        idleNow()

        assertEquals(listOf("sidecar live"), viewModel.logs.state.value.lines)
        assertEquals(1, fakePodRepository.openStreams)
    }

    @Test
    fun `network offline updates isOnline and isContainerAttachable and closes active terminal`() =
        vmTest {
            idleNow()
            assertTrue(viewModel.uiState.value.isOnline)
            assertTrue(viewModel.uiState.value.isContainerAttachable)

            viewModel.onAction(PodDetailUiAction.StartInteractiveTerminal())
            idleNow()
            assertTrue(viewModel.uiState.value.isTerminalActive)

            network.isOnline.value = false
            idleNow()

            val state = viewModel.uiState.value
            assertFalse(state.isOnline)
            assertFalse(state.isContainerAttachable)
            assertFalse(state.isTerminalActive)
            assertTrue(state.terminalNotice?.english.orEmpty().contains("Network disconnected"))
        }

    @Test
    fun `unhealthy cluster health check disables container attachability`() = vmTest {
        fakeClusterRepository.healthResult = Result.Success(
            ClusterHealth(
                isLive = false,
                isReady = false,
                serverVersion = "",
                statusMessage = "Not Ready",
            ),
        )
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isConnected)
        assertFalse(state.isContainerAttachable)
    }

    @Test
    fun `confirming delete pod succeeds and emits navigation effect`() = vmTest {
        idleNow()

        viewModel.onAction(PodDetailUiAction.ShowDeleteDialog(true))
        assertTrue(viewModel.uiState.value.showsDeleteConfirmDialog)

        viewModel.onAction(PodDetailUiAction.ConfirmDeletePod)
        idleNow()

        val state = viewModel.uiState.value
        assertFalse(state.isDeletingPod)
        assertFalse(state.showsDeleteConfirmDialog)
        assertEquals(
            listOf(
                PodDetailUiEffect.ShowMessage(uiText(R.string.pods_pod_deleted, "test-pod-1")),
                PodDetailUiEffect.NavigateBack,
            ),
            viewModel.effects.take(2).toList(),
        )
    }
}

private fun podDetails(podName: String, namespace: String) = PodDetails(
    name = podName,
    namespace = namespace,
    status = PodStatus.RUNNING,
    node = "k8s-node-1",
    ip = "10.244.0.15",
    containers = listOf(
        ContainerDetail(
            name = "container-app",
            image = "kubenexus/api:v1",
            isReady = true,
            restartCount = 0,
        ),
    ),
    conditions = listOf(
        PodConditionDetail(type = "Ready", status = "True"),
    ),
    events = listOf(
        PodEventDetail(
            type = "Normal",
            reason = "Started",
            message = "Started container",
            age = "5m",
        ),
    ),
)
