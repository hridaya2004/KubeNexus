package dev.hridaya.kubenexus.presentation.logcat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.domain.logcat.ClearLogcatUseCase
import dev.hridaya.kubenexus.domain.logcat.DumpLogcatUseCase
import dev.hridaya.kubenexus.domain.logcat.GetLogcatStreamUseCase
import dev.hridaya.kubenexus.domain.logcat.LogLevel
import dev.hridaya.kubenexus.domain.logcat.LogcatEntry
import dev.hridaya.kubenexus.domain.logs.ObserveLogPasteSettingsUseCase
import dev.hridaya.kubenexus.domain.logs.UploadLogsUseCase
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import java.util.Date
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
import kotlinx.coroutines.withContext

@HiltViewModel
class LogcatViewModel @Inject constructor(
    private val getLogcatStream: GetLogcatStreamUseCase,
    private val dumpLogcat: DumpLogcatUseCase,
    private val clearLogcat: ClearLogcatUseCase,
    observeLogPasteSettings: ObserveLogPasteSettingsUseCase,
    private val uploadLogs: UploadLogsUseCase,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LogcatUiState())
    val uiState: StateFlow<LogcatUiState> = _uiState.asStateFlow()

    private val _effects = Channel<LogcatUiEffect>(Channel.BUFFERED)
    val effects: Flow<LogcatUiEffect> = _effects.receiveAsFlow()

    private var logStreamJob: Job? = null

    init {
        startLogStream()
        viewModelScope.launch {
            observeLogPasteSettings().collect { settings ->
                _uiState.update { it.copy(pasteProvider = settings.selected) }
            }
        }
    }

    fun onAction(action: LogcatUiAction) {
        when (action) {
            is LogcatUiAction.UpdateSearchQuery -> updateFilter { it.copy(searchQuery = action.query) }
            is LogcatUiAction.SelectLogLevel -> updateFilter { it.copy(selectedLogLevel = action.level) }
            is LogcatUiAction.ToggleSearch -> updateFilter {
                val isExpanded = !it.isSearchExpanded
                it.copy(
                    isSearchExpanded = isExpanded,
                    searchQuery = if (isExpanded) it.searchQuery else "",
                )
            }

            is LogcatUiAction.ToggleAutoScroll -> _uiState.update { it.copy(isAutoScrolling = !it.isAutoScrolling) }
            is LogcatUiAction.TogglePause -> togglePause()
            is LogcatUiAction.ClearLogs -> clearLogs()
            is LogcatUiAction.RefreshLogs -> refreshLogs()
            is LogcatUiAction.ShareLogs -> withShownLogs(orElse = uiText(R.string.logcat_no_logs_to_share)) {
                _effects.send(LogcatUiEffect.ShareText(it))
            }

            is LogcatUiAction.CopyLogs -> withShownLogs(orElse = uiText(R.string.logcat_no_logs_to_copy)) {
                copy(it, uiText(R.string.logcat_kubenexus_logcat))
            }

            is LogcatUiAction.CopyLogEntry ->
                viewModelScope.launch { copy(action.entry.raw, uiText(R.string.logcat_log_entry)) }

            is LogcatUiAction.PrepareUpload -> withShownLogs(
                orElse = uiText(R.string.logcat_no_logs_to_upload),
            ) { text ->
                _uiState.update { it.copy(pendingUpload = text) }
            }

            is LogcatUiAction.DismissUpload -> _uiState.update { it.copy(pendingUpload = null) }
            is LogcatUiAction.ConfirmUpload -> upload()
        }
    }

    /** Applies [change] to the filter and picks the lines again. */
    private fun updateFilter(change: (LogcatUiState) -> LogcatUiState) = _uiState.update {
        val state = change(it)
        state.copy(filteredLogs = applyFilter(state.logs, state.searchQuery, state.selectedLogLevel))
    }

    private fun togglePause() {
        _uiState.update { it.copy(isPaused = !it.isPaused) }
        if (_uiState.value.isPaused) logStreamJob?.cancel() else startLogStream()
    }

    private fun clearLogs() {
        viewModelScope.launch {
            // The stream keeps its own rolling buffer and would re-send the old lines
            // with the next new one, so it is stopped and started afresh around the clear.
            logStreamJob?.cancel()
            val message = when (clearLogcat()) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            logs = emptyList(),
                            filteredLogs = emptyList(),
                            levelCounts = emptyMap(),
                        )
                    }
                    uiText(R.string.logcat_logs_cleared)
                }

                is Result.Error -> uiText(R.string.logcat_couldnt_clear_the_logs)
            }
            if (!_uiState.value.isPaused) startLogStream()
            showMessage(message)
        }
    }

    private fun refreshLogs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = dumpLogcat(MAX_LINES)) {
                is Result.Success -> updateLogsInternal(result.data)
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    showMessage(uiText(R.string.logcat_couldnt_refresh_your_logs))
                }
            }
        }
    }

    /** Gives the lines on screen to [export] as one text, or shows [orElse] when there are none. */
    private fun withShownLogs(orElse: UiText, export: suspend (String) -> Unit) {
        viewModelScope.launch {
            val logs = _uiState.value.filteredLogs
            if (logs.isEmpty()) showMessage(orElse) else export(buildFormattedLogText(logs))
        }
    }

    private suspend fun copy(text: String, label: UiText) {
        val sanitized = withContext(dispatcherProvider.default) { LogSanitizer.sanitize(text) }
        _effects.send(LogcatUiEffect.CopyToClipboard(sanitized, label))
    }

    private fun upload() {
        val state = _uiState.value
        val text = state.pendingUpload ?: return
        _uiState.update { it.copy(pendingUpload = null) }
        viewModelScope.launch {
            when (val result = uploadLogs(state.pasteProvider, text)) {
                is Result.Success -> {
                    _effects.send(LogcatUiEffect.CopyToClipboard(result.data, uiText(R.string.logcat_log_link)))
                    showMessage(uiText(R.string.common_uploaded_link_copied, result.data))
                }

                is Result.Error -> showMessage(uiText(R.string.logcat_upload_failed_named, result.error.message))
            }
        }
    }

    private suspend fun showMessage(message: UiText) =
        _effects.send(LogcatUiEffect.ShowMessage(message))

    private fun startLogStream() {
        logStreamJob?.cancel()
        logStreamJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            getLogcatStream(maxBufferSize = MAX_LINES).collect { newLogs ->
                updateLogsInternal(newLogs)
            }
        }
    }

    private suspend fun updateLogsInternal(newLogs: List<LogcatEntry>) =
        withContext(dispatcherProvider.default) {
            val currentQuery = _uiState.value.searchQuery
            val currentLevel = _uiState.value.selectedLogLevel
            val counts = computeCounts(newLogs)
            val filtered = applyFilter(newLogs, currentQuery, currentLevel)

            _uiState.update { state ->
                // The filter may have changed while this one was computed.
                val isFilterUnchanged =
                    state.searchQuery == currentQuery && state.selectedLogLevel == currentLevel
                state.copy(
                    logs = newLogs,
                    filteredLogs = if (isFilterUnchanged) {
                        filtered
                    } else {
                        applyFilter(
                            newLogs,
                            state.searchQuery,
                            state.selectedLogLevel,
                        )
                    },
                    levelCounts = counts,
                    isLoading = false,
                )
            }
        }

    private fun applyFilter(
        logs: List<LogcatEntry>,
        query: String,
        level: LogLevel?,
    ): List<LogcatEntry> {
        val trimmedQuery = query.trim()
        return logs.filter { entry ->
            val matchesLevel =
                level == null || entry.level == level ||
                    (level != LogLevel.UNKNOWN && entry.level.priority >= level.priority)
            val matchesQuery = trimmedQuery.isEmpty() ||
                entry.tag.contains(trimmedQuery, ignoreCase = true) ||
                entry.message.contains(trimmedQuery, ignoreCase = true) ||
                entry.raw.contains(trimmedQuery, ignoreCase = true)
            matchesLevel && matchesQuery
        }
    }

    private fun computeCounts(logs: List<LogcatEntry>): Map<LogLevel, Int> {
        val counts = mutableMapOf<LogLevel, Int>()
        for (entry in logs) {
            counts[entry.level] = (counts[entry.level] ?: 0) + 1
        }
        return counts
    }

    private fun buildFormattedLogText(logs: List<LogcatEntry>): String = buildString {
        appendLine("=== KubeNexus Logcat Export (${logs.size} entries) ===")
        appendLine("Timestamp: ${Date()}")
        appendLine()
        for (entry in logs) {
            appendLine(entry.raw)
        }
    }

    private companion object {
        const val MAX_LINES = 2000
    }
}
