package dev.hridaya.kubenexus.presentation.pods.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.CheckClusterHealthUseCase
import dev.hridaya.kubenexus.domain.usecase.DeleteResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.usecase.GetPodLogsUseCase
import dev.hridaya.kubenexus.domain.usecase.GetPodMetricsUseCase
import dev.hridaya.kubenexus.domain.usecase.StartExecSessionUseCase
import dev.hridaya.kubenexus.domain.usecase.StreamPodLogsUseCase
import dev.hridaya.kubenexus.domain.usecase.UploadLogsUseCase
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val METRICS_POLL_INTERVAL_MS = 5_000L

/**
 * Backoff ceiling for a metrics endpoint that keeps failing. metrics-server is
 * optional, so a cluster without it returns 404 on every poll; retrying at the
 * normal cadence forever would waste battery and data for no possible benefit.
 */
private const val METRICS_MAX_BACKOFF_MS = 160_000L

@HiltViewModel(assistedFactory = PodDetailViewModel.Factory::class)
class PodDetailViewModel @AssistedInject constructor(
    @Assisted("podName") private val podName: String,
    @Assisted("namespace") private val namespace: String,
    private val getActiveClusterUseCase: GetActiveClusterUseCase,
    private val describeResource: DescribeResourceUseCase,
    private val getPodMetricsUseCase: GetPodMetricsUseCase,
    private val getPodLogsUseCase: GetPodLogsUseCase,
    private val streamPodLogsUseCase: StreamPodLogsUseCase,
    private val deleteResource: DeleteResourceUseCase,
    private val startExecSessionUseCase: StartExecSessionUseCase,
    private val checkClusterHealthUseCase: CheckClusterHealthUseCase,
    private val uploadLogsUseCase: UploadLogsUseCase,
    private val networkMonitor: NetworkMonitor,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("podName") podName: String,
            @Assisted("namespace") namespace: String,
        ): PodDetailViewModel
    }

    val terminalEngine = GhosttyTerminalEngine()

    private val _uiState = MutableStateFlow(
        PodDetailUiState(
            podName = podName,
            namespace = namespace,
            logPasteDestination = uploadLogsUseCase.destination,
        ),
    )
    val uiState: StateFlow<PodDetailUiState> = _uiState.asStateFlow()

    private val _effects = Channel<PodDetailUiEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var activeClusterId: String? = null
    private var streamJob: Job? = null
    private var logsJob: Job? = null
    private var clusterJob: Job? = null
    private var describeJob: Job? = null
    private var metricsJob: Job? = null

    /** Container the current log lines belong to, so the Logs tab never shows another's. */
    private var logsContainer: String? = null

    private val terminal = PodTerminalController(
        scope = viewModelScope,
        dispatcherProvider = dispatcherProvider,
        engine = terminalEngine,
        startExecSessionUseCase = startExecSessionUseCase,
        state = _uiState,
        namespace = namespace,
        podName = podName,
    )

    init {
        terminalEngine.initialize(80, 24)
        observeNetwork()
        loadClusterAndDescribe()
    }

    /**
     * Starts sampling pod usage into a rolling buffer covering the widest
     * selectable range. Poll cadence is fixed; the dropdown only changes how much
     * history the chart shows.
     *
     * Driven by the screen's lifecycle rather than started in `init`, because a
     * ViewModel outlives the UI being visible: polling from `init` continued
     * while the app sat in the background.
     */
    fun startMetricsPolling() {
        if (metricsJob?.isActive == true) return
        metricsJob = viewModelScope.launch(dispatcherProvider.io) {
            var backoffMs = METRICS_POLL_INTERVAL_MS
            while (isActive) {
                val shouldPoll = _uiState.value.isOnline && _uiState.value.podDetails != null
                if (shouldPoll) {
                    backoffMs = if (fetchMetricsSample()) {
                        METRICS_POLL_INTERVAL_MS
                    } else {
                        (backoffMs * 2).coerceAtMost(METRICS_MAX_BACKOFF_MS)
                    }
                }
                delay(if (shouldPoll) backoffMs else METRICS_POLL_INTERVAL_MS)
            }
        }
    }

    /** Suspends sampling while the screen is not visible. */
    fun stopMetricsPolling() {
        metricsJob?.cancel()
        metricsJob = null
    }

    private var resumeStreamOnStart = false

    /** Closes a live log stream while the screen is hidden; [resumeLogStream] reopens it. */
    fun pauseLogStream() {
        if (!_uiState.value.isStreamingLogs) return
        stopStreaming()
        resumeStreamOnStart = true
    }

    fun resumeLogStream() {
        if (!resumeStreamOnStart) return
        resumeStreamOnStart = false
        if (_uiState.value.isOnline) startStreaming()
    }

    /** Returns true when the endpoint responded, regardless of whether it had a sample. */
    private suspend fun fetchMetricsSample(): Boolean {
        val clusterId = activeClusterId ?: return false
        return when (val result = getPodMetricsUseCase.forPod(clusterId, namespace, podName)) {
            is Result.Success -> {
                result.data?.let { sample ->
                    _uiState.update { state ->
                        // metrics-server refreshes every ~15 s, so most polls return the sample
                        // already held. The window is measured in server time, from the newest
                        // sample, so a device clock that disagrees with the cluster's cannot
                        // empty the chart.
                        val samples = (state.metricsSamples + sample)
                            .distinctBy { it.timestampMillis }
                            .sortedBy { it.timestampMillis }
                        val cutoff =
                            samples.last().timestampMillis - MetricsRange.MINUTES_5.durationMs
                        state.copy(metricsSamples = samples.filter { it.timestampMillis >= cutoff })
                    }
                }
                _uiState.update { it.copy(isLoadingMetrics = false) }
                true
            }

            is Result.Error -> {
                _uiState.update { it.copy(isLoadingMetrics = false) }
                false
            }

            is Result.Loading -> false
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch(dispatcherProvider.main) {
            networkMonitor.isOnline.collect { online ->
                val wasOffline = !_uiState.value.isOnline
                _uiState.update { it.copy(isOnline = online) }
                if (online) {
                    if (wasOffline) {
                        fetchDescribe()
                        if (_uiState.value.selectedTab == PodDetailTab.LOGS && !_uiState.value.isStreamingLogs) {
                            fetchLogs()
                        }
                    }
                } else {
                    if (_uiState.value.isTerminalActive) {
                        terminal.stop(notice = "Network disconnected - terminal session closed")
                    }
                    if (_uiState.value.isStreamingLogs) {
                        stopStreaming()
                        _uiState.update {
                            it.appendingLogs("[Network disconnected - log stream stopped]")
                        }
                    }
                }
            }
        }
    }

    private fun loadClusterAndDescribe() {
        if (clusterJob?.isActive == true) return
        clusterJob = viewModelScope.launch(dispatcherProvider.main) {
            getActiveClusterUseCase().collect { cluster ->
                activeClusterId = cluster?.id
                _uiState.update { it.copy(clusterId = cluster?.id) }
                if (cluster != null) {
                    checkClusterHealth(cluster.id)
                    fetchDescribe()
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            clusterConnectionStatus = ClusterConnectionStatus.OFFLINE,
                            errorMessage = "No active Kubernetes cluster configured.",
                        )
                    }
                }
            }
        }
    }

    private fun checkClusterHealth(clusterId: String) {
        if (!_uiState.value.isOnline) {
            _uiState.update { it.copy(clusterConnectionStatus = ClusterConnectionStatus.DISCONNECTED) }
            return
        }
        viewModelScope.launch(dispatcherProvider.io) {
            val status = when (val result = checkClusterHealthUseCase.checkHealth(clusterId)) {
                is Result.Success -> {
                    if (result.data.livez && result.data.readyz) {
                        ClusterConnectionStatus.CONNECTED
                    } else {
                        ClusterConnectionStatus.DISCONNECTED
                    }
                }

                is Result.Error -> ClusterConnectionStatus.DISCONNECTED
                is Result.Loading -> ClusterConnectionStatus.CONNECTING
            }
            _uiState.update { it.copy(clusterConnectionStatus = status) }
        }
    }

    fun onAction(action: PodDetailUiAction) {
        when (action) {
            is PodDetailUiAction.SelectMetricsRange -> {
                _uiState.update { it.copy(metricsRange = action.range) }
            }

            is PodDetailUiAction.RefreshDescribe -> {
                if (activeClusterId == null) {
                    _uiState.update { it.copy(isRefreshing = false) }
                    loadClusterAndDescribe()
                } else {
                    fetchDescribe(isRefresh = true)
                }
            }

            is PodDetailUiAction.SelectTab -> {
                _uiState.update { it.copy(selectedTab = action.tab) }
                val state = _uiState.value
                val logsAreForAnotherContainer = logsContainer != state.selectedContainer
                if (action.tab == PodDetailTab.LOGS && !state.isStreamingLogs &&
                    (state.logs.isEmpty() || logsAreForAnotherContainer)
                ) {
                    fetchLogs()
                }
            }

            is PodDetailUiAction.SelectContainer -> {
                val previous = _uiState.value.selectedContainer
                _uiState.update { it.copy(selectedContainer = action.containerName) }
                // A shell stays attached to the container it was opened in; switching the
                // selected container ends it rather than silently typing into the old one.
                if (previous != action.containerName && _uiState.value.isTerminalActive) {
                    terminal.stop(notice = "Switched to container '${action.containerName}'. Start a shell to attach.")
                }
                if (_uiState.value.isStreamingLogs) {
                    startStreaming()
                } else if (_uiState.value.selectedTab == PodDetailTab.LOGS) {
                    fetchLogs()
                }
            }

            is PodDetailUiAction.SetTailLines -> {
                _uiState.update { it.copy(tailLines = action.tailLines) }
                if (_uiState.value.isStreamingLogs) {
                    startStreaming()
                } else if (_uiState.value.selectedTab == PodDetailTab.LOGS) {
                    fetchLogs()
                }
            }

            is PodDetailUiAction.FetchLogs -> {
                stopStreaming()
                fetchLogs()
            }

            is PodDetailUiAction.FetchAllLogs -> {
                stopStreaming()
                _uiState.update { it.copy(logs = emptyList(), firstLogLineNumber = 1) }
                fetchLogs(overrideTail = null)
            }

            is PodDetailUiAction.StartStreamingLogs -> {
                startStreaming()
            }

            is PodDetailUiAction.StopStreamingLogs -> {
                stopStreaming()
            }

            is PodDetailUiAction.ClearLogs -> {
                _uiState.update { it.copy(logs = emptyList(), firstLogLineNumber = 1) }
            }

            is PodDetailUiAction.UploadLogs -> uploadLogs()

            is PodDetailUiAction.StartInteractiveTerminal -> {
                terminal.start(activeClusterId, action.shell)
            }

            is PodDetailUiAction.StopInteractiveTerminal -> {
                terminal.stop()
            }

            is PodDetailUiAction.ClearTerminal -> {
                // Keeps the current grid size; the canvas only re-sends it when it changes.
                terminalEngine.initialize()
            }

            is PodDetailUiAction.ShowDeleteDialog -> {
                _uiState.update { it.copy(showDeleteConfirmDialog = action.show) }
            }

            is PodDetailUiAction.ConfirmDeletePod -> {
                deletePod()
            }
        }
    }

    private fun fetchDescribe(isRefresh: Boolean = false) {
        val cid = activeClusterId
        if (cid == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    errorMessage = "No active Kubernetes cluster configured.",
                )
            }
            return
        }
        _uiState.update {
            if (isRefresh) {
                it.copy(isRefreshing = true, errorMessage = null)
            } else {
                it.copy(
                    isLoading = it.podDetails == null,
                    isRefreshing = false,
                    errorMessage = null,
                )
            }
        }

        describeJob?.cancel()
        describeJob = viewModelScope.launch(dispatcherProvider.main) {
            when (val result = describeResource(cid, ResourceKinds.Pods, namespace, podName)) {
                is Result.Success -> {
                    val details = result.data
                    val defaultContainer = details.containers.firstOrNull()?.name
                        ?: details.initContainers.firstOrNull()?.name
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            lastRefreshedAt = System.currentTimeMillis(),
                            podDetails = details,
                            selectedContainer = it.selectedContainer ?: defaultContainer,
                        )
                    }
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.error.message,
                            isLoadingMetrics = it.isLoadingMetrics && it.podDetails != null,
                        )
                    }
                    _effects.send(PodDetailUiEffect.ShowToast("Failed to describe pod: ${result.error.message}"))
                }

                is Result.Loading -> Unit
            }
        }
    }

    private fun fetchLogs(overrideTail: Long? = _uiState.value.tailLines) {
        val cid = activeClusterId ?: return
        val container = _uiState.value.selectedContainer
        _uiState.update { it.copy(isLoadingLogs = true) }

        // A newer fetch (another container or tail size) supersedes an older one still running.
        logsJob?.cancel()
        logsJob = viewModelScope.launch(dispatcherProvider.main) {
            when (val result =
                getPodLogsUseCase(cid, namespace, podName, container, overrideTail)) {
                is Result.Success -> {
                    logsContainer = container
                    val lines = result.data.lines().takeLast(MAX_LOG_LINES)
                    _uiState.update {
                        it.copy(
                            isLoadingLogs = false,
                            logs = lines,
                            firstLogLineNumber = 1,
                        )
                    }
                }

                is Result.Error -> {
                    logsContainer = container
                    _uiState.update {
                        it.copy(
                            isLoadingLogs = false,
                            logs = listOf("Error fetching logs: ${result.error.message}"),
                            firstLogLineNumber = 1,
                        )
                    }
                }

                is Result.Loading -> Unit
            }
        }
    }

    private fun startStreaming() {
        stopStreaming()
        logsJob?.cancel()
        val cid = activeClusterId ?: return
        val container = _uiState.value.selectedContainer
        val tail = _uiState.value.tailLines
        logsContainer = container

        _uiState.update {
            it.copy(
                logs = emptyList(),
                firstLogLineNumber = 1,
                isStreamingLogs = true,
                isLoadingLogs = false,
            )
        }

        streamJob = viewModelScope.launch(dispatcherProvider.main) {
            streamPodLogsUseCase(cid, namespace, podName, container, tail)
                .batched(LOG_BATCH_WINDOW_MS)
                .onStart {
                    val tailDesc = if (tail != null && tail > 0) " (tail $tail lines)" else ""
                    _uiState.update {
                        it.copy(
                            logs = listOf("[Streaming logs initiated for container '${container ?: "default"}'$tailDesc]..."),
                            firstLogLineNumber = 1
                        )
                    }
                }
                .onCompletion { cause ->
                    // The stream ends by itself when the container stops or the connection
                    // drops; say so, and stop showing it as live. Cancellation is a user stop.
                    if (cause == null) {
                        _uiState.update {
                            it.appendingLogs("[Log stream ended]").copy(isStreamingLogs = false)
                        }
                    }
                }
                .catch { t ->
                    _uiState.update {
                        it.appendingLogs("[Log stream closed: ${t.message}]")
                            .copy(isStreamingLogs = false)
                    }
                }
                .collect { lines ->
                    _uiState.update {
                        it.appendingLogs(lines)
                    }
                }
        }
    }

    private fun stopStreaming() {
        streamJob?.cancel()
        streamJob = null
        _uiState.update { it.copy(isStreamingLogs = false) }
    }

    private fun uploadLogs() {
        val logs = _uiState.value.logs.joinToString("\n")
        viewModelScope.launch(dispatcherProvider.main) {
            _effects.send(PodDetailUiEffect.ShowToast("Uploading logs to ${uploadLogsUseCase.destination.name}..."))
            when (val result = uploadLogsUseCase(logs)) {
                is Result.Success -> _effects.send(PodDetailUiEffect.LogsUploaded(result.data))
                is Result.Error -> _effects.send(PodDetailUiEffect.ShowToast("Export failed: ${result.error.message}"))
                is Result.Loading -> Unit
            }
        }
    }

    private fun deletePod() {
        val cid = activeClusterId ?: return
        _uiState.update { it.copy(isDeletingPod = true) }

        viewModelScope.launch(dispatcherProvider.main) {
            when (val result = deleteResource(cid, ResourceKinds.Pods, namespace, podName)) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isDeletingPod = false,
                            showDeleteConfirmDialog = false,
                        )
                    }
                    _effects.send(PodDetailUiEffect.ShowToast("Pod '$podName' deleted successfully"))
                    _effects.send(PodDetailUiEffect.NavigateBack)
                }

                is Result.Error -> {
                    _uiState.update {
                        it.copy(
                            isDeletingPod = false,
                            showDeleteConfirmDialog = false,
                        )
                    }
                    _effects.send(PodDetailUiEffect.ShowToast("Failed to delete pod: ${result.error.message}"))
                }

                is Result.Loading -> Unit
            }
        }
    }

    override fun onCleared() {
        stopStreaming()
        terminal.stop(notice = null)
        terminalEngine.destroy()
    }

    companion object {
        private const val LOG_BATCH_WINDOW_MS = 100L

        /** Upper bound for the log view, so a long stream cannot grow without limit. */
        const val MAX_LOG_LINES = 5_000
    }
}

private fun PodDetailUiState.appendingLogs(line: String): PodDetailUiState =
    appendingLogs(listOf(line))

private fun PodDetailUiState.appendingLogs(lines: List<String>): PodDetailUiState {
    val next = logs.appendCapped(lines)
    return copy(
        logs = next,
        firstLogLineNumber = firstLogLineNumber + (logs.size + lines.size - next.size)
    )
}

/** Appends [lines], dropping the oldest lines beyond [PodDetailViewModel.MAX_LOG_LINES]. */
private fun List<String>.appendCapped(lines: List<String>): List<String> {
    val overflow = size + lines.size - PodDetailViewModel.MAX_LOG_LINES
    return when {
        overflow <= 0 -> this + lines
        overflow >= size -> lines.takeLast(PodDetailViewModel.MAX_LOG_LINES)
        else -> drop(overflow) + lines
    }
}
