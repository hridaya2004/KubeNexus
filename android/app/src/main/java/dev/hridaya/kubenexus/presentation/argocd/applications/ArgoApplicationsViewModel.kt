package dev.hridaya.kubenexus.presentation.argocd.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationsUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoCdAccountInfoUseCase
import dev.hridaya.kubenexus.domain.argocd.LogoutOfArgoCdUseCase
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.resources.detail.after
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The applications of the Argo CD server the user is signed in to, read each time they are shown. */
@HiltViewModel
class ArgoApplicationsViewModel @Inject constructor(
    private val observeSession: ObserveArgoCdSessionUseCase,
    private val getApplications: GetArgoApplicationsUseCase,
    private val getAccountInfo: GetArgoCdAccountInfoUseCase,
    private val logoutOfArgoCd: LogoutOfArgoCdUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArgoApplicationsUiState())
    val uiState: StateFlow<ArgoApplicationsUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ArgoApplicationsUiEffect>(Channel.BUFFERED)
    val effects: Flow<ArgoApplicationsUiEffect> = _effects.receiveAsFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                observeSession().collect { session ->
                    _uiState.update {
                        // Another account may not see the same applications.
                        val shown = if (it.session == session) {
                            it
                        } else {
                            it.copy(applications = DetailState(), info = null)
                        }
                        shown.copy(session = session, isSessionLoaded = true)
                    }
                    if (session?.isSignedIn == true) load() else loadJob?.cancel()
                }
            }
        }
    }

    fun onAction(action: ArgoApplicationsUiAction) {
        when (action) {
            ArgoApplicationsUiAction.Refresh -> load()
            is ArgoApplicationsUiAction.SelectFilter ->
                _uiState.update { it.copy(filter = action.filter) }

            ArgoApplicationsUiAction.OpenInfo -> loadInfo()
            ArgoApplicationsUiAction.DismissInfo -> _uiState.update { it.copy(info = null) }
            ArgoApplicationsUiAction.OpenLogoutDialog ->
                _uiState.update { it.copy(info = null, showsLogoutDialog = true) }

            ArgoApplicationsUiAction.DismissLogoutDialog ->
                _uiState.update { it.copy(showsLogoutDialog = false) }

            ArgoApplicationsUiAction.ConfirmLogout -> logout()
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(applications = it.applications.copy(isLoading = true)) }
            val result = getApplications()
            _uiState.update { it.copy(applications = it.applications.after(result)) }
        }
    }

    private fun loadInfo() {
        _uiState.update { it.copy(info = DetailState(isLoading = true)) }
        viewModelScope.launch(dispatcherProvider.main) {
            val result = getAccountInfo()
            _uiState.update { it.copy(info = it.info?.after(result)) }
        }
    }

    private fun logout() {
        _uiState.update { it.copy(showsLogoutDialog = false) }
        viewModelScope.launch(dispatcherProvider.main) {
            val message = when (val result = logoutOfArgoCd()) {
                is Result.Success -> uiText(R.string.argocd_signed_out_of_argo_cd)
                is Result.Error ->
                    uiText(R.string.argocd_signed_out_here_but_the, result.error.message)
            }
            _effects.send(ArgoApplicationsUiEffect.ShowSnackbar(message))
        }
    }
}
