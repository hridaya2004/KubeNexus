package dev.hridaya.kubenexus.presentation.argocd.applications

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationsUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoCdAccountInfoUseCase
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.LogoutOfArgoCdUseCase
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.domain.testing.FakeArgoCdRepository
import dev.hridaya.kubenexus.presentation.argocd.argoApplication
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArgoApplicationsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val argoCd = FakeArgoCdRepository()
    private val signedIn = ArgoCdSession(ArgoCdServer("argocd.example.com"), "admin", isSignedIn = true)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.shownViewModel() = ArgoApplicationsViewModel(
        observeSession = ObserveArgoCdSessionUseCase(argoCd),
        getApplications = GetArgoApplicationsUseCase(argoCd),
        getAccountInfo = GetArgoCdAccountInfoUseCase(argoCd),
        logoutOfArgoCd = LogoutOfArgoCdUseCase(argoCd),
        dispatcherProvider = TestDispatcherProvider(dispatcher),
    ).also { viewModel ->
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
    }

    @Test
    fun `applications are read once signed in, and not before`() = runTest(dispatcher) {
        argoCd.applicationsResult = Result.Success(listOf(argoApplication()))
        val viewModel = shownViewModel()

        assertTrue(viewModel.uiState.value.isSessionLoaded)
        assertEquals(0, argoCd.applicationsReads)

        argoCd.session.value = signedIn
        advanceUntilIdle()

        assertEquals(listOf(argoApplication()), viewModel.uiState.value.applications.details)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a failed refresh keeps the list`() = runTest(dispatcher) {
        argoCd.session.value = signedIn
        argoCd.applicationsResult = Result.Success(listOf(argoApplication()))
        val viewModel = shownViewModel()

        argoCd.applicationsResult = Result.Error(AppError.Unknown("unreachable"))
        viewModel.onAction(ArgoApplicationsUiAction.Refresh)
        advanceUntilIdle()

        val state = viewModel.uiState.value.applications
        assertEquals(listOf(argoApplication()), state.details)
        assertEquals("unreachable", state.error)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `signing out drops the list and says when the server was not told`() = runTest(dispatcher) {
        argoCd.session.value = signedIn
        argoCd.applicationsResult = Result.Success(listOf(argoApplication()))
        argoCd.logoutResult = Result.Error(AppError.Unknown("unreachable"))
        val viewModel = shownViewModel()

        viewModel.onAction(ArgoApplicationsUiAction.ConfirmLogout)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.session)
        assertNull(viewModel.uiState.value.applications.details)
        val shown = viewModel.effects.first() as ArgoApplicationsUiEffect.ShowSnackbar
        assertTrue(shown.message.english, "unreachable" in shown.message.english)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `the info sheet says why it knows nothing, and closes with the session`() = runTest(dispatcher) {
        argoCd.session.value = signedIn
        argoCd.accountInfoResult = Result.Error(AppError.Unknown("unreachable"))
        val viewModel = shownViewModel()

        viewModel.onAction(ArgoApplicationsUiAction.OpenInfo)
        advanceUntilIdle()
        assertEquals("unreachable", viewModel.uiState.value.info?.error)

        argoCd.session.value = signedIn.copy(isSignedIn = false)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.info)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `filters and search find what needs attention`() {
        val broken = argoApplication("api", HealthStatus.Degraded, SyncStatus.OutOfSync)
        val busy = argoApplication("web", isSyncing = true)

        assertEquals(
            listOf(ApplicationFilter.All, ApplicationFilter.OutOfSync, ApplicationFilter.Unhealthy),
            ApplicationFilter.entries.filter { it.matches(broken) },
        )
        assertTrue(ApplicationFilter.InProgress.matches(busy))
        assertEquals("Syncing", busy.toRow().badge?.english)
        assertTrue(broken.toRow().matches("degraded"))
        assertTrue(broken.toRow().matches("argocd-example-apps"))
    }
}
