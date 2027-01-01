package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.clusters.AddClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.CheckAdminAccessUseCase
import dev.hridaya.kubenexus.domain.clusters.LimitedAccess
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.testing.english
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddClusterViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = TestDispatcherProvider(testDispatcher)

    private val repository = FakeClusterRepository()
    private lateinit var viewModel: AddClusterViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = AddClusterViewModel(
            AddClusterUseCase(repository),
            CheckAdminAccessUseCase(repository),
            dispatchers,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `opening the sheet starts from an empty form`() {
        viewModel.onAction(AddClusterUiAction.Open)

        assertEquals(AddClusterUiState(isSheetOpen = true), viewModel.uiState.value)
    }

    @Test
    fun `a failed file import is shown on the kubeconfig field until the input changes`() {
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.FileImportFailed(uiText("That file is larger than 1 MB")))

        assertEquals("That file is larger than 1 MB", viewModel.uiState.value.kubeconfigError?.english)

        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))

        assertNull(viewModel.uiState.value.kubeconfigError?.english)
    }

    @Test
    fun `an imported file fills the form and names the cluster after the file`() {
        viewModel.onAction(AddClusterUiAction.FileImported("apiVersion: v1", "prod.yaml"))

        assertEquals("apiVersion: v1", viewModel.uiState.value.kubeconfigInput)
        assertEquals("prod", viewModel.uiState.value.customClusterName)
    }

    @Test
    fun `submitting a blank kubeconfig sets an error`() = runTest(testDispatcher) {
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.kubeconfigError?.english)
        assertFalse(viewModel.uiState.value.isConnecting)
    }

    @Test
    fun `a saved cluster closes the sheet and reports success`() = runTest(testDispatcher) {
        val added = mutableListOf<String>()
        val job = launch { viewModel.added.collect { added += it } }
        advanceUntilIdle()
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))

        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        assertEquals(AddClusterUiState(), viewModel.uiState.value)
        assertEquals(listOf("test-cluster"), added)
        job.cancel()
    }

    @Test
    fun `a failed save keeps the form and shows the error dialog`() = runTest(testDispatcher) {
        repository.addResult = Result.Error(AppError.Unknown("x509: unknown authority"))
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))

        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isSheetOpen)
        assertFalse(state.isConnecting)
        assertEquals("apiVersion: v1", state.kubeconfigInput)
        assertEquals("x509: unknown authority", state.errorDialogData?.rawErrorTrace)

        viewModel.onAction(AddClusterUiAction.DismissErrorDialog)
        assertNull(viewModel.uiState.value.errorDialogData)
    }

    private fun submitAdminKubeconfig() {
        repository.adminResult = Result.Success(true)
        viewModel.onAction(AddClusterUiAction.Open)
        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))
        viewModel.onAction(AddClusterUiAction.Submit)
    }

    @Test
    fun `an admin kubeconfig is not saved until the user chooses`() = runTest(testDispatcher) {
        submitAdminKubeconfig()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isAdminDialogOpen)
        assertFalse(viewModel.uiState.value.isConnecting)
        assertTrue(repository.requestedAccess.isEmpty())

        viewModel.onAction(AddClusterUiAction.DismissAdminDialog)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSheetOpen)
        assertTrue(repository.requestedAccess.isEmpty())
    }

    @Test
    fun `the chosen access is what the cluster is added with`() = runTest(testDispatcher) {
        val access = LimitedAccess(canEdit = true, editNamespace = "shop", Duration.ofDays(7))
        submitAdminKubeconfig()
        advanceUntilIdle()
        viewModel.onAction(AddClusterUiAction.CreateLimitedAccess(access))
        advanceUntilIdle()

        submitAdminKubeconfig()
        advanceUntilIdle()
        viewModel.onAction(AddClusterUiAction.UseAdminKubeconfig)
        advanceUntilIdle()

        assertEquals(listOf(access, null), repository.requestedAccess)
        assertEquals(AddClusterUiState(), viewModel.uiState.value)
    }

    @Test
    fun `a cluster that cannot be reached shows the error and saves nothing`() = runTest(testDispatcher) {
        repository.adminResult = Result.Error(AppError.Unknown("no route to host"))
        viewModel.onAction(AddClusterUiAction.KubeconfigInputChanged("apiVersion: v1"))
        viewModel.onAction(AddClusterUiAction.Submit)
        advanceUntilIdle()

        assertEquals("no route to host", viewModel.uiState.value.errorDialogData?.rawErrorTrace)
        assertFalse(viewModel.uiState.value.isConnecting)
        assertTrue(repository.requestedAccess.isEmpty())
    }
}
