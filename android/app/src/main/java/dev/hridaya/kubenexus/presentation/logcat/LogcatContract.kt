package dev.hridaya.kubenexus.presentation.logcat

import dev.hridaya.kubenexus.domain.logcat.LogLevel
import dev.hridaya.kubenexus.domain.logcat.LogcatEntry
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.presentation.common.UiText

data class LogcatUiState(
    val logs: List<LogcatEntry> = emptyList(),
    val filteredLogs: List<LogcatEntry> = emptyList(),
    val searchQuery: String = "",
    val selectedLogLevel: LogLevel? = null,
    val isAutoScrolling: Boolean = true,
    val isPaused: Boolean = false,
    val isLoading: Boolean = true,
    val isSearchExpanded: Boolean = false,
    val levelCounts: Map<LogLevel, Int> = emptyMap(),
    val pasteProvider: LogPasteProvider = LogPasteProvider.DEFAULT,
    /** What is awaiting confirmation to be uploaded, or null. */
    val pendingUpload: String? = null,
)

sealed interface LogcatUiAction {
    data class UpdateSearchQuery(val query: String) : LogcatUiAction
    data class SelectLogLevel(val level: LogLevel?) : LogcatUiAction
    data object ToggleAutoScroll : LogcatUiAction
    data object TogglePause : LogcatUiAction
    data object ToggleSearch : LogcatUiAction
    data object ClearLogs : LogcatUiAction
    data object RefreshLogs : LogcatUiAction
    data object ShareLogs : LogcatUiAction
    data object CopyLogs : LogcatUiAction
    data object PrepareUpload : LogcatUiAction
    data object DismissUpload : LogcatUiAction
    data object ConfirmUpload : LogcatUiAction
    data class CopyLogEntry(val entry: LogcatEntry) : LogcatUiAction
}

sealed interface LogcatUiEffect {
    data class ShowMessage(val message: UiText) : LogcatUiEffect
    data class ShareText(val text: String) : LogcatUiEffect
    data class CopyToClipboard(val text: String, val label: UiText) : LogcatUiEffect
}
