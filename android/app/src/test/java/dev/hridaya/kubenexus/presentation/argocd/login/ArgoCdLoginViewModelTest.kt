package dev.hridaya.kubenexus.presentation.argocd.login

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.argocd.ArgoCdCredentials
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.LoginToArgoCdUseCase
import dev.hridaya.kubenexus.domain.argocd.LoginToArgoCdWithSsoUseCase
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import dev.hridaya.kubenexus.domain.testing.FakeArgoCdRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArgoCdLoginViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val argoCd = FakeArgoCdRepository()
    private val server = ArgoCdServer("argocd.example.com", skipTlsVerification = true)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel() = ArgoCdLoginViewModel(
        observeSession = ObserveArgoCdSessionUseCase(argoCd),
        login = LoginToArgoCdUseCase(argoCd),
        loginWithSso = LoginToArgoCdWithSsoUseCase(argoCd),
        dispatcherProvider = TestDispatcherProvider(dispatcher),
    )

    @Test
    fun `a password is sent once and not kept`() = runTest(dispatcher) {
        argoCd.session.value = ArgoCdSession(server, "admin", isSignedIn = false)
        val viewModel = createViewModel()
        advanceUntilIdle()
        // The server and the user are known from the sign-in that ran out.
        assertEquals(server.address, viewModel.uiState.value.address)

        viewModel.onAction(ArgoCdLoginUiAction.SelectMethod(LoginMethod.Password))
        viewModel.onAction(ArgoCdLoginUiAction.PasswordChanged("secret"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()

        assertEquals(
            listOf(server to ArgoCdCredentials.Password("admin", "secret")),
            argoCd.logins,
        )
        assertEquals("", viewModel.uiState.value.password)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a refusal stays on screen until something is changed`() = runTest(dispatcher) {
        argoCd.loginResult = Result.Error(AppError.Unauthorized("Invalid username or password"))
        val viewModel = createViewModel()
        viewModel.onAction(ArgoCdLoginUiAction.SelectMethod(LoginMethod.Token))
        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
        viewModel.onAction(ArgoCdLoginUiAction.TokenChanged("t"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()

        assertEquals("Invalid username or password", viewModel.uiState.value.error)
        viewModel.onAction(ArgoCdLoginUiAction.TokenChanged("t2"))
        assertNull(viewModel.uiState.value.error)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `single sign-on opens the browser and can be given up`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)

        assertEquals(
            ArgoCdLoginUiEffect.OpenBrowser("https://id.example.com/authorize"),
            viewModel.effects.first(),
        )
        assertTrue(viewModel.uiState.value.isConnecting)

        viewModel.onAction(ArgoCdLoginUiAction.Cancel)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isConnecting)
        viewModel.viewModelScope.cancel()
    }
}
