package dev.hridaya.kubenexus.presentation.namespaces

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.resources.DeploymentSummary
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.GetNamespaceEventsUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObjectLinks
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import dev.hridaya.kubenexus.domain.resources.SyncResourcesUseCase
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.testing.customResourceCatalogOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
class NamespaceResourcesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val activeCluster = activeClusterOf(testDispatcher)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vmTest(block: suspend TestScope.(NamespaceResourcesViewModel) -> Unit) =
        runTest(testDispatcher) {
            val viewModel = NamespaceResourcesViewModel(
                namespace = "team-a",
                activeCluster = activeCluster,
                observeResources = ObserveResourcesUseCase(resources),
                observeLiveIssue = ObserveLiveIssueUseCase(resources),
                syncResources = SyncResourcesUseCase(resources),
                getNamespaceEvents = GetNamespaceEventsUseCase(resources),
                customResourceCatalog = customResourceCatalogOf(testDispatcher),
                dispatcherProvider = TestDispatcherProvider(testDispatcher),
            )
            try {
                backgroundScope.launch { viewModel.uiState.collect {} }
                advanceUntilIdle()
                block(viewModel)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    private fun service(name: String, namespace: String) = ServiceSummary(
        id = "${namespace}_$name",
        name = name,
        namespace = namespace,
        type = "ClusterIP",
        clusterIP = "10.96.0.1",
        ports = listOf(ServicePortDetail(80, 8080, null, "TCP", "http")),
        creationTimestampMillis = 0L,
    )

    private fun configMap(name: String, namespace: String) =
        GenericObjectSummary("${namespace}_$name", name, namespace, null)

    @Test
    fun `only kinds with objects in the namespace are listed, with those objects`() =
        vmTest { viewModel ->
            resources.givenCached(
                ResourceKinds.Services,
                listOf(service("web", "team-a"), service("api", "team-b")),
            )
            resources.givenCached(ResourceKinds.ConfigMaps, listOf(configMap("settings", "team-a")))
            advanceUntilIdle()

            val sections = viewModel.uiState.value.sections
            assertEquals(listOf("Services", "ConfigMaps"), sections.map { it.presentation.title })
            assertEquals(listOf("web"), sections.first().rows.map { it.name })
            assertEquals(2, viewModel.uiState.value.objectCount)
        }

    @Test
    fun `every namespaced kind is synced for the namespace, and cluster-scoped kinds are not`() =
        vmTest { _ ->
            val namespaced = ResourceCatalog.all.filter { it.isNamespaced }.map { it.kind }

            assertEquals(namespaced.toSet(), resources.syncCalls.map { it.kind }.toSet())
            assertTrue(resources.syncCalls.all { it.scope == NamespaceScope.Only("team-a") })
            assertFalse(resources.syncCalls.any { it.kind == ResourceKinds.Namespaces })
        }

    @Test
    fun `a kind that fails to refresh is counted and the rest still show`() = vmTest { viewModel ->
        resources.givenCached(ResourceKinds.ConfigMaps, listOf(configMap("settings", "team-a")))
        resources.syncResult = Result.Error(AppError.Network("offline"))

        viewModel.onAction(NamespaceResourcesUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ResourceCatalog.all.count { it.isNamespaced }, state.failedKinds)
        assertEquals(1, state.sections.size)
        assertFalse(state.isLoading)
    }

    private val deploymentId = "apps/v1/deployments/team-a/web"
    private val podId = "v1/pods/team-a/web-x"

    /** A Deployment that owns a pod, and a ConfigMap nothing uses. */
    private fun givenWorkload() {
        resources.givenCached(
            ResourceKinds.Deployments,
            listOf(DeploymentSummary("team-a_web", "web", "team-a", 1, 1, 1, emptyList(), 0L, ObjectLinks(uid = "1"))),
        )
        resources.givenCached(
            ResourceKinds.Pods,
            listOf(
                Pod(
                    id = "team-a_web-x",
                    name = "web-x",
                    namespace = "team-a",
                    containerNames = listOf("app"),
                    links = ObjectLinks(ownerUids = listOf("1")),
                ),
            ),
        )
        resources.givenCached(ResourceKinds.ConfigMaps, listOf(configMap("settings", "team-a")))
    }

    @Test
    fun `the map is only built once it is shown, without another request`() = vmTest { viewModel ->
        givenWorkload()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.map.groups)
        val requests = resources.syncCalls.size

        viewModel.onAction(NamespaceResourcesUiAction.ShowView(NamespaceView.Map))
        advanceUntilIdle()

        val groups = viewModel.uiState.value.map.groups.orEmpty()
        assertEquals(listOf(deploymentId, "v1/configmaps/team-a/settings"), groups.map { it.id })
        assertEquals(listOf("app"), groups.first().nodes.single { it.id == podId }.containers)
        assertEquals(requests, resources.syncCalls.size)
        assertTrue(resources.listCalls.isEmpty() && resources.describeCalls.isEmpty())
    }

    @Test
    fun `selecting an object relates it to what it connects to, until it is gone`() =
        vmTest { viewModel ->
            givenWorkload()
            viewModel.onAction(NamespaceResourcesUiAction.ShowView(NamespaceView.Map))
            viewModel.onAction(NamespaceResourcesUiAction.SelectNode(podId))
            advanceUntilIdle()
            assertEquals(podId, viewModel.uiState.value.map.selected?.id)
            assertEquals(setOf(podId, deploymentId), viewModel.uiState.value.map.related)

            resources.givenCached(ResourceKinds.Pods, emptyList())
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.map.selected)
            assertEquals(emptySet<String>(), viewModel.uiState.value.map.related)
        }

    @Test
    fun `a hidden kind leaves the map and stays in the list`() = vmTest { viewModel ->
        givenWorkload()
        viewModel.onAction(NamespaceResourcesUiAction.ShowView(NamespaceView.Map))
        viewModel.onAction(NamespaceResourcesUiAction.HideKinds(setOf(ResourceKinds.Pods.type.key)))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.map.groups.orEmpty().all { it.isSingle })
        assertEquals(3, state.sections.size)
    }

    @Test
    fun `superseded replica sets leave the map on request, even with the pods hidden`() =
        vmTest { viewModel ->
            fun replicaSet(revision: Long) = configMap("web-$revision", "team-a")
                .copy(links = ObjectLinks("rs-$revision", ownerUids = listOf("1"), revision = revision))

            fun shown() = viewModel.uiState.value.map.groups.orEmpty().flatMap { it.nodes }
                .filter { it.presentation.kind == ResourceKinds.ReplicaSets }
                .map { it.row.name }

            givenWorkload()
            resources.givenCached(ResourceKinds.ReplicaSets, listOf(1L, 2L, 3L).map(::replicaSet))
            resources.givenCached(
                ResourceKinds.Pods,
                listOf(Pod("team-a_web-x", "web-x", "team-a", links = ObjectLinks(ownerUids = listOf("rs-2")))),
            )
            viewModel.onAction(NamespaceResourcesUiAction.ShowView(NamespaceView.Map))
            advanceUntilIdle()
            assertEquals(listOf("web-1", "web-2", "web-3"), shown())

            viewModel.onAction(NamespaceResourcesUiAction.ShowLatestOnly(true))
            viewModel.onAction(NamespaceResourcesUiAction.HideKinds(setOf(ResourceKinds.Pods.type.key)))
            advanceUntilIdle()
            assertEquals(listOf("web-2", "web-3"), shown())

            viewModel.onAction(NamespaceResourcesUiAction.ShowLatestOnly(false))
            advanceUntilIdle()
            assertEquals(listOf("web-1", "web-2", "web-3"), shown())
        }

    @Test
    fun `a group expands and collapses, which clears the selection`() = vmTest { viewModel ->
        viewModel.onAction(NamespaceResourcesUiAction.ToggleGroup(deploymentId))
        assertEquals(setOf(deploymentId), viewModel.uiState.value.map.expandedGroups)

        viewModel.onAction(NamespaceResourcesUiAction.SelectNode(podId))
        viewModel.onAction(NamespaceResourcesUiAction.ToggleGroup(deploymentId))

        assertEquals(emptySet<String>(), viewModel.uiState.value.map.expandedGroups)
        assertNull(viewModel.uiState.value.map.selectedId)
    }

    @Test
    fun `kinds that cannot be listed are named, but not those already listed`() =
        vmTest { viewModel ->
            givenWorkload()
            resources.liveIssue.value = "secrets is forbidden"
            advanceUntilIdle()

            val missing = viewModel.uiState.value.map.missingKinds
            assertTrue("Secrets" in missing)
            assertFalse("Pods" in missing)

            resources.liveIssue.value = null
            advanceUntilIdle()
            assertEquals(emptyList<String>(), viewModel.uiState.value.map.missingKinds)
        }

    @Test
    fun `the map offers the namespaced kinds only`() = vmTest { viewModel ->
        val offered = viewModel.uiState.value.map.kinds.flatMap { it.resources }
        assertEquals(ResourceCatalog.all.filter { it.isNamespaced }, offered)
    }
}
