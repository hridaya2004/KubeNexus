package dev.hridaya.kubenexus.presentation.logs

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.network.NetworkMonitor
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.onError
import dev.hridaya.kubenexus.core.common.result.onSuccess
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.domain.logs.ObserveLogPasteSettingsUseCase
import dev.hridaya.kubenexus.domain.logs.UploadLogsUseCase
import dev.hridaya.kubenexus.domain.pods.ContainerRef
import dev.hridaya.kubenexus.domain.pods.GetPodLogsUseCase
import dev.hridaya.kubenexus.domain.pods.StreamPodLogsUseCase
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One container to read; [tag] starts each of its lines, and is empty when it is the only one. */
data class LogSource(val container: ContainerRef, val tag: String = "")

/** The containers a log view reads, looked up again for every fetch and stream. */
fun interface LogSources {
    suspend fun find(clusterId: String?): Result<List<LogSource>>
}

/**
 * Reads the logs of one or more containers into [state], fetched once or followed live.
 *
 * Fetched logs are grouped by container, because lines carry no timestamp to merge them by.
 * Streamed lines appear in the order they arrive. Only the newest [MAX_LOG_LINES] are kept.
 * A lost network ends a stream, and when it returns, logs that were on screen are read again.
 */
class LogReader @AssistedInject constructor(
    @Assisted private val scope: CoroutineScope,
    @Assisted private val sources: LogSources,
    private val activeCluster: ActiveCluster,
    private val getPodLogs: GetPodLogsUseCase,
    private val streamPodLogs: StreamPodLogsUseCase,
    observeLogPasteSettings: ObserveLogPasteSettingsUseCase,
    networkMonitor: NetworkMonitor,
    private val uploadLogs: UploadLogsUseCase,
    private val dispatcherProvider: DispatcherProvider,
) {

    @AssistedFactory
    fun interface Factory {
        fun create(scope: CoroutineScope, sources: LogSources): LogReader
    }

    private val _state = MutableStateFlow(LogsUiState())
    val state: StateFlow<LogsUiState> = _state.asStateFlow()

    private val _uploads = Channel<Result<String>>(Channel.BUFFERED)

    /** How each upload ended: with its link, or with the reason there is none. */
    val uploads: Flow<Result<String>> = _uploads.receiveAsFlow()

    /** The running fetch or stream; starting either one replaces it. */
    private var readJob: Job? = null
    private var isOnline = true
    private var shouldResumeWhenShown = false

    init {
        scope.launch(dispatcherProvider.main) {
            observeLogPasteSettings().collect { settings ->
                _state.update { it.copy(pasteProvider = settings.selected) }
            }
        }
        scope.launch(dispatcherProvider.main) {
            activeCluster.state.collect { active ->
                _state.update { it.copy(isConnected = active.isReachable) }
            }
        }
        scope.launch(dispatcherProvider.main) { networkMonitor.isOnline.collect(::onNetwork) }
    }

    fun onAction(action: LogsUiAction) {
        when (action) {
            is LogsUiAction.Fetch -> fetch(action.shouldFetchAll)
            is LogsUiAction.FetchPrevious -> fetch(all = true, previous = true)
            is LogsUiAction.ToggleStream ->
                if (_state.value.isStreaming) stopStreaming() else startStreaming()

            is LogsUiAction.Clear -> clear()
            is LogsUiAction.Upload -> upload(action.provider, action.text)
        }
    }

    /** Fetches, unless there is something to show already. */
    fun open() {
        val current = _state.value
        if (current.lines.isEmpty() && !current.isLoading && !current.isStreaming) fetch()
    }

    /** Reopens a live stream for the containers wanted now, or drops the lines of the old ones. */
    fun sourcesChanged() = if (_state.value.isStreaming) startStreaming() else clear()

    /** Closes a live stream while the screen is hidden; [resume] reopens it. */
    fun pause() {
        if (!_state.value.isStreaming) return
        stopStreaming()
        shouldResumeWhenShown = true
    }

    fun resume() {
        if (shouldResumeWhenShown && isOnline) startStreaming()
        shouldResumeWhenShown = false
    }

    private fun onNetwork(online: Boolean) {
        val hasReturned = online && !isOnline
        isOnline = online
        val current = _state.value
        if (!online && current.isStreaming) {
            stopStreaming()
            addNotice(uiText(R.string.logs_network_disconnected_log_stream_stopped))
        }
        val isInUse = current.isLoading || current.lines.isNotEmpty() || current.notices.isNotEmpty()
        if (hasReturned && isInUse) fetch()
    }

    private fun fetch(all: Boolean = false, previous: Boolean = false) {
        readJob?.cancel()
        _state.update { it.copy(notices = emptyList(), isLoading = true, isStreaming = false) }
        readJob = scope.launch(dispatcherProvider.main) {
            val clusterId = activeCluster.id()
            val found = findSources(clusterId)
            val tail = tailFor(found, all)
            val logs = found
                .map { async { getPodLogs(clusterId, it.container, tail, previous) } }
                .awaitAll()
            val lines = found.zip(logs).flatMap { (source, log) ->
                log.onError { addNotice(uiText(R.string.logs_error_reading_logs_untagged, source.tag, it.message)) }
                    .getOrNull().orEmpty()
                    .lines()
                    .dropLastWhile { it.isEmpty() }
                    .map { source.tag + it }
            }
            _state.update {
                it.copy(
                    lines = lines.takeLast(MAX_LOG_LINES),
                    firstLineNumber = 1,
                    isLoading = false,
                )
            }
            if (previous && lines.isNotEmpty()) addNotice(uiText(R.string.logs_from_before_the_last_restart))
        }
    }

    // shortcut: pods created after the stream starts are not followed, re-list pods when a
    // stream ends if watching a rollout without restarting the stream matters.
    private fun startStreaming() {
        readJob?.cancel()
        _state.update { it.emptied().copy(isStreaming = true) }
        readJob = scope.launch(dispatcherProvider.main) {
            val clusterId = activeCluster.id()
            val found = findSources(clusterId)
            val tail = tailFor(found, all = false)
            found.map { follow(clusterId, it, tail) }
                .merge()
                .batched(LOG_BATCH_WINDOW_MS)
                .collect(::append)
            _state.update { it.copy(isStreaming = false) }
        }
    }

    private fun stopStreaming() {
        readJob?.cancel()
        _state.update { it.copy(isStreaming = false) }
    }

    private fun follow(clusterId: String?, source: LogSource, tail: Long): Flow<String> =
        streamPodLogs(clusterId, source.container, tail)
            .map { source.tag + it }
            .onCompletion { cause -> if (cause == null) addNotice(uiText(R.string.logs_log_stream_ended, source.tag)) }
            .catch { addNotice(uiText(R.string.logs_log_stream_closed, source.tag, it.message.orEmpty())) }

    private suspend fun findSources(clusterId: String?): List<LogSource> =
        sources.find(clusterId)
            .onSuccess { if (it.isEmpty()) addNotice(uiText(R.string.logs_there_are_no_pods_to)) }
            .onError { addNotice(uiText(R.string.logs_error_reading_logs, it.message)) }
            .getOrNull().orEmpty()

    /** Lines to ask of each container, so that together they fit the view and none is pushed out. */
    private fun tailFor(sources: List<LogSource>, all: Boolean): Long {
        val share = (MAX_LOG_LINES / sources.size.coerceAtLeast(1)).coerceAtLeast(1).toLong()
        return if (all) share else share.coerceAtMost(DEFAULT_TAIL_LINES)
    }

    private fun append(lines: List<String>) = _state.update {
        val kept = it.lines.appendCapped(lines)
        val dropped = it.lines.size + lines.size - kept.size
        it.copy(lines = kept, firstLineNumber = it.firstLineNumber + dropped)
    }

    private fun addNotice(text: UiText) = _state.update { it.copy(notices = it.notices + text) }

    /** Empties the view. A live stream goes on; a fetch still running is dropped. */
    private fun clear() {
        if (!_state.value.isStreaming) readJob?.cancel()
        _state.update { it.emptied() }
    }

    /** Sends what the confirmation showed, not whatever has streamed in since. */
    private fun upload(provider: LogPasteProvider, text: String) {
        scope.launch(dispatcherProvider.main) { _uploads.send(uploadLogs(provider, text)) }
    }
}

/** Upper bound for the log view, so a long stream cannot grow without limit. */
internal const val MAX_LOG_LINES = 5_000

private const val DEFAULT_TAIL_LINES = 250L
private const val LOG_BATCH_WINDOW_MS = 100L

private fun LogsUiState.emptied() =
    copy(lines = emptyList(), firstLineNumber = 1, notices = emptyList(), isLoading = false)

/** Appends [lines], dropping the oldest lines beyond [MAX_LOG_LINES]. */
private fun List<String>.appendCapped(lines: List<String>): List<String> {
    val overflow = size + lines.size - MAX_LOG_LINES
    return when {
        overflow <= 0 -> this + lines
        overflow >= size -> lines.takeLast(MAX_LOG_LINES)
        else -> drop(overflow) + lines
    }
}
