package dev.hridaya.kubenexus.presentation.argocd.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ApplicationRefresh
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ArgoResourceDiff
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.GetArgoResourceDiffUseCase
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.RollbackArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncArgoApplicationUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import dev.hridaya.kubenexus.domain.argocd.TerminateArgoSyncUseCase
import dev.hridaya.kubenexus.presentation.argocd.shortRevisions
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.diffJson
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.common.whileSubscribed
import dev.hridaya.kubenexus.presentation.resources.detail.after
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** One Argo CD application, from where it is synced, rolled back and compared with its source. */
@HiltViewModel(assistedFactory = ArgoApplicationViewModel.Factory::class)
class ArgoApplicationViewModel @AssistedInject constructor(
    @Assisted private val id: ArgoApplicationId,
    private val getApplication: GetArgoApplicationUseCase,
    private val syncApplication: SyncArgoApplicationUseCase,
    private val rollbackApplication: RollbackArgoApplicationUseCase,
    private val terminateSync: TerminateArgoSyncUseCase,
    private val getResourceDiff: GetArgoResourceDiffUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(id: ArgoApplicationId): ArgoApplicationViewModel
    }

    private val _uiState = MutableStateFlow(ArgoApplicationUiState(id))
    val uiState: StateFlow<ArgoApplicationUiState> = _uiState.asStateFlow()

    private val _effects = Channel<ArgoApplicationUiEffect>(Channel.BUFFERED)
    val effects: Flow<ArgoApplicationUiEffect> = _effects.receiveAsFlow()

    private var loadJob: Job? = null
    private var compareJob: Job? = null
    private var isLeaving = false

    init {
        viewModelScope.launch(dispatcherProvider.main) {
            _uiState.whileSubscribed {
                load()
                followSync()
            }
        }
    }

    fun onAction(action: ArgoApplicationUiAction) {
        when (action) {
            is ArgoApplicationUiAction.Refresh -> load(action.mode)
            ArgoApplicationUiAction.OpenSyncDialog ->
                _uiState.update { it.copy(syncOptions = SyncOptions()) }

            is ArgoApplicationUiAction.SyncOptionsChanged ->
                _uiState.update { it.copy(syncOptions = action.options) }

            ArgoApplicationUiAction.DismissSyncDialog ->
                _uiState.update { it.copy(syncOptions = null) }

            ArgoApplicationUiAction.ConfirmSync -> performSync()
            ArgoApplicationUiAction.StopSync -> mutate(uiText(R.string.argocd_stopping_the_sync_of, id.name)) {
                terminateSync(id)
            }

            is ArgoApplicationUiAction.OpenRollbackDialog ->
                _uiState.update { it.copy(rollbackTo = action.deployment) }

            ArgoApplicationUiAction.DismissRollbackDialog ->
                _uiState.update { it.copy(rollbackTo = null) }

            ArgoApplicationUiAction.ConfirmRollback -> performRollback()
            is ArgoApplicationUiAction.Compare -> compare(action.resource)
            ArgoApplicationUiAction.DismissComparison -> {
                compareJob?.cancel()
                _uiState.update { it.copy(comparison = null) }
            }
        }
    }

    private fun load(refresh: ApplicationRefresh? = null) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch(dispatcherProvider.main) {
            _uiState.update { it.copy(detail = it.detail.copy(isLoading = true)) }
            read(refresh)
        }
    }

    private suspend fun read(refresh: ApplicationRefresh? = null) {
        val result = getApplication(id, refresh)
        _uiState.update { it.copy(detail = it.detail.after(result)) }
        leaveIfSignedOut(result)
    }

    /** Reads the application again and again while a sync runs, so its progress shows by itself. */
    private suspend fun followSync() {
        _uiState.map { it.detail.details?.application?.isSyncing == true }
            .distinctUntilChanged()
            .collectLatest { isSyncing ->
                while (isSyncing) {
                    delay(SYNC_POLL_MILLIS)
                    read()
                }
            }
    }

    private fun performSync() {
        val options = _uiState.value.syncOptions ?: return
        _uiState.update { it.copy(syncOptions = null) }
        val message =
            if (options.isDryRun) {
                uiText(R.string.argocd_trying_a_sync_of, id.name)
            } else {
                uiText(R.string.argocd_syncing_application, id.name)
            }
        mutate(message) { syncApplication(id, options) }
    }

    private fun performRollback() {
        val deployment = _uiState.value.rollbackTo ?: return
        _uiState.update { it.copy(rollbackTo = null) }
        mutate(uiText(R.string.argocd_rolling_back_to, shortRevisions(deployment.revisions))) {
            rollbackApplication(id, deployment.historyId)
        }
    }

    /** Runs one change, says how it went and, on success, shows where it left the application. */
    private fun mutate(successMessage: UiText, call: suspend () -> Result<Unit>) {
        if (_uiState.value.isMutating) return
        _uiState.update { it.copy(isMutating = true) }
        viewModelScope.launch(dispatcherProvider.main) {
            val result = call()
            _uiState.update { it.copy(isMutating = false) }
            val message = (result as? Result.Error)?.error?.message?.let(::uiText) ?: successMessage
            _effects.send(ArgoApplicationUiEffect.ShowSnackbar(message))
            if (result is Result.Success) load() else leaveIfSignedOut(result)
        }
    }

    private suspend fun leaveIfSignedOut(result: Result<*>) {
        if (result.exceptionOrNull() is AppError.Unauthorized && !isLeaving) {
            // Going back twice would also close the page before this one.
            isLeaving = true
            _effects.send(ArgoApplicationUiEffect.NavigateBack)
        }
    }

    private fun compare(resource: ManagedResource) {
        compareJob?.cancel()
        _uiState.update { it.copy(comparison = ResourceComparison(resource)) }
        compareJob = viewModelScope.launch(dispatcherProvider.main) {
            val comparison = when (val result = getResourceDiff(id, resource)) {
                is Result.Success -> withContext(dispatcherProvider.default) {
                    comparisonOf(resource, result.data)
                }

                is Result.Error ->
                    ResourceComparison(resource, isLoading = false, note = uiText(result.error.message))
            }
            _uiState.update { it.copy(comparison = comparison) }
        }
    }

    private companion object {
        const val SYNC_POLL_MILLIS = 2_000L
    }
}

internal fun comparisonOf(resource: ManagedResource, diff: ArgoResourceDiff): ResourceComparison {
    val shown = ResourceComparison(resource, isLoading = false)
    val live = diff.live
    val desired = diff.desired
    return when {
        live == null -> shown.copy(note = uiText(R.string.argocd_not_in_the_cluster_yet))
        desired == null ->
            shown.copy(note = uiText(R.string.argocd_no_longer_declared_in_the))

        else -> try {
            val changes = diffJson(Json.parseToJsonElement(live), Json.parseToJsonElement(desired))
            shown.copy(
                changes = changes,
                note = uiText(R.string.argocd_matches_its_source).takeIf { changes.isEmpty() },
            )
        } catch (_: SerializationException) {
            shown.copy(note = uiText(R.string.argocd_couldnt_read_the_comparison))
        }
    }
}
