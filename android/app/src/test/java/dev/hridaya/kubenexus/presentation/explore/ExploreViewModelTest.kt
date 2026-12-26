package dev.hridaya.kubenexus.presentation.explore

import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.explore.GetApiResourcesUseCase
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeClusterRepository: FakeClusterRepository
    private lateinit var fakeExploreRepository: FakeExploreRepository
    private lateinit var viewModel: ExploreViewModel

    @Before
    fun setUp() {
        fakeClusterRepository = FakeClusterRepository(emptyList())
        fakeExploreRepository = FakeExploreRepository(
            listOf(
                ApiResource(name = "pods", kind = "Pod", groupVersion = "v1", shortNames = listOf("po")),
                ApiResource(
                    name = "deployments",
                    kind = "Deployment",
                    group = "apps",
                    groupVersion = "apps/v1",
                    shortNames = listOf("deploy"),
                ),
                ApiResource(
                    name = "nodes",
                    isNamespaced = false,
                    kind = "Node",
                    groupVersion = "v1",
                    shortNames = listOf("no"),
                ),
            ),
        )

        viewModel = ExploreViewModel(
            activeCluster = activeClusterOf(testDispatcher, fakeClusterRepository),
            getApiResources = GetApiResourcesUseCase(fakeExploreRepository),
            explainResource = ExplainResourceUseCase(fakeExploreRepository),
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @Test
    fun `initial state loads resources and observes active cluster`() = runTest(testDispatcher) {
        val testCluster = Cluster(
            id = "c1",
            name = "prod-cluster",
            serverUrl = "https://127.0.0.1:6443",
            contextName = "prod",
            namespace = "default",
            isActive = true,
        )
        fakeClusterRepository.clustersFlow.value = listOf(testCluster)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("prod-cluster", state.activeCluster?.name)
        assertEquals(3, state.resources.size)
        assertEquals(3, state.filteredResources.size)
        assertNotNull(state.lastRefreshedAt)
        assertFalse(state.isLoading)
    }

    @Test
    fun `search query filters resources by name, kind, and short names`() =
        runTest(testDispatcher) {
            advanceUntilIdle()

            viewModel.onAction(ExploreUiAction.UpdateSearchQuery("pod"))
            var state = viewModel.uiState.value
            assertEquals(1, state.searchResults.size)
            assertEquals("pods", state.searchResults[0].name)

            viewModel.onAction(ExploreUiAction.UpdateSearchQuery("deploy"))
            state = viewModel.uiState.value
            assertEquals(1, state.searchResults.size)
            assertEquals("deployments", state.searchResults[0].name)

            viewModel.onAction(ExploreUiAction.UpdateSearchQuery(""))
            state = viewModel.uiState.value
            assertEquals(3, state.searchResults.size)
        }

    @Test
    fun `search covers every category and leaves the list alone`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(ExploreUiAction.SelectCategory(ExploreCategory.Cluster))
        viewModel.onAction(ExploreUiAction.UpdateSearchQuery("pod"))

        val state = viewModel.uiState.value
        assertEquals(listOf("pods"), state.searchResults.map { it.name })
        assertEquals(listOf("nodes"), state.filteredResources.map { it.name })
    }

    @Test
    fun `category selection filters namespaced vs cluster resources`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(ExploreUiAction.SelectCategory(ExploreCategory.Namespaced))
        var state = viewModel.uiState.value
        assertEquals(2, state.filteredResources.size)
        assertTrue(state.filteredResources.all { it.isNamespaced })

        viewModel.onAction(ExploreUiAction.SelectCategory(ExploreCategory.Cluster))
        state = viewModel.uiState.value
        assertEquals(1, state.filteredResources.size)
        assertEquals("nodes", state.filteredResources[0].name)
    }

    @Test
    fun `select resource loads explain schema details and dismiss clears it`() =
        runTest(testDispatcher) {
            advanceUntilIdle()

            val podResource = ApiResource(name = "pods", kind = "Pod", groupVersion = "v1")
            viewModel.onAction(ExploreUiAction.SelectResource(podResource))
            advanceUntilIdle()

            var state = viewModel.uiState.value
            assertEquals(podResource, state.selectedResource)
            assertNotNull(state.explainDetails)
            assertEquals("Pod", state.explainDetails?.kind)
            assertEquals(2, state.filteredFields.size)

            // Filter fields
            viewModel.onAction(ExploreUiAction.UpdateFieldSearchQuery("spec"))
            state = viewModel.uiState.value
            assertEquals(1, state.filteredFields.size)
            assertEquals("spec", state.filteredFields[0].name)

            // Dismiss
            viewModel.onAction(ExploreUiAction.DismissExplain)
            state = viewModel.uiState.value
            assertNull(state.selectedResource)
            assertNull(state.explainDetails)
            assertEquals(0, state.filteredFields.size)
        }

    @Test
    fun `empty room cache fetches api resources exactly once on first observation`() =
        runTest(testDispatcher) {
            val testCluster = Cluster(
                id = "c1",
                name = "prod-cluster",
                serverUrl = "https://127.0.0.1:6443",
                contextName = "prod",
                namespace = "default",
                isActive = true,
            )
            fakeExploreRepository.setResources(emptyList())
            fakeClusterRepository.clustersFlow.value = listOf(testCluster)
            advanceUntilIdle()

            // Nothing cached yet: one network fill-in is allowed.
            assertEquals(1, fakeExploreRepository.fetchCount)

            // Re-emissions of the same cluster must stay on Room only.
            advanceUntilIdle()
            assertEquals(1, fakeExploreRepository.fetchCount)
        }

    @Test
    fun `without a cluster nothing is fetched`() = runTest(testDispatcher) {
        fakeExploreRepository.setResources(emptyList())
        advanceUntilIdle()

        assertEquals(0, fakeExploreRepository.fetchCount)
    }

    @Test
    fun `cached api resources render from room without any remote fetch`() =
        runTest(testDispatcher) {
            val testCluster = Cluster(
                id = "c1",
                name = "prod-cluster",
                serverUrl = "https://127.0.0.1:6443",
                contextName = "prod",
                namespace = "default",
                isActive = true,
            )
            fakeClusterRepository.clustersFlow.value = listOf(testCluster)
            advanceUntilIdle()

            // Cache already holds the resource list: zero bridge calls.
            assertEquals(0, fakeExploreRepository.fetchCount)
            assertEquals(3, viewModel.uiState.value.resources.size)
        }

    @Test
    fun `user refresh explicitly triggers fetch`() =
        runTest(testDispatcher) {
            val testCluster = Cluster(
                id = "c1",
                name = "prod-cluster",
                serverUrl = "https://127.0.0.1:6443",
                contextName = "prod",
                namespace = "default",
                isActive = true,
            )
            fakeClusterRepository.clustersFlow.value = listOf(testCluster)
            advanceUntilIdle()

            // Cached start: observing never touched the network.
            assertEquals(0, fakeExploreRepository.fetchCount)

            viewModel.onAction(ExploreUiAction.Refresh)
            advanceUntilIdle()

            // Only the explicit user action goes remote.
            assertEquals(1, fakeExploreRepository.fetchCount)
        }

    @Test
    fun `select resource uses cached explain without remote call`() =
        runTest(testDispatcher) {
            val cachedExplain = ResourceExplain(
                kind = "Pod",
                groupVersion = "v1",
                description = "Cached pod explain",
                fields = listOf(ResourceField("metadata", "ObjectMeta", "desc", false)),
                lastUpdated = 0,
            )
            fakeExploreRepository.cachedExplain = cachedExplain

            val podResource = ApiResource(name = "pods", kind = "Pod", groupVersion = "v1")
            viewModel.onAction(ExploreUiAction.SelectResource(podResource))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("Cached pod explain", state.explainDetails?.description)
            assertEquals(0, fakeExploreRepository.explainCount)

            // When user triggers retry / force refresh, explainResource is called
            viewModel.onAction(ExploreUiAction.RetryExplain(podResource))
            advanceUntilIdle()
            assertEquals(1, fakeExploreRepository.explainCount)
        }

    @Test
    fun `a refresh still running when the cluster changes does not land on the new cluster`() =
        runTest(testDispatcher) {
            val first = Cluster(
                id = "c1",
                name = "prod-cluster",
                serverUrl = "https://127.0.0.1:6443",
                contextName = "prod",
                isActive = true,
            )
            val second = first.copy(id = "c2", name = "staging-cluster", contextName = "staging")
            fakeClusterRepository.clustersFlow.value = listOf(first, second.copy(isActive = false))
            advanceUntilIdle()

            val gate = CompletableDeferred<Unit>()
            fakeExploreRepository.fetchGate = gate
            fakeExploreRepository.fetchResultOverride = listOf(
                ApiResource(
                    name = "prodonlies",
                    singularName = "prodonly",
                    isNamespaced = true,
                    kind = "ProdOnly",
                    groupVersion = "v1",
                ),
            )
            viewModel.onAction(ExploreUiAction.Refresh)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isRefreshing)

            fakeClusterRepository.clustersFlow.value = listOf(first.copy(isActive = false), second)
            advanceUntilIdle()
            gate.complete(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals("staging-cluster", state.activeCluster?.name)
            assertFalse(state.resources.any { it.kind == "ProdOnly" })
            assertFalse(state.isRefreshing)
            assertFalse(state.isLoading)
        }
}
