package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.clusters.ClearCachedDataUseCase
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.ClusterRepository
import dev.hridaya.kubenexus.domain.clusters.DeleteClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClustersUseCase
import dev.hridaya.kubenexus.domain.clusters.UpdateClusterNameUseCase
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.english
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
class ClustersViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val clusters = FakeClusterRepository(emptyList())
    private val resources = FakeResourceRepository()
    private val network = FakeNetworkMonitor()
    private lateinit var activeCluster: ActiveCluster
    private lateinit var viewModel: ClustersViewModel

    private val state get() = viewModel.uiState.value

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        activeCluster = activeClusterOf(testDispatcher, clusters, resources, network = network)
        viewModel = viewModelOf(clusters)
    }

    private fun viewModelOf(repository: ClusterRepository) = ClustersViewModel(
        activeCluster = activeCluster,
        getClusters = GetClustersUseCase(repository),
        getClusterInfo = GetClusterInfoUseCase(repository),
        updateClusterName = UpdateClusterNameUseCase(repository),
        deleteCluster = DeleteClusterUseCase(repository),
        clearCachedClusterData = ClearCachedDataUseCase(repository),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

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
    fun `clusters that cannot be read are not reported as none`() = runTest(testDispatcher) {
        val unreadable = object : ClusterRepository by clusters {
            override fun getClustersStream() = flow<List<Cluster>> { throw IOException("disk I/O error") }
        }
        viewModel = viewModelOf(unreadable)

        advanceUntilIdle()

        assertEquals(ClustersUiState(isLoading = false, hasLoadFailed = true), state)
    }

    @Test
    fun `clusters are reported loaded only once they have been read`() = runTest(testDispatcher) {
        assertFalse(viewModel.clustersLoaded.value)

        advanceUntilIdle()

        assertTrue(viewModel.clustersLoaded.value)
        assertEquals(ClustersUiState(isLoading = false), state)
    }

    @Test
    fun `the active cluster and its status follow the app's`() = runTest(testDispatcher) {
        useClusters(activeId = "a")
        advanceUntilIdle()
        assertEquals("a", state.activeCluster?.id)
        assertEquals(ClusterConnectionStatus.CONNECTED, state.connectionStatus)

        network.isOnline.value = false
        advanceUntilIdle()

        assertEquals(ClusterConnectionStatus.DISCONNECTED, state.connectionStatus)
    }

    @Test
    fun `a failed switch says why and leaves the current cluster connected`() =
        runTest(testDispatcher) {
            useClusters(activeId = "a")
            advanceUntilIdle()
            clusters.setActiveResult = Result.Error(AppError.Network("b is down"))

            viewModel.onAction(ClustersUiAction.Select("b"))
            advanceUntilIdle()

            assertEquals("a", state.activeCluster?.id)
            assertEquals(ClusterConnectionStatus.CONNECTED, state.connectionStatus)
            assertEquals("b is down", state.error?.rawErrorTrace)
        }

    @Test
    fun `cluster information loads into its sheet, which can be closed`() =
        runTest(testDispatcher) {
            val info = ClusterInfo(emptyList(), hasMetrics = true)
            clusters.infoResult = Result.Success(info)

            viewModel.onAction(ClustersUiAction.ShowInfo(FakeClusterRepository.DEFAULT_CLUSTER))
            assertTrue(state.info!!.isLoading)
            advanceUntilIdle()

            assertEquals(info, state.info!!.info)
            viewModel.onAction(ClustersUiAction.DismissInfo)
            assertNull(state.info)
        }

    @Test
    fun `cluster information that cannot be read says why`() = runTest(testDispatcher) {
        clusters.infoResult = Result.Error(AppError.Network("no route"))

        viewModel.onAction(ClustersUiAction.ShowInfo(FakeClusterRepository.DEFAULT_CLUSTER))
        advanceUntilIdle()

        assertEquals("no route", state.info!!.error)
    }

    @Test
    fun `the result of a connection test shows for a moment`() = runTest(testDispatcher) {
        useClusters(activeId = "a")
        advanceUntilIdle()

        viewModel.onAction(ClustersUiAction.Test("b"))
        assertEquals(ClusterTestStatus.TESTING, state.testStatuses["b"])
        runCurrent()
        assertEquals(ClusterTestStatus.HEALTHY, state.testStatuses["b"])
        advanceUntilIdle()

        assertNull(state.testStatuses["b"])
        assertEquals(ClusterConnectionStatus.CONNECTED, state.connectionStatus)
    }

    @Test
    fun `clearing cached data keeps clusters and confirms`() = runTest(testDispatcher) {
        useClusters(activeId = "a")
        advanceUntilIdle()
        val before = clusters.clustersFlow.value

        viewModel.onAction(ClustersUiAction.ClearCachedData)

        assertEquals("Cached cluster data cleared", viewModel.messages.first().english)
        assertTrue(clusters.wasCacheCleared)
        assertEquals(before, clusters.clustersFlow.value)
    }

    private fun usageOf(cpuUsed: Double, metrics: Boolean = true) =
        Result.Success(ClusterInfo(listOf(testNode(cpuUsed, 4.0)), hasMetrics = metrics))

    private fun shownUsage() = state.usage.map { it.percent }

    @Test
    fun `usage loads when the app opens and again on refresh`() = runTest(testDispatcher) {
        // Real refreshes take time, so the connection visibly goes through connecting.
        resources.onSync = {
            delay(100)
            Result.Success(Unit)
        }
        clusters.infoResult = usageOf(1.0)
        useClusters(activeId = "a")
        advanceUntilIdle()
        assertEquals(listOf("25%"), shownUsage())

        clusters.infoResult = usageOf(2.0)
        launch { activeCluster.refresh() }
        runCurrent()
        assertEquals(listOf("25%"), shownUsage())
        advanceUntilIdle()

        assertEquals(listOf("50%"), shownUsage())
    }

    @Test
    fun `usage is hidden while offline and returns with the network`() = runTest(testDispatcher) {
        clusters.infoResult = usageOf(1.0)
        useClusters(activeId = "a")
        advanceUntilIdle()

        network.isOnline.value = false
        advanceUntilIdle()
        assertEquals(emptyList<String>(), shownUsage())

        network.isOnline.value = true
        advanceUntilIdle()
        assertEquals(listOf("25%"), shownUsage())
    }

    @Test
    fun `usage of the previous cluster never shows on the next one`() = runTest(testDispatcher) {
        clusters.infoResult = usageOf(1.0)
        useClusters(activeId = "a")
        advanceUntilIdle()

        clusters.infoResult = Result.Error(AppError.Network("no route"))
        clusters.setActiveCluster("b")
        runCurrent()
        assertEquals("b", state.activeCluster?.id)
        assertEquals(emptyList<String>(), shownUsage())
        advanceUntilIdle()

        assertEquals(emptyList<String>(), shownUsage())
    }

    @Test
    fun `usage is hidden without a metrics server`() = runTest(testDispatcher) {
        clusters.infoResult = usageOf(1.0, metrics = false)
        useClusters(activeId = "a")
        advanceUntilIdle()

        assertEquals(emptyList<String>(), shownUsage())
    }
}
