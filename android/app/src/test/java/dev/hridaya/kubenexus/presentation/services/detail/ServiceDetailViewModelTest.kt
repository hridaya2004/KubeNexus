package dev.hridaya.kubenexus.presentation.services.detail

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
class ServiceDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeClusterRepository: FakeClusterRepository
    private val resources = FakeResourceRepository()

    private val sampleDetails = ServiceDetails(
        name = "web",
        namespace = "default",
        creationTimestampMillis = 1000L,
        type = "ClusterIP",
        clusterIP = "10.96.0.1",
        clusterIPs = listOf("10.96.0.1"),
        externalIPs = emptyList(),
        selector = mapOf("app" to "web"),
        ports = listOf(
            ServicePortDetail(
                port = 80,
                targetPort = 8080,
                nodePort = null,
                protocol = "TCP",
                name = "http",
            ),
        ),
        labels = mapOf("app" to "web"),
        annotations = emptyMap(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeClusterRepository = FakeClusterRepository(emptyList()).apply {
            healthResult = Result.Error(AppError.NotFound("not found"))
        }

        fakeClusterRepository.clustersFlow.value = listOf(
            Cluster(
                id = "c1",
                name = "Test Cluster",
                serverUrl = "https://k8s.example.com",
                contextName = "default",
                userName = "admin",
                namespace = "default",
                isActive = true,
            ),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ServiceDetailViewModel {
        val activeCluster = activeClusterOf(testDispatcher, fakeClusterRepository)
        return ServiceDetailViewModel(
            serviceName = "web",
            namespace = "default",
            activeCluster = activeCluster,
            detailLoaders = detailLoadersOf(testDispatcher, resources, activeCluster),
            deleteResource = DeleteResourceUseCase(resources),
            dispatcherProvider = testDispatcherProvider,
        )
    }

    @Test
    fun `a deleted service closes its page`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        repeat(2) { viewModel.onAction(ServiceDetailUiAction.ConfirmDelete) }
        advanceUntilIdle()

        assertEquals(ResourceKinds.Services, resources.deleteCalls.single().kind)
        assertEquals(
            ServiceDetailUiEffect.ShowSnackbar(uiText(R.string.resources_deleted_named, "web")),
            viewModel.effects.first(),
        )
        assertEquals(ServiceDetailUiEffect.NavigateBack, viewModel.effects.first())
    }

    @Test
    fun `a service that cannot be deleted says why`() = runTest(testDispatcher) {
        resources.deleteResult = Result.Error(AppError.Network("forbidden"))
        val viewModel = createViewModel()

        viewModel.onAction(ServiceDetailUiAction.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(ServiceDetailUiEffect.ShowSnackbar(uiText("forbidden")), viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isDeleting)
    }

    @Test
    fun `shows the service with its events`() =
        runTest(testDispatcher) {
            resources.givenDescribe(ResourceKinds.Services, Result.Success(sampleDetails))

            val viewModel = createViewModel()
            advanceUntilIdle()

            assertEquals(
                DetailState(sampleDetails, isLoading = false, events = resources.eventsResult),
                viewModel.uiState.value.detail,
            )

            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `toggle port forward dialog updates showPortForwardDialog state`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.onAction(ServiceDetailUiAction.ShowPortForwardDialog(true))
            assertTrue(viewModel.uiState.value.showsPortForwardDialog)

            viewModel.onAction(ServiceDetailUiAction.ShowPortForwardDialog(false))
            assertFalse(viewModel.uiState.value.showsPortForwardDialog)

            viewModel.viewModelScope.cancel()
        }
}
