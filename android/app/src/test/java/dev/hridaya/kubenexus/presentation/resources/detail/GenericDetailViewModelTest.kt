package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.domain.resources.DataEntry
import dev.hridaya.kubenexus.domain.resources.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.RestartWorkloadUseCase
import dev.hridaya.kubenexus.domain.resources.ScaleWorkloadUseCase
import dev.hridaya.kubenexus.domain.resources.SetCronJobSuspendedUseCase
import dev.hridaya.kubenexus.domain.resources.SetNodeCordonedUseCase
import dev.hridaya.kubenexus.domain.resources.StartCronJobUseCase
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ObjectChange
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
class GenericDetailViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val explore =
        FakeExploreRepository().apply { explainResult = Result.Error(AppError.Network("unset")) }

    private val secret = GenericObjectDetails(
        name = "db",
        namespace = "default",
        creationTimestampMillis = 1000L,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = "Opaque",
        entries = listOf(DataEntry(key = "password", value = "hunter2", sizeBytes = 7)),
        isSensitive = true,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(kind: GenericKind = ResourceKinds.Secrets) = GenericDetailViewModel(
        kind = kind,
        namespace = "default",
        name = "db",
        activeCluster = activeClusterOf(testDispatcher, FakeClusterRepository(emptyList())),
        detailLoaders = detailLoadersOf(testDispatcher, resources),
        explainResource = ExplainResourceUseCase(explore),
        deleteResource = DeleteResourceUseCase(resources),
        scaleWorkload = ScaleWorkloadUseCase(resources),
        restartWorkload = RestartWorkloadUseCase(resources),
        startCronJob = StartCronJobUseCase(resources),
        setCronJobSuspended = SetCronJobSuspendedUseCase(resources),
        setNodeCordoned = SetNodeCordonedUseCase(resources),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun `describes the object of the kind it was opened for`() = runTest(testDispatcher) {
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertEquals(secret, viewModel.uiState.value.detail.details)
        val call = resources.describeCalls.single()
        assertEquals(ResourceKinds.Secrets, call.kind)
        assertEquals("default", call.namespace)
        assertEquals("db", call.name)
    }

    private fun explainWith(vararg fields: String) {
        explore.explainResult = Result.Success(
            ResourceExplain(
                kind = "X",
                description = "",
                fields = fields.map { ResourceField(it, "object", "") },
                lastUpdated = 0,
            ),
        )
    }

    @Test
    fun `a kind with a data map is edited as entries`() = runTest(testDispatcher) {
        explainWith("data", "metadata")
        resources.givenDescribe(
            ResourceKinds.ConfigMaps,
            Result.Success(secret.copy(isSensitive = false)),
        )

        val viewModel = createViewModel(ResourceKinds.ConfigMaps)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertEquals(EditMode.DataEntries, viewModel.uiState.value.editMode)
    }

    @Test
    fun `a kind without a data map is edited as a manifest`() = runTest(testDispatcher) {
        explainWith("spec", "status")
        resources.givenDescribe(ResourceKinds.Jobs, Result.Success(secret.copy(isSensitive = false)))

        val viewModel = createViewModel(ResourceKinds.Jobs)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertEquals(EditMode.Manifest, viewModel.uiState.value.editMode)
    }

    @Test
    fun `an object is deleted once confirmed, and its page closes`() = runTest(testDispatcher) {
        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.Delete))
        assertTrue(resources.deleteCalls.isEmpty())

        repeat(2) { viewModel.onAction(GenericDetailUiAction.Confirm) }
        advanceUntilIdle()

        assertEquals(ResourceKinds.Secrets, resources.deleteCalls.single().kind)
        assertEquals("db", resources.deleteCalls.single().name)
        assertEquals(
            GenericDetailUiEffect.ShowSnackbar(uiText(R.string.resources_deleted_named, "db")),
            viewModel.effects.first(),
        )
        assertEquals(GenericDetailUiEffect.NavigateBack, viewModel.effects.first())
    }

    @Test
    fun `scaling starts from the current count and shows the object again`() = runTest(testDispatcher) {
        resources.givenDescribe(
            ResourceKinds.StatefulSets,
            Result.Success(secret.copy(status = ObjectStatus.Replicas(ready = 2, desired = 3))),
        )
        val viewModel = createViewModel(ResourceKinds.StatefulSets)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.Scale))
        assertEquals(3, viewModel.uiState.value.scaleInput)
        viewModel.onAction(GenericDetailUiAction.ScaleInputChanged(5))
        viewModel.onAction(GenericDetailUiAction.Confirm)
        advanceUntilIdle()

        assertEquals("""{"spec":{"replicas":5}}""", resources.patchCalls.single().mergePatch)
        assertEquals(2, resources.describeCalls.size)
    }

    @Test
    fun `a cron job is suspended or resumed at once, but asks before it runs`() = runTest(testDispatcher) {
        val schedule = ObjectStatus.Schedule("0 3 * * *", isSuspended = true, runningJobs = 0)
        resources.givenDescribe(ResourceKinds.CronJobs, Result.Success(secret.copy(status = schedule)))
        val viewModel = createViewModel(ResourceKinds.CronJobs)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()
        assertEquals(
            listOf(ObjectChange.RunNow, ObjectChange.Resume),
            viewModel.uiState.value.offered(listOf(ObjectChange.RunNow, ObjectChange.Suspend)),
        )

        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.Resume))
        advanceUntilIdle()
        assertEquals("""{"spec":{"suspend":false}}""", resources.patchCalls.single().mergePatch)
        viewModel.effects.first()

        resources.startCronJobResult = Result.Success("db-1")
        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.RunNow))
        assertEquals(ObjectChange.RunNow, viewModel.uiState.value.confirming)
        viewModel.onAction(GenericDetailUiAction.Confirm)
        advanceUntilIdle()
        assertEquals(
            GenericDetailUiEffect.ShowSnackbar(uiText(R.string.resources_started_job, "db-1")),
            viewModel.effects.first(),
        )
    }

    @Test
    fun `cordoning a node keeps pods off it`() = runTest(testDispatcher) {
        val viewModel = createViewModel(ResourceKinds.Nodes)

        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.Cordon))
        advanceUntilIdle()

        assertEquals("""{"spec":{"unschedulable":true}}""", resources.patchCalls.single().mergePatch)
    }

    @Test
    fun `a cordoned node is offered to be uncordoned, at once`() = runTest(testDispatcher) {
        val node = ObjectStatus.Node(isReady = true, isSchedulable = false, roles = emptyList(), version = "v1")
        resources.givenDescribe(ResourceKinds.Nodes, Result.Success(secret.copy(status = node)))
        val viewModel = createViewModel(ResourceKinds.Nodes)
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()
        assertEquals(
            listOf(ObjectChange.Uncordon),
            viewModel.uiState.value.offered(listOf(ObjectChange.Cordon)),
        )

        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.Uncordon))
        advanceUntilIdle()

        assertEquals("""{"spec":{"unschedulable":false}}""", resources.patchCalls.single().mergePatch)
    }

    @Test
    fun `a refused deletion says why and stays on the page`() = runTest(testDispatcher) {
        resources.deleteResult = Result.Error(AppError.Network("forbidden"))
        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Choose(ObjectChange.Delete))
        viewModel.onAction(GenericDetailUiAction.Confirm)
        advanceUntilIdle()

        assertEquals(GenericDetailUiEffect.ShowSnackbar(uiText("forbidden")), viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isMutating)
    }

    @Test
    fun `a secret whose schema is unknown has no editor`() = runTest(testDispatcher) {
        explore.explainResult = Result.Error(AppError.Network("offline"))
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.editMode)
    }
}
