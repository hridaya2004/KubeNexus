package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.DataEntry
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.presentation.testing.FakeClusterRepository
import dev.hridaya.kubenexus.presentation.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.TestDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

    private val secret = GenericObjectDetails(
        name = "db",
        namespace = "default",
        creationTimestampMillis = 1000L,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = "Opaque",
        entries = listOf(DataEntry(key = "password", value = "hunter2", sizeBytes = 7)),
        sensitive = true,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = GenericDetailViewModel(
        kind = ResourceKinds.Secrets,
        namespace = "default",
        name = "db",
        getActiveClusterUseCase = GetActiveClusterUseCase(
            FakeClusterRepository(),
            TestDispatcherProvider(testDispatcher),
        ),
        describeResource = DescribeResourceUseCase(resources),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun `describes the object of the kind it was opened for`() = runTest(testDispatcher) {
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(secret, state.details)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        val call = resources.describeCalls.single()
        assertEquals(ResourceKinds.Secrets, call.kind)
        assertEquals("default", call.namespace)
        assertEquals("db", call.name)
    }

    @Test
    fun `shows the reason when the object cannot be read`() = runTest(testDispatcher) {
        val forbidden = "secrets \"db\" is forbidden: User cannot get resource"
        resources.givenDescribe(ResourceKinds.Secrets, Result.Error(AppError.Network(forbidden)))

        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.details)
        assertFalse(state.isLoading)
        assertEquals(forbidden, state.errorMessage)
    }

    @Test
    fun `a failed refresh keeps what was already shown`() = runTest(testDispatcher) {
        resources.givenDescribe(ResourceKinds.Secrets, Result.Success(secret))
        val viewModel = createViewModel()
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        resources.givenDescribe(ResourceKinds.Secrets, Result.Error(AppError.Network("offline")))
        viewModel.onAction(GenericDetailUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(secret, state.details)
        assertNull(state.errorMessage)
        assertTrue(state.staleNotice != null)
        assertFalse(state.isRefreshing)
    }
}
