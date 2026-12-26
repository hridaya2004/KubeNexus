package dev.hridaya.kubenexus.presentation.argocd.login

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.argocd.ArgoCdCredentials
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.domain.argocd.ArgoCdUntrustedCertificate
import dev.hridaya.kubenexus.domain.argocd.CheckArgoCdServerUseCase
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
    private val server = ArgoCdServer("argocd.example.com", trustedCertificate = "AB:CD")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel() = ArgoCdLoginViewModel(
        observeSession = ObserveArgoCdSessionUseCase(argoCd),
        checkServer = CheckArgoCdServerUseCase(argoCd),
        login = LoginToArgoCdUseCase(argoCd),
        loginWithSso = LoginToArgoCdWithSsoUseCase(argoCd),
        dispatcherProvider = TestDispatcherProvider(dispatcher),
    )

    @Test
    fun `only the sign-ins the server offers are shown, and again for another server`() =
        runTest(dispatcher) {
            val viewModel = createViewModel()
            viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
            viewModel.onAction(ArgoCdLoginUiAction.Submit)
            advanceUntilIdle()
            assertEquals(LoginMethod.entries, viewModel.uiState.value.methods)
            assertEquals(LoginMethod.Sso, viewModel.uiState.value.method)

            argoCd.onCheckServer = {
                Result.Success(
                    ArgoCdSignInOptions(ssoLabel = null, isSsoForWebOnly = false, hasPassword = false),
                )
            }
            viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("other.example.com"))
            assertNull(viewModel.uiState.value.options)
            viewModel.onAction(ArgoCdLoginUiAction.Submit)
            advanceUntilIdle()
            assertEquals(listOf(LoginMethod.Token), viewModel.uiState.value.methods)
            assertEquals(LoginMethod.Token, viewModel.uiState.value.method)
            assertTrue(argoCd.logins.isEmpty())
            viewModel.viewModelScope.cancel()
        }

    @Test
    fun `a certificate is trusted only by the user, and only for its server`() = runTest(dispatcher) {
        val offered = argoCd.onCheckServer
        argoCd.onCheckServer = {
            if (it.trustedCertificate == "AB:CD") {
                offered(it)
            } else {
                Result.Success(ArgoCdUntrustedCertificate("AB:CD"))
            }
        }
        val viewModel = createViewModel()
        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()
        assertEquals("AB:CD", viewModel.uiState.value.untrustedCertificate)

        viewModel.onAction(ArgoCdLoginUiAction.DismissCertificate)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.trustedCertificate)
        assertNull(viewModel.uiState.value.options)

        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()
        viewModel.onAction(ArgoCdLoginUiAction.TrustCertificate)
        advanceUntilIdle()
        assertEquals(LoginMethod.entries, viewModel.uiState.value.methods)

        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("other.example.com"))
        assertNull(viewModel.uiState.value.trustedCertificate)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a password is sent once and not kept`() = runTest(dispatcher) {
        argoCd.session.value = ArgoCdSession(server, "admin", isSignedIn = false)
        val viewModel = createViewModel()
        advanceUntilIdle()
        // The server and the user are known from the sign-in that ran out.
        assertEquals(server.address, viewModel.uiState.value.address)

        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()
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
        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()
        viewModel.onAction(ArgoCdLoginUiAction.SelectMethod(LoginMethod.Token))
        viewModel.onAction(ArgoCdLoginUiAction.TokenChanged("t"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()

        assertEquals("Invalid username or password", viewModel.uiState.value.error)
        viewModel.onAction(ArgoCdLoginUiAction.TokenChanged("t2"))
        assertNull(viewModel.uiState.value.error)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `single sign-on finishes only once the app is back on screen`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        viewModel.onAction(ArgoCdLoginUiAction.VisibilityChanged(false))
        argoCd.ssoAnswer.complete(Result.Success(Unit))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isConnecting)

        viewModel.onAction(ArgoCdLoginUiAction.VisibilityChanged(true))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isConnecting)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `single sign-on opens the browser and can be given up`() = runTest(dispatcher) {
        val viewModel = createViewModel()
        viewModel.onAction(ArgoCdLoginUiAction.AddressChanged("argocd.example.com"))
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        advanceUntilIdle()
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
