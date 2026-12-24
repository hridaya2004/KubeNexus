package dev.hridaya.kubenexus.presentation.argocd.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ArgoCdCredentials
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.domain.argocd.ArgoCdUntrustedCertificate
import dev.hridaya.kubenexus.domain.argocd.CheckArgoCdServerUseCase
import dev.hridaya.kubenexus.domain.argocd.LoginToArgoCdUseCase
import dev.hridaya.kubenexus.domain.argocd.LoginToArgoCdWithSsoUseCase
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Signs in to an Argo CD server. The password and the token live only here, never in saved state. */
@HiltViewModel
class ArgoCdLoginViewModel @Inject constructor(
    private val observeSession: ObserveArgoCdSessionUseCase,
    private val checkServer: CheckArgoCdServerUseCase,
    private val login: LoginToArgoCdUseCase,
    private val loginWithSso: LoginToArgoCdWithSsoUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArgoCdLoginUiState())
    val uiState: StateFlow<ArgoCdLoginUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ArgoCdLoginUiEffect>(Channel.BUFFERED)
    val effects: Flow<ArgoCdLoginUiEffect> = _effects.receiveAsFlow()

    private val isVisible = MutableStateFlow(true)

    private var loginJob: Job? = null

    init {
        prefillLastServer()
    }

    fun onAction(action: ArgoCdLoginUiAction) {
        when (action) {
            is ArgoCdLoginUiAction.AddressChanged ->
                edit {
                    it.copy(address = action.address, trustedCertificate = null, options = null)
                }

            ArgoCdLoginUiAction.TrustCertificate -> {
                edit {
                    it.copy(trustedCertificate = it.untrustedCertificate, untrustedCertificate = null)
                }
                submit()
            }

            ArgoCdLoginUiAction.DismissCertificate -> edit { it.copy(untrustedCertificate = null) }

            is ArgoCdLoginUiAction.SelectMethod -> edit { it.copy(method = action.method) }
            is ArgoCdLoginUiAction.UsernameChanged -> edit { it.copy(username = action.username) }
            is ArgoCdLoginUiAction.PasswordChanged -> edit { it.copy(password = action.password) }
            is ArgoCdLoginUiAction.TokenChanged -> edit { it.copy(token = action.token) }
            ArgoCdLoginUiAction.Submit -> submit()
            ArgoCdLoginUiAction.Cancel -> {
                loginJob?.cancel()
                _uiState.update { it.copy(isConnecting = false) }
            }

            ArgoCdLoginUiAction.DismissError -> edit { it }
            is ArgoCdLoginUiAction.VisibilityChanged -> isVisible.value = action.isVisible
        }
    }

    /** Applies a change, after which an earlier error no longer says anything. */
    private fun edit(change: (ArgoCdLoginUiState) -> ArgoCdLoginUiState) =
        _uiState.update { change(it).copy(error = null) }

    /** After a sign-in ran out, only the credentials are asked for again. */
    private fun prefillLastServer() {
        viewModelScope.launch(dispatcherProvider.main) {
            val last = observeSession().first() ?: return@launch
            _uiState.update {
                it.copy(
                    address = last.server.address,
                    trustedCertificate = last.server.trustedCertificate,
                    username = last.username,
                )
            }
        }
    }

    private fun submit() {
        if (_uiState.value.isConnecting) return
        _uiState.update { it.copy(isConnecting = true, error = null) }
        loginJob = viewModelScope.launch(dispatcherProvider.main) {
            val state = _uiState.value
            val server = ArgoCdServer(state.address, state.trustedCertificate)
            if (state.options == null) {
                check(server)
                return@launch
            }
            val result = when (state.method) {
                LoginMethod.Sso -> loginWithSso(
                    server,
                    openBrowser = { _effects.trySend(ArgoCdLoginUiEffect.OpenBrowser(it)) },
                    awaitOnScreen = { isVisible.first { it } },
                )

                LoginMethod.Password ->
                    login(server, ArgoCdCredentials.Password(state.username, state.password))

                LoginMethod.Token -> login(server, ArgoCdCredentials.Token(state.token))
            }
            _uiState.update {
                when (result) {
                    is Result.Success -> it.copy(isConnecting = false, password = "", token = "")
                    is Result.Error -> it.copy(isConnecting = false, error = result.error.message)
                }
            }
        }
    }

    private suspend fun check(server: ArgoCdServer) {
        val result = checkServer(server)
        _uiState.update { state ->
            val checked = state.copy(isConnecting = false)
            when (result) {
                is Result.Success -> when (val answer = result.data) {
                    is ArgoCdUntrustedCertificate ->
                        checked.copy(untrustedCertificate = answer.fingerprint)

                    is ArgoCdSignInOptions ->
                        checked.copy(options = answer).let { it.copy(method = it.methods.first()) }
                }

                is Result.Error -> checked.copy(error = result.error.message)
            }
        }
    }
}
