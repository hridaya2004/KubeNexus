package dev.hridaya.kubenexus.domain.clusters

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import java.io.IOException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActiveClusterTest {

    private val dispatcher = StandardTestDispatcher()
    private val clusters = FakeClusterRepository(emptyList())
    private val resources = FakeResourceRepository()
    private val network = FakeNetworkMonitor()
    private val active = activeClusterOf(dispatcher, clusters, resources, network = network)

    private val down = Result.Error(AppError.Network("timeout"))

    private fun save(activeId: String?) {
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

    private fun assertStatus(expected: ClusterConnectionStatus) =
        assertEquals(expected, active.state.value.status)

    @Test
    fun `without an active cluster it is offline`() = runTest(dispatcher) {
        assertNull(active.id())
        assertStatus(ClusterConnectionStatus.OFFLINE)
    }

    @Test
    fun `the id waits for the saved clusters`() = runTest(dispatcher) {
        save(activeId = "a")
        val starting = activeClusterOf(dispatcher, clusters)

        assertFalse(starting.state.value.isLoaded)
        assertEquals("a", starting.id())
    }

    @Test
    fun `a cluster is connecting until it answers`() = runTest(dispatcher) {
        clusters.healthDelayMs = 100L
        save(activeId = "a")
        runCurrent()

        assertEquals("a", active.id())
        assertStatus(ClusterConnectionStatus.CONNECTING)
        advanceUntilIdle()
        assertStatus(ClusterConnectionStatus.CONNECTED)
    }

    @Test
    fun `a cluster that is not ready is disconnected`() = runTest(dispatcher) {
        clusters.healthResult = Result.Success(ClusterHealth(isLive = true, isReady = false))
        save(activeId = "a")
        advanceUntilIdle()

        assertStatus(ClusterConnectionStatus.DISCONNECTED)
    }

    @Test
    fun `losing the network disconnects and its return checks again`() = runTest(dispatcher) {
        save(activeId = "a")
        advanceUntilIdle()

        network.isOnline.value = false
        advanceUntilIdle()
        assertStatus(ClusterConnectionStatus.DISCONNECTED)

        network.isOnline.value = true
        advanceUntilIdle()
        assertStatus(ClusterConnectionStatus.CONNECTED)
        assertTrue(resources.syncCalls.isEmpty())
    }

    @Test
    fun `switching shows the new cluster before it answers, even if it never does`() =
        runTest(dispatcher) {
            save(activeId = "a")
            advanceUntilIdle()
            clusters.healthDelayMs = 30_000L
            clusters.healthResult = down

            active.switchTo("b")
            runCurrent()
            assertEquals("b", active.id())
            assertStatus(ClusterConnectionStatus.CONNECTING)

            advanceUntilIdle()
            assertEquals("b", active.id())
            assertStatus(ClusterConnectionStatus.DISCONNECTED)
        }

    @Test
    fun `a failed switch leaves the current cluster active and connected`() = runTest(dispatcher) {
        save(activeId = "a")
        advanceUntilIdle()
        clusters.setActiveResult = down

        assertEquals(down, active.switchTo("b"))
        advanceUntilIdle()

        assertEquals("a", active.id())
        assertStatus(ClusterConnectionStatus.CONNECTED)
    }

    @Test
    fun `a failed first switch leaves no cluster connected`() = runTest(dispatcher) {
        save(activeId = null)
        advanceUntilIdle()
        clusters.setActiveResult = down

        active.switchTo("b")
        advanceUntilIdle()

        assertStatus(ClusterConnectionStatus.OFFLINE)
    }

    @Test
    fun `switching to the cluster that is already active ends connected`() = runTest(dispatcher) {
        save(activeId = "a")
        advanceUntilIdle()

        active.switchTo("a")
        advanceUntilIdle()

        assertStatus(ClusterConnectionStatus.CONNECTED)
    }

    @Test
    fun `a health check that times out after a refresh does not disconnect the cluster`() =
        runTest(dispatcher) {
            clusters.healthDelayMs = 30_000L
            clusters.healthResult = down
            save(activeId = "a")
            runCurrent()

            active.refresh()
            advanceUntilIdle()

            assertStatus(ClusterConnectionStatus.CONNECTED)
        }

    // Switch from an unreachable cluster to a healthy one: the old cluster's slow failure must
    // not mark the new one disconnected.
    @Test
    fun `a slow refresh of the previous cluster says nothing about the new one`() =
        runTest(dispatcher) {
            resources.onSync = {
                delay(10_000L)
                down
            }
            save(activeId = "a")
            runCurrent()
            val refresh = async { active.refresh() }
            runCurrent()

            active.switchTo("b")
            advanceUntilIdle()

            assertEquals(down, refresh.await())
            assertEquals("b", active.id())
            assertStatus(ClusterConnectionStatus.CONNECTED)
        }

    @Test
    fun `a cluster that refuses a request is still connected`() = runTest(dispatcher) {
        resources.syncResult = Result.Error(AppError.Forbidden("pods is forbidden"))
        save(activeId = "a")
        advanceUntilIdle()

        active.refresh()

        assertStatus(ClusterConnectionStatus.CONNECTED)
    }

    @Test
    fun `a test decides the status of the active cluster only`() = runTest(dispatcher) {
        save(activeId = "a")
        advanceUntilIdle()
        clusters.testResult = down

        active.test("b")
        assertStatus(ClusterConnectionStatus.CONNECTED)

        active.test("a")
        assertStatus(ClusterConnectionStatus.DISCONNECTED)
    }

    @Test
    fun `asking again finds a cluster that is back`() = runTest(dispatcher) {
        clusters.healthResult = down
        save(activeId = "a")
        advanceUntilIdle()
        clusters.healthResult = Result.Success(ClusterHealth(isLive = true, isReady = true))
        clusters.healthDelayMs = 100L

        active.recheck()
        runCurrent()
        assertStatus(ClusterConnectionStatus.DISCONNECTED)
        advanceUntilIdle()
        assertStatus(ClusterConnectionStatus.CONNECTED)
    }

    @Test
    fun `a refresh finishes after the screen that asked for it closed`() = runTest(dispatcher) {
        resources.onSync = {
            delay(100L)
            Result.Success(Unit)
        }
        save(activeId = "a")
        advanceUntilIdle()

        val screen = launch { active.refresh() }
        runCurrent()
        assertStatus(ClusterConnectionStatus.CONNECTING)
        screen.cancel()
        advanceUntilIdle()

        assertEquals(listOf(ResourceKinds.Pods), resources.syncCalls.map { it.kind })
        assertStatus(ClusterConnectionStatus.CONNECTED)
    }

    @Test
    fun `clusters that cannot be read keep nobody waiting`() = runTest(dispatcher) {
        val unreadable = object : ClusterRepository by clusters {
            override fun getActiveClusterStream(): Flow<Cluster?> = flow { throw IOException() }
        }

        val active = activeClusterOf(
            dispatcher,
            unreadable,
            scope = CoroutineScope(dispatcher + CoroutineExceptionHandler { _, _ -> }),
        )

        assertNull(active.id())
    }
}
