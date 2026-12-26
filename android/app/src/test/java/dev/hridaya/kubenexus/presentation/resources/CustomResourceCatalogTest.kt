package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.customResourceCatalogOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CustomResourceCatalogTest {

    private val dispatcher = StandardTestDispatcher()
    private val clusters = FakeClusterRepository()
    private val explore = FakeExploreRepository(listOf(kind("applications", "Application")))

    private fun kind(name: String, kind: String) = ApiResource(
        name = name,
        kind = kind,
        groupVersion = "example.com/v1",
        isNamespaced = true,
        verbs = listOf("get", "list"),
    )

    @Test
    fun `cached kinds show while the cluster is asked, then the ones installed since`() =
        runTest(dispatcher) {
            val gate = CompletableDeferred<Unit>()
            explore.fetchGate = gate
            explore.lastRefreshedFlow.value = null
            val catalog =
                customResourceCatalogOf(dispatcher, explore, activeClusterOf(dispatcher, clusters))
            advanceUntilIdle()
            assertEquals(listOf("Application"), catalog.presentations.value.map { it.title })

            explore.setResources(
                listOf(kind("applications", "Application"), kind("widgets", "Widget")),
            )
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(
                listOf("Application", "Widget"),
                catalog.presentations.value.map { it.title },
            )
        }

    @Test
    fun `another cluster is asked for its own kinds`() = runTest(dispatcher) {
        explore.lastRefreshedFlow.value = null
        customResourceCatalogOf(dispatcher, explore, activeClusterOf(dispatcher, clusters))
        advanceUntilIdle()
        assertEquals(1, explore.fetchCount)

        explore.lastRefreshedFlow.value = null
        clusters.addCluster("", customName = "second")
        advanceUntilIdle()

        assertEquals(2, explore.fetchCount)
    }
}
