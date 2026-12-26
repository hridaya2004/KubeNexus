package dev.hridaya.kubenexus.presentation.deployments.detail

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.deployments.RestartDeploymentUseCase
import dev.hridaya.kubenexus.domain.deployments.ScaleDeploymentUseCase
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.domain.resources.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeDeploymentRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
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
class DeploymentDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testDispatcherProvider = TestDispatcherProvider(testDispatcher)

    private lateinit var fakeClusterRepository: FakeClusterRepository
    private lateinit var fakeDeploymentRepository: FakeDeploymentRepository
    private val resources = FakeResourceRepository()

    private val sampleDetails = DeploymentDetails(
        name = "nginx",
        namespace = "default",
        creationTimestampMillis = 1000L,
        desiredReplicas = 3,
        readyReplicas = 3,
        availableReplicas = 3,
        updatedReplicas = 3,
        strategyType = "RollingUpdate",
        minReadySeconds = 0,
        selectorMatchLabels = mapOf("app" to "nginx"),
        labels = mapOf("app" to "nginx"),
        annotations = emptyMap(),
        conditions = emptyList(),
        images = listOf("nginx:1.27"),
        events = emptyList(),
    )

    private val samplePod = Pod(
        id = "pod-1",
        name = "nginx-78f56c879d-gqw87",
        namespace = "default",
        status = PodStatus.RUNNING,
        readyContainers = 1,
        totalContainers = 1,
        restarts = 0,
        creationTimestampMillis = 1000L,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeClusterRepository = FakeClusterRepository(emptyList()).apply {
            healthResult = Result.Error(AppError.NotFound("not found"))
        }
        fakeDeploymentRepository = FakeDeploymentRepository()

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

    private fun createViewModel(): DeploymentDetailViewModel {
        val activeCluster = activeClusterOf(testDispatcher, fakeClusterRepository)
        return DeploymentDetailViewModel(
            deploymentName = "nginx",
            namespace = "default",
            activeCluster = activeCluster,
            detailLoaders = detailLoadersOf(testDispatcher, resources, activeCluster),
            listResources = ListResourcesUseCase(resources),
            deleteResource = DeleteResourceUseCase(resources),
            scaleDeploymentUseCase = ScaleDeploymentUseCase(fakeDeploymentRepository, resources),
            restartDeploymentUseCase = RestartDeploymentUseCase(
                fakeDeploymentRepository,
                resources,
            ),
            dispatcherProvider = testDispatcherProvider,
        )
    }

    private fun givenDeployment(result: Result<DeploymentDetails> = Result.Success(sampleDetails)) {
        resources.givenDescribe(ResourceKinds.Deployments, result)
    }

    @Test
    fun `loads the deployment and its pods`() =
        runTest(testDispatcher) {
            givenDeployment()
            resources.givenList(ResourceKinds.Pods, Result.Success(listOf(samplePod)))

            val viewModel = createViewModel()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(DetailState(sampleDetails, isLoading = false), state.detail)
            assertEquals(listOf(samplePod), state.associatedPods)
            assertEquals(listOf(ResourceKinds.Pods), resources.listCalls.map { it.kind })

            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `confirming delete twice sends one request`() = runTest(testDispatcher) {
        givenDeployment()
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(DeploymentDetailUiAction.ConfirmDelete)
        viewModel.onAction(DeploymentDetailUiAction.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(1, resources.deleteCalls.size)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `performScale scales deployment and reloads on success`() = runTest(testDispatcher) {
        givenDeployment()

        val viewModel = createViewModel()
        advanceUntilIdle()

        val effects = mutableListOf<DeploymentDetailUiEffect>()
        val job = launch { viewModel.effects.toList(effects) }

        viewModel.onAction(DeploymentDetailUiAction.OpenScaleDialog)
        assertTrue(viewModel.uiState.value.showsScaleDialog)
        assertEquals(3, viewModel.uiState.value.scaleInput)

        viewModel.onAction(DeploymentDetailUiAction.ScaleInputChanged(5))
        assertEquals(5, viewModel.uiState.value.scaleInput)

        val requestsBeforeScale = resources.describeCalls.size
        givenDeployment(Result.Success(sampleDetails.copy(desiredReplicas = 5)))

        viewModel.onAction(DeploymentDetailUiAction.ConfirmScale)
        advanceUntilIdle()

        assertEquals(requestsBeforeScale + 1, resources.describeCalls.size)
        assertEquals(5, viewModel.uiState.value.detail.details?.desiredReplicas)
        assertEquals(
            FakeDeploymentRepository.Call("scale", "c1", "default", "nginx", 5),
            fakeDeploymentRepository.lastCall,
        )

        assertTrue(
            effects.any {
                it is DeploymentDetailUiEffect.ShowSnackbar && it.message.english.contains(
                    "5",
                )
            },
        )

        job.cancel()
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `performScale says why the scale failed`() =
        runTest(testDispatcher) {
            givenDeployment()
            fakeDeploymentRepository.result =
                Result.Error(AppError.Network("RBAC denied scaling"))

            val viewModel = createViewModel()
            advanceUntilIdle()

            val effects = mutableListOf<DeploymentDetailUiEffect>()
            val job = launch { viewModel.effects.toList(effects) }

            viewModel.onAction(DeploymentDetailUiAction.OpenScaleDialog)
            viewModel.onAction(DeploymentDetailUiAction.ScaleInputChanged(10))
            viewModel.onAction(DeploymentDetailUiAction.ConfirmScale)
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isMutating)
            assertTrue(
                effects.any {
                    it is DeploymentDetailUiEffect.ShowSnackbar && it.message.english.contains(
                        "RBAC denied",
                    )
                },
            )

            job.cancel()
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `performRestart triggers rollout restart and refreshes on success`() =
        runTest(testDispatcher) {
            givenDeployment()

            val viewModel = createViewModel()
            advanceUntilIdle()

            val effects = mutableListOf<DeploymentDetailUiEffect>()
            val job = launch { viewModel.effects.toList(effects) }

            viewModel.onAction(DeploymentDetailUiAction.OpenRestartDialog)
            assertTrue(viewModel.uiState.value.showsRestartDialog)

            viewModel.onAction(DeploymentDetailUiAction.ConfirmRestart)
            advanceUntilIdle()

            assertEquals(
                FakeDeploymentRepository.Call("restart", "c1", "default", "nginx", replicas = null),
                fakeDeploymentRepository.lastCall,
            )

            assertTrue(
                effects.any {
                    it is DeploymentDetailUiEffect.ShowSnackbar && it.message.english == "Restarting \"nginx\""
                },
            )

            job.cancel()
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `performDelete deletes deployment and emits NavigateBack on success`() =
        runTest(testDispatcher) {
            givenDeployment()

            val viewModel = createViewModel()
            advanceUntilIdle()

            val effects = mutableListOf<DeploymentDetailUiEffect>()
            val job = launch { viewModel.effects.toList(effects) }

            viewModel.onAction(DeploymentDetailUiAction.OpenDeleteDialog)
            assertTrue(viewModel.uiState.value.showsDeleteDialog)

            viewModel.onAction(DeploymentDetailUiAction.ConfirmDelete)
            advanceUntilIdle()

            assertEquals(
                FakeResourceRepository.ObjectCall(
                    "c1",
                    ResourceKinds.Deployments,
                    "default",
                    "nginx",
                ),
                resources.deleteCalls.single(),
            )

            assertTrue(effects.contains(DeploymentDetailUiEffect.NavigateBack))

            job.cancel()
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `dialog actions toggle show state`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.onAction(DeploymentDetailUiAction.OpenScaleDialog)
        assertTrue(viewModel.uiState.value.showsScaleDialog)
        viewModel.onAction(DeploymentDetailUiAction.DismissScaleDialog)
        assertFalse(viewModel.uiState.value.showsScaleDialog)

        viewModel.onAction(DeploymentDetailUiAction.OpenRestartDialog)
        assertTrue(viewModel.uiState.value.showsRestartDialog)
        viewModel.onAction(DeploymentDetailUiAction.DismissRestartDialog)
        assertFalse(viewModel.uiState.value.showsRestartDialog)

        viewModel.onAction(DeploymentDetailUiAction.OpenDeleteDialog)
        assertTrue(viewModel.uiState.value.showsDeleteDialog)
        viewModel.onAction(DeploymentDetailUiAction.DismissDeleteDialog)
        assertFalse(viewModel.uiState.value.showsDeleteDialog)

        viewModel.viewModelScope.cancel()
    }
}
