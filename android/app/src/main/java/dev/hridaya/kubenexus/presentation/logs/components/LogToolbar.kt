package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ButtonTooltip
import dev.hridaya.kubenexus.presentation.common.components.OverflowItem
import dev.hridaya.kubenexus.presentation.common.components.ToolbarOverflowMenu
import dev.hridaya.kubenexus.presentation.logs.LogsUiAction
import dev.hridaya.kubenexus.presentation.logs.LogsUiState
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** How the lines are shown, which the toolbar switches. */
@Stable
internal class LogDisplay(showsSearch: Boolean = false, shouldWrapLines: Boolean = true) {
    var showsSearch by mutableStateOf(showsSearch)
    var shouldWrapLines by mutableStateOf(shouldWrapLines)

    companion object {
        val Saver = listSaver<LogDisplay, Boolean>(
            save = { listOf(it.showsSearch, it.shouldWrapLines) },
            restore = { (showsSearch, shouldWrapLines) -> LogDisplay(showsSearch, shouldWrapLines) },
        )
    }
}

internal enum class LogExport { COPY, FILE, LINK }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LogToolbar(
    state: LogsUiState,
    display: LogDisplay,
    onAction: (LogsUiAction) -> Unit,
    onExport: (LogExport) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canFetch = state.isConnected && !state.isLoading && !state.isStreaming
    val streamLabel =
        stringResource(if (state.isStreaming) R.string.logs_stop_stream else R.string.logs_stream_logs)

    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        ButtonTooltip(streamLabel) {
            FilledIconButton(
                onClick = { onAction(LogsUiAction.ToggleStream) },
                enabled = state.isConnected && !state.isLoading,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = if (state.isStreaming) AppIcons.Outlined.Stop else AppIcons.Outlined.PlayArrow,
                    contentDescription = streamLabel,
                )
            }
        }
        ButtonTooltip(stringResource(R.string.logs_fetch_logs)) {
            IconButton(
                onClick = { onAction(LogsUiAction.Fetch()) },
                enabled = canFetch,
                shapes = IconButtonDefaults.shapes(),
            ) {
                if (state.isLoading) {
                    AppLoadingIndicator(
                        modifier = Modifier.size(24.dp),
                        color = LocalContentColor.current,
                    )
                } else {
                    Icon(AppIcons.Outlined.Description, contentDescription = stringResource(R.string.logs_fetch_logs))
                }
            }
        }
        ButtonTooltip(stringResource(R.string.common_search)) {
            IconToggleButton(
                checked = display.showsSearch,
                onCheckedChange = { display.showsSearch = it },
                shapes = IconButtonDefaults.toggleableShapes(),
            ) {
                Icon(AppIcons.Outlined.Search, contentDescription = stringResource(R.string.common_search))
            }
        }
        ButtonTooltip(stringResource(R.string.common_wrap_lines)) {
            IconToggleButton(
                checked = display.shouldWrapLines,
                onCheckedChange = { display.shouldWrapLines = it },
                shapes = IconButtonDefaults.toggleableShapes(),
            ) {
                Icon(
                    AppIcons.AutoMirrored.Outlined.WrapText,
                    contentDescription = stringResource(R.string.common_wrap_lines),
                )
            }
        }
        ToolbarOverflowMenu(
            contentDescription = stringResource(R.string.logs_more_log_options),
            items = listOf(
                OverflowItem(
                    label = stringResource(R.string.logs_fetch_all_logs),
                    icon = AppIcons.Outlined.Description,
                    onClick = { onAction(LogsUiAction.Fetch(shouldFetchAll = true)) },
                    isEnabled = canFetch,
                ),
                OverflowItem(
                    label = stringResource(R.string.logs_fetch_previous_logs),
                    icon = AppIcons.Outlined.History,
                    onClick = { onAction(LogsUiAction.FetchPrevious) },
                    isEnabled = canFetch,
                ),
                OverflowItem(
                    stringResource(R.string.logs_copy_all),
                    AppIcons.Outlined.ContentCopy,
                    { onExport(LogExport.COPY) },
                ),
                OverflowItem(
                    stringResource(R.string.logs_export_as_file),
                    AppIcons.Outlined.FileDownload,
                    { onExport(LogExport.FILE) },
                ),
                OverflowItem(
                    stringResource(R.string.common_share_as_link),
                    AppIcons.Outlined.CloudUpload,
                    { onExport(LogExport.LINK) },
                ),
                OverflowItem(
                    stringResource(R.string.common_clear),
                    AppIcons.Outlined.Clear,
                    { onAction(LogsUiAction.Clear) },
                ),
            ),
        )
    }
}
