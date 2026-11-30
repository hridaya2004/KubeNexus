package dev.hridaya.kubenexus.presentation.namespaces

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ServicePortDetail
import dev.hridaya.kubenexus.domain.model.ServiceSummary
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.NamespaceScope
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.ObserveResourcesUseCase
import dev.hridaya.kubenexus.domain.usecase.SyncResourcesUseCase
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.TestDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NamespaceResourcesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()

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
                clusterId = "c-1",
                namespace = "team-a",
                observeResources = ObserveResourcesUseCase(resources),
                syncResources = SyncResourcesUseCase(resources),
                dispatcherProvider = TestDispatcherProvider(testDispatcher),
            )
            try {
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
        vmTest {
            val namespaced = ResourceCatalog.all.filter { it.kind.type.namespaced }.map { it.kind }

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
        assertEquals(ResourceCatalog.all.count { it.kind.type.namespaced }, state.failedKinds)
        assertEquals(1, state.sections.size)
        assertFalse(state.isLoading)
    }
}
