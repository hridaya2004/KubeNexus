package dev.hridaya.kubenexus.presentation.logs

import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.presentation.common.UiText

data class LogsUiState(
    val lines: List<String> = emptyList(),
    /** The line number of `lines[0]`; it grows as the line cap drops the oldest lines. */
    val firstLineNumber: Int = 1,
    /** What went wrong, or how a stream ended. Never part of what is copied or exported. */
    val notices: List<UiText> = emptyList(),
    val isLoading: Boolean = false,
    val isStreaming: Boolean = false,
    val isConnected: Boolean = true,
    /** Where "Share as link" uploads to. */
    val pasteProvider: LogPasteProvider = LogPasteProvider.DEFAULT,
)

sealed interface LogsUiAction {
    /** Reads the newest lines, or as many as the view can hold if [shouldFetchAll]. */
    data class Fetch(val shouldFetchAll: Boolean = false) : LogsUiAction

    /** Reads what the containers wrote before they last restarted. */
    data object FetchPrevious : LogsUiAction
    data object ToggleStream : LogsUiAction
    data object Clear : LogsUiAction
    data class Upload(val provider: LogPasteProvider, val text: String) : LogsUiAction
}
