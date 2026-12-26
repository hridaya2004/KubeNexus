package dev.hridaya.kubenexus.presentation.argocd.detail

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.argocd.ApplicationRefresh
import dev.hridaya.kubenexus.domain.argocd.ArgoResourceDiff
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoResourceDiffUseCase
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.RollbackArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.domain.argocd.TerminateArgoSyncUseCase
import dev.hridaya.kubenexus.domain.testing.FakeArgoCdRepository
import dev.hridaya.kubenexus.presentation.argocd.argoApplication
import dev.hridaya.kubenexus.presentation.argocd.argoApplicationDetails
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArgoApplicationViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val argoCd = FakeArgoCdRepository().apply {
        onApplication = { Result.Success(argoApplicationDetails()) }
    }
    private val effects = mutableListOf<ArgoApplicationUiEffect>()
    private val service =
        ManagedResource("", "Service", "web", "api", SyncStatus.OutOfSync, null, needsPruning = false)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.shownViewModel() = ArgoApplicationViewModel(
        id = argoApplication().id,
        getApplication = GetArgoApplicationUseCase(argoCd),
        syncApplication = SyncArgoApplicationUseCase(argoCd),
        rollbackApplication = RollbackArgoApplicationUseCase(argoCd),
        terminateSync = TerminateArgoSyncUseCase(argoCd),
        getResourceDiff = GetArgoResourceDiffUseCase(argoCd),
        dispatcherProvider = TestDispatcherProvider(dispatcher),
    ).also { viewModel ->
        backgroundScope.launch { viewModel.uiState.collect {} }
        backgroundScope.launch { viewModel.effects.toList(effects) }
        runCurrent()
    }

    @Test
    fun `a sync sends the choices once and is followed until it is done`() = runTest(dispatcher) {
        val viewModel = shownViewModel()
        viewModel.onAction(ArgoApplicationUiAction.OpenSyncDialog)
        viewModel.onAction(ArgoApplicationUiAction.SyncOptionsChanged(SyncOptions(shouldPrune = true)))
        argoCd.onApplication =
            { Result.Success(argoApplicationDetails(argoApplication(isSyncing = true))) }

        viewModel.onAction(ArgoApplicationUiAction.ConfirmSync)
        viewModel.onAction(ArgoApplicationUiAction.ConfirmSync)
        runCurrent()

        assertEquals(listOf("sync guestbook ${SyncOptions(shouldPrune = true)}"), argoCd.changes)
        assertNull(viewModel.uiState.value.syncOptions)
        val readsAtStart = argoCd.refreshes.size
        advanceTimeBy(5_000)
        assertEquals(readsAtStart + 2, argoCd.refreshes.size)

        argoCd.onApplication = { Result.Success(argoApplicationDetails()) }
        advanceTimeBy(2_000)
        val readsAtEnd = argoCd.refreshes.size
        advanceTimeBy(60_000)
        assertEquals(readsAtEnd, argoCd.refreshes.size)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a rollback returns to the deployment that was asked about`() = runTest(dispatcher) {
        val viewModel = shownViewModel()

        viewModel.onAction(
            ArgoApplicationUiAction.OpenRollbackDialog(argoApplicationDetails().history.last()),
        )
        viewModel.onAction(ArgoApplicationUiAction.ConfirmRollback)
        advanceUntilIdle()

        assertEquals(listOf("rollback guestbook 1"), argoCd.changes)
        assertEquals(
            "Rolling back to 87c85df",
            (effects.single() as ArgoApplicationUiEffect.ShowSnackbar).message.english,
        )
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a refused change says why`() = runTest(dispatcher) {
        argoCd.changeResult = Result.Error(AppError.Forbidden("permission denied: applications, sync"))
        val viewModel = shownViewModel()

        viewModel.onAction(ArgoApplicationUiAction.StopSync)
        runCurrent()

        assertEquals(
            "permission denied: applications, sync",
            (effects.single() as ArgoApplicationUiEffect.ShowSnackbar).message.english,
        )
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a refresh asks Argo CD to compare again`() = runTest(dispatcher) {
        val viewModel = shownViewModel()

        viewModel.onAction(ArgoApplicationUiAction.Refresh(ApplicationRefresh.Hard))
        advanceUntilIdle()

        assertEquals(listOf(null, ApplicationRefresh.Hard), argoCd.refreshes)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a sign-in that ran out goes back only once`() = runTest(dispatcher) {
        argoCd.onApplication = { Result.Error(AppError.Unauthorized("token is expired")) }
        val viewModel = shownViewModel()

        viewModel.onAction(ArgoApplicationUiAction.Refresh())
        advanceUntilIdle()

        assertEquals(listOf(ArgoApplicationUiEffect.NavigateBack), effects)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a comparison lists the changes, or says why there is nothing to compare`() {
        val changed = comparisonOf(
            service,
            ArgoResourceDiff("""{"spec":{"port":80}}""", """{"spec":{"port":8080}}"""),
        )
        assertEquals(1, changed.changes.size)
        assertNull(changed.note)

        val notes = listOf(
            ArgoResourceDiff("{}", "{}"),
            ArgoResourceDiff(live = null, desired = "{}"),
            ArgoResourceDiff(live = "{}", desired = null),
        ).map { comparisonOf(service, it).note }
        assertEquals(3, notes.toSet().size)
        assertTrue(notes.none { it == null })
    }
}
