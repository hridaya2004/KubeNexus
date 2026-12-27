package dev.hridaya.kubenexus.presentation.home

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObserveLastSyncedUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.testing.FakeNamespaceFilterRepository
import dev.hridaya.kubenexus.presentation.testing.customResourceCatalogOf
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val clusters = FakeClusterRepository(emptyList())
    private val resources = FakeResourceRepository()
    private val namespaceFilter = FakeNamespaceFilterRepository()
    private val network = FakeNetworkMonitor()
    private val activeCluster = activeClusterOf(testDispatcher, clusters, resources, network = network)
    private lateinit var viewModel: HomeViewModel

    private val state get() = viewModel.uiState.value

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        resources.lastSynced.value = LONG_AGO
        resources.onSync = {
            resources.lastSynced.value = JUST_NOW
            resources.syncResult
        }
        viewModel = HomeViewModel(
            activeCluster = activeCluster,
            observeLastSynced = ObserveLastSyncedUseCase(resources),
            observeLiveIssue = ObserveLiveIssueUseCase(resources),
            observeResources = ObserveResourcesUseCase(resources),
            observeNamespaceFilter = ObserveNamespaceFilterUseCase(namespaceFilter),
            customResourceCatalog = customResourceCatalogOf(testDispatcher),
            dispatcherProvider = TestDispatcherProvider(testDispatcher),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun useClusters(activeId: String) {
        clusters.clustersFlow.value = listOf("a", "b").map {
            Cluster(
                id = it,
                name = it,
                serverUrl = "https://$it:6443",
                contextName = it,
                isActive = it == activeId,
            )
        }
    }

    @Test
    fun `OpenFabMenu and DismissFabMenu update state`() {
        viewModel.onAction(HomeUiAction.OpenFabMenu)
        assertTrue(state.showsFabMenu)

        viewModel.onAction(HomeUiAction.DismissFabMenu)
        assertFalse(state.showsFabMenu)
    }

    @Test
    fun `a cluster read before shows when that was and is not read again`() =
        runTest(testDispatcher) {
            useClusters(activeId = "a")
            advanceUntilIdle()

            assertEquals(LONG_AGO, state.lastRefreshedAt)
            assertTrue(resources.syncCalls.isEmpty())
        }

    @Test
    fun `a cluster is read the first time it becomes active, in every namespace`() =
        runTest(testDispatcher) {
            useClusters(activeId = "a")
            advanceUntilIdle()

            resources.lastSynced.value = null
            clusters.setActiveCluster("b")
            advanceUntilIdle()

            val call = resources.syncCalls.single()
            assertEquals("b", call.clusterId)
            assertEquals(ResourceKinds.Pods, call.kind)
            assertEquals(NamespaceScope.All, call.scope)
            assertEquals(JUST_NOW, state.lastRefreshedAt)
        }

    @Test
    fun `a refresh reads the cluster again and updates the time`() = runTest(testDispatcher) {
        useClusters(activeId = "a")
        advanceUntilIdle()

        viewModel.onAction(HomeUiAction.RefreshWorkloads)
        advanceUntilIdle()

        assertFalse(state.isRefreshing)
        assertEquals(JUST_NOW, state.lastRefreshedAt)
    }

    @Test
    fun `only unwell pods of the chosen namespaces are listed, worst first`() = runTest(testDispatcher) {
        fun pod(name: String, status: PodStatus, namespace: String = "shop") = Pod(
            id = name,
            name = name,
            namespace = namespace,
            status = status,
            readyContainers = 1,
            totalContainers = 1,
        )
        resources.givenCached(
            ResourceKinds.Pods,
            listOf(
                pod("web", PodStatus.RUNNING),
                pod("queue", PodStatus.PENDING),
                pod("import", PodStatus.COMPLETED),
                pod("payments", PodStatus.FAILED),
                pod("proxy", PodStatus.FAILED, namespace = "kube-system"),
            ),
        )
        namespaceFilter.select("a", setOf("shop"))
        useClusters(activeId = "a")
        advanceUntilIdle()
        assertEquals(0, resources.observerCount(ResourceKinds.Pods))

        val screen = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf("payments", "queue"), state.troubledPods.map { it.name })
        screen.cancel()
    }

    @Test
    fun `a cluster that goes down while shown is noticed, and so is its return`() = runTest(testDispatcher) {
        val healthy = clusters.healthResult
        clusters.healthDelayMs = 100L
        useClusters(activeId = "a")
        val screen = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(ClusterConnectionStatus.CONNECTED, activeCluster.state.value.status)
        assertEquals(1, clusters.healthChecks)

        clusters.healthResult = Result.Error(AppError.Network("no route"))
        resources.liveIssue.value = "refused"
        advanceUntilIdle()
        resources.liveIssue.value = "timeout"
        advanceUntilIdle()
        assertEquals(ClusterConnectionStatus.DISCONNECTED, activeCluster.state.value.status)
        assertEquals(2, clusters.healthChecks)

        clusters.healthResult = healthy
        resources.liveIssue.value = null
        advanceUntilIdle()
        assertEquals(ClusterConnectionStatus.CONNECTED, activeCluster.state.value.status)
        screen.cancel()
    }

    @Test
    fun `the network coming back does not read the cluster again`() = runTest(testDispatcher) {
        useClusters(activeId = "a")
        advanceUntilIdle()

        network.isOnline.value = false
        advanceUntilIdle()
        network.isOnline.value = true
        advanceUntilIdle()

        assertTrue(resources.syncCalls.isEmpty())
    }

    @Test
    fun `only a refresh the user asked for shows the refresh indicator`() =
        runTest(testDispatcher) {
            resources.lastSynced.value = null
            resources.onSync = {
                delay(100)
                Result.Success(Unit)
            }
            useClusters(activeId = "a")
            runCurrent()

            assertTrue(resources.syncCalls.isNotEmpty())
            assertFalse(state.isRefreshing)
            advanceUntilIdle()

            viewModel.onAction(HomeUiAction.RefreshWorkloads)
            runCurrent()
            assertTrue(state.isRefreshing)
            advanceUntilIdle()
            assertFalse(state.isRefreshing)
        }

    // Switch from an unreachable cluster to a healthy one: the old cluster's slow failure must
    // not raise a message about the new one.
    @Test
    fun `a slow refresh of the previous cluster says nothing`() = runTest(testDispatcher) {
        val messages = mutableListOf<UiText>()
        val job = launch { viewModel.messages.collect { messages += it } }
        resources.onSync = {
            delay(10_000L)
            Result.Error(AppError.Network("timeout"))
        }
        useClusters(activeId = "a")
        runCurrent()
        viewModel.onAction(HomeUiAction.RefreshWorkloads)
        runCurrent()

        clusters.setActiveCluster("b")
        advanceUntilIdle()

        assertEquals(emptyList<UiText>(), messages)
        job.cancel()
    }

    @Test
    fun `a refused refresh shows the server's reason`() = runTest(testDispatcher) {
        val reason = "pods is forbidden: User \"dev\" cannot list resource \"pods\""
        resources.onSync = { Result.Error(AppError.Forbidden(reason)) }
        useClusters(activeId = "a")
        advanceUntilIdle()

        viewModel.onAction(HomeUiAction.RefreshWorkloads)

        assertEquals(reason, viewModel.messages.first().english)
    }

    @Test
    fun `a refresh and its time do not carry over to the next cluster`() = runTest(testDispatcher) {
        useClusters(activeId = "a")
        advanceUntilIdle()
        assertEquals(LONG_AGO, state.lastRefreshedAt)
        resources.onSync = {
            delay(10_000L)
            Result.Success(Unit)
        }
        viewModel.onAction(HomeUiAction.RefreshWorkloads)
        runCurrent()
        assertTrue(state.isRefreshing)

        resources.lastSynced.value = null
        clusters.setActiveCluster("b")
        runCurrent()

        assertFalse(state.isRefreshing)
        assertNull(state.lastRefreshedAt)
    }

    private companion object {
        const val LONG_AGO = 1_700_000_000_000L
        const val JUST_NOW = LONG_AGO + 86_400_000L
    }
}
