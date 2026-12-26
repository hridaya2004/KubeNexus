package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.explore.ExplainResourceUseCase
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.domain.resources.DataEntry
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        detailLoaders = detailLoadersOf(testDispatcher, resources),
        explainResource = ExplainResourceUseCase(explore),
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
    fun `a secret whose schema is unknown has no editor`() = runTest(testDispatcher) {
        explore.explainResult = Result.Error(AppError.Network("offline"))
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.editMode)
    }
}
