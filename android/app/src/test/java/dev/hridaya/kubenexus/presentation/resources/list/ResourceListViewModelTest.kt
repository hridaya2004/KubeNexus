package dev.hridaya.kubenexus.presentation.resources.list

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.namespaces.SelectNamespacesUseCase
import dev.hridaya.kubenexus.domain.namespaces.SetNamespacePinnedUseCase
import dev.hridaya.kubenexus.domain.namespaces.SetShowSystemNamespacesUseCase
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.NamespaceScope
import dev.hridaya.kubenexus.domain.resources.ObserveLiveIssueUseCase
import dev.hridaya.kubenexus.domain.resources.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import dev.hridaya.kubenexus.domain.resources.SyncResourcesUseCase
import dev.hridaya.kubenexus.domain.testing.FakeNamespaceRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.presentation.testing.FakeNamespaceFilterRepository
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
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
class ResourceListViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val namespaces = FakeNamespaceRepository(names = listOf("team-a", "team-b"))
    private val network = FakeNetworkMonitor()
    private val filter = FakeNamespaceFilterRepository()
    private val activeCluster = activeClusterOf(testDispatcher)
    private var syncsOnOpen = emptyList<FakeResourceRepository.SyncCall>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModelOf(presentation: ResourcePresentation<*>) = ResourceListViewModel(
        presentation = presentation,
        activeCluster = activeCluster,
        observeResources = ObserveResourcesUseCase(resources),
        observeLiveIssue = ObserveLiveIssueUseCase(resources),
        syncResources = SyncResourcesUseCase(resources),
        deleteResource = DeleteResourceUseCase(resources),
        getNamespaces = GetNamespacesUseCase(namespaces),
        observeNamespaceFilter = ObserveNamespaceFilterUseCase(filter),
        selectNamespaces = SelectNamespacesUseCase(filter),
        setNamespacePinned = SetNamespacePinnedUseCase(filter),
        setShowSystemNamespaces = SetShowSystemNamespacesUseCase(filter),
        networkMonitor = network,
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    /** Stands in for the screen collecting the state; cancel it to leave the screen. */
    private lateinit var screen: Job

    private fun vmTest(
        initialNamespace: String? = "team-a",
        cached: List<ServiceSummary> = emptyList(),
        block: suspend TestScope.(ResourceListViewModel) -> Unit,
    ) = runTest(testDispatcher) {
        if (cached.isNotEmpty()) resources.givenCached(ResourceKinds.Services, cached)
        initialNamespace?.let { filter.select(CLUSTER, setOf(it)) }
        val viewModel = viewModelOf(ServicesPresentation)
        try {
            screen = backgroundScope.launch { viewModel.uiState.collect {} }
            advanceUntilIdle()
            syncsOnOpen = resources.syncCalls.toList()
            resources.syncCalls.clear()
            block(viewModel)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    @Test
    fun `deleting a row reports how it went`() = vmTest { viewModel ->
        viewModel.onAction(ResourceListUiAction.Delete("team-a", "web"))
        advanceUntilIdle()

        assertEquals("web", resources.deleteCalls.single().name)
        assertEquals("Deleted web", viewModel.uiState.value.message?.english)

        viewModel.onAction(ResourceListUiAction.MessageShown)
        resources.deleteResult = Result.Error(AppError.Network("refused"))
        viewModel.onAction(ResourceListUiAction.Delete("team-a", "web"))
        advanceUntilIdle()

        assertEquals("Couldn't delete web: refused", viewModel.uiState.value.message?.english)
    }

    private fun service(name: String, namespace: String = "team-a") = ServiceSummary(
        id = "${namespace}_$name",
        name = name,
        namespace = namespace,
        type = "ClusterIP",
        clusterIP = "10.96.0.1",
        ports = listOf(
            ServicePortDetail(
                port = 80,
                targetPort = 8080,
                nodePort = null,
                protocol = "TCP",
                name = "http",
            ),
        ),
        creationTimestampMillis = 0L,
    )

    @Test
    fun `cached rows render immediately, mapped by the kind's presentation`() =
        vmTest { viewModel ->
            resources.givenCached(ResourceKinds.Services, listOf(service("web"), service("api")))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(listOf("web", "api"), state.rows.map { it.name })
            assertEquals("ClusterIP", state.rows.first().badge?.english)
            assertFalse(state.isLoading)
        }

    @Test
    fun `rows are only observed while the screen collects the state`() = vmTest { viewModel ->
        resources.givenCached(ResourceKinds.Services, listOf(service("web")))
        advanceUntilIdle()
        assertTrue(resources.observerCount(ResourceKinds.Services) > 0)

        screen.cancel()
        advanceTimeBy(6_000)
        runCurrent()

        assertEquals(0, resources.observerCount(ResourceKinds.Services))
    }

    @Test
    fun `opening with an empty cache syncs the namespace once`() = vmTest { _ ->
        assertEquals(
            listOf(NamespaceScope.Only("team-a")),
            syncsOnOpen.map { it.scope },
        )
    }

    @Test
    fun `opening with cached rows does not sync`() = vmTest(cached = listOf(service("web"))) {
        assertTrue(syncsOnOpen.isEmpty())
    }

    @Test
    fun `refresh syncs the selected namespace of the cluster`() = vmTest { viewModel ->
        viewModel.onAction(ResourceListUiAction.Refresh)
        advanceUntilIdle()

        assertEquals(
            FakeResourceRepository.SyncCall(
                CLUSTER,
                ResourceKinds.Services,
                NamespaceScope.Only("team-a"),
            ),
            resources.syncCalls.single(),
        )
    }

    @Test
    fun `the all namespaces filter syncs the whole cluster`() =
        vmTest(initialNamespace = null) { viewModel ->
            viewModel.onAction(ResourceListUiAction.Refresh)
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.selectedNamespaces.isEmpty())
            assertEquals(NamespaceScope.All, resources.syncCalls.single().scope)
        }

    @Test
    fun `selecting a cached namespace re-scopes the rows without syncing`() =
        vmTest(cached = listOf(service("web", "team-a"), service("api", "team-b"))) { viewModel ->
            assertEquals(listOf("web"), viewModel.uiState.value.rows.map { it.name })

            viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-b")))
            advanceUntilIdle()

            assertEquals(listOf("api"), viewModel.uiState.value.rows.map { it.name })
            assertTrue(resources.syncCalls.isEmpty())
        }

    @Test
    fun `re-selecting the visible namespace does not sync again`() = vmTest { viewModel ->
        viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-a")))
        advanceUntilIdle()

        assertTrue(resources.syncCalls.isEmpty())
    }

    @Test
    fun `the picker lists the cluster's namespaces`() = vmTest { viewModel ->
        assertEquals(listOf("team-a", "team-b"), viewModel.uiState.value.namespaces)
    }

    @Test
    fun `several selected namespaces show their rows together`() =
        vmTest(
            cached = listOf(
                service("web", "team-a"),
                service("api", "team-b"),
                service("db", "team-c"),
            ),
        ) { viewModel ->
            viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-a", "team-b")))
            advanceUntilIdle()

            assertEquals(listOf("web", "api"), viewModel.uiState.value.rows.map { it.name })
            assertTrue(viewModel.uiState.value.showsNamespaces)
        }

    @Test
    fun `toggling the only selected namespace clears it, and pinning is independent`() =
        vmTest { viewModel ->
            viewModel.onAction(ResourceListUiAction.ToggleNamespace("team-a"))
            viewModel.onAction(ResourceListUiAction.TogglePinned("team-b"))
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.selectedNamespaces.isEmpty())
            assertEquals(setOf("team-b"), viewModel.uiState.value.pinnedNamespaces)
        }

    @Test
    fun `selecting a namespace with nothing cached syncs it once`() = vmTest { viewModel ->
        viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-b")))
        advanceUntilIdle()
        viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-a")))
        viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-b")))
        advanceUntilIdle()

        assertEquals(listOf(NamespaceScope.Only("team-b")), resources.syncCalls.map { it.scope })
    }

    @Test
    fun `a namespace that fails to sync is reported while the others show`() = vmTest { viewModel ->
        resources.givenCached(ResourceKinds.Services, listOf(service("web", "team-a")))
        viewModel.onAction(ResourceListUiAction.SetNamespaces(setOf("team-a", "team-b")))
        advanceUntilIdle()
        resources.syncResult = Result.Error(AppError.Network("offline"))
        resources.syncCalls.clear()

        viewModel.onAction(ResourceListUiAction.Refresh)
        advanceUntilIdle()

        assertEquals("2 of 2 namespaces didn't refresh", viewModel.uiState.value.syncIssue?.english)
    }

    @Test
    fun `a failed sync keeps cached rows without a blocking error`() = vmTest { viewModel ->
        resources.givenCached(ResourceKinds.Services, listOf(service("web")))
        resources.syncResult = Result.Error(AppError.Network("offline"))

        viewModel.onAction(ResourceListUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.rows.size)
        assertFalse(state.showsSyncError)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `a failed sync with nothing cached shows the error until a retry succeeds`() =
        vmTest { viewModel ->
            resources.syncResult = Result.Error(AppError.Network("offline"))
            viewModel.onAction(ResourceListUiAction.Refresh)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.showsSyncError)

            resources.syncResult = Result.Success(Unit)
            resources.givenCached(ResourceKinds.Services, listOf(service("web")))
            viewModel.onAction(ResourceListUiAction.Refresh)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.showsSyncError)
            assertEquals(listOf("web"), state.rows.map { it.name })
        }

    @Test
    fun `an empty cache shows loading while the first sync runs`() = vmTest { viewModel ->
        val syncAnswer = CompletableDeferred<Result<Unit>>()
        resources.onSync = { syncAnswer.await() }

        viewModel.onAction(ResourceListUiAction.Refresh)
        runCurrent()
        assertTrue(viewModel.uiState.value.isLoading)

        syncAnswer.complete(Result.Success(Unit))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `a watch that stays broken shows a banner, and a brief one does not`() = vmTest {
        resources.liveIssue.value = "connection reset"
        advanceTimeBy(1_000)
        assertNull(it.uiState.value.banner)

        advanceTimeBy(3_000)
        assertEquals("Live updates paused \u00b7 connection reset", it.uiState.value.banner?.english)

        resources.liveIssue.value = null
        advanceUntilIdle()
        assertNull(it.uiState.value.banner)
    }

    @Test
    fun `coming back online does not sync on its own`() = vmTest {
        network.isOnline.value = false
        advanceUntilIdle()
        network.isOnline.value = true
        advanceUntilIdle()

        assertTrue(resources.syncCalls.isEmpty())
    }

    @Test
    fun `a cluster-scoped kind ignores the cluster's namespace selection`() =
        runTest(testDispatcher) {
            filter.select(CLUSTER, setOf("team-a", "team-b"))
            val viewModel =
                viewModelOf(ResourceCatalog.of(ResourceKinds.Namespaces.type.key))
            try {
                backgroundScope.launch { viewModel.uiState.collect {} }
                advanceUntilIdle()
                resources.syncCalls.clear()
                viewModel.onAction(ResourceListUiAction.Refresh)
                advanceUntilIdle()

                assertTrue(viewModel.uiState.value.selectedNamespaces.isEmpty())
                assertEquals(NamespaceScope.All, resources.syncCalls.single().scope)
            } finally {
                viewModel.viewModelScope.cancel()
            }
        }

    private companion object {
        const val CLUSTER = "c-1"
    }
}
