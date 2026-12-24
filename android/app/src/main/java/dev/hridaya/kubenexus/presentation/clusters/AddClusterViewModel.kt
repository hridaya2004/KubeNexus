package dev.hridaya.kubenexus.presentation.clusters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.clusters.AddClusterUseCase
import dev.hridaya.kubenexus.presentation.common.uiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The add-cluster sheet: its form, and saving the cluster. Saving makes the new cluster
 * active, which [ClustersViewModel] picks up from the database like any other change.
 */
@HiltViewModel
class AddClusterViewModel @Inject constructor(
    private val addCluster: AddClusterUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddClusterUiState())
    val uiState: StateFlow<AddClusterUiState> = _uiState.asStateFlow()

    private val _added = Channel<String>(Channel.BUFFERED)

    /** The name of each cluster once it is saved and active. */
    val added = _added.receiveAsFlow()

    fun onAction(action: AddClusterUiAction) {
        when (action) {
            AddClusterUiAction.Open -> _uiState.update { AddClusterUiState(isSheetOpen = true) }

            AddClusterUiAction.Dismiss -> if (!_uiState.value.isConnecting) {
                _uiState.update { it.copy(isSheetOpen = false, kubeconfigError = null) }
            }

            is AddClusterUiAction.KubeconfigInputChanged ->
                _uiState.update { it.copy(kubeconfigInput = action.text, kubeconfigError = null) }

            is AddClusterUiAction.ClusterNameChanged ->
                _uiState.update { it.copy(customClusterName = action.name) }

            is AddClusterUiAction.FileImported -> {
                val inferredName = action.fileName?.substringBeforeLast(".").orEmpty()
                _uiState.update {
                    it.copy(
                        kubeconfigInput = action.content,
                        customClusterName = it.customClusterName.ifBlank { inferredName },
                        kubeconfigError = null,
                    )
                }
            }

            is AddClusterUiAction.FileImportFailed ->
                _uiState.update { it.copy(kubeconfigError = action.message) }

            AddClusterUiAction.Submit -> submit()

            AddClusterUiAction.DismissErrorDialog -> _uiState.update { it.copy(errorDialogData = null) }
        }
    }

    private fun submit() {
        val input = _uiState.value.kubeconfigInput.trim()
        if (input.isBlank()) {
            _uiState.update { it.copy(kubeconfigError = uiText(R.string.clusters_paste_or_import_a_valid)) }
            return
        }

        _uiState.update { it.copy(isConnecting = true, kubeconfigError = null) }

        viewModelScope.launch(dispatcherProvider.main) {
            val result = addCluster(
                kubeconfigRaw = input,
                customName = _uiState.value.customClusterName.ifBlank { null },
                setAsActive = true,
            )

            when (result) {
                is Result.Success -> {
                    _uiState.update { AddClusterUiState() }
                    _added.send(result.data.name)
                }

                is Result.Error -> _uiState.update {
                    it.copy(
                        isConnecting = false,
                        errorDialogData = ErrorDialogData(
                            title = uiText(R.string.clusters_cluster_connection_failed),
                            errorMessage = uiText(R.string.clusters_couldnt_connect_check_the_kubeconfig),
                            rawErrorTrace = result.error.message,
                        ),
                    )
                }
            }
        }
    }
}
