package dev.hridaya.kubenexus.presentation.logcat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.logcat.LogcatUiAction
import dev.hridaya.kubenexus.presentation.logcat.LogcatUiState
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun LogcatTopBar(
    uiState: LogcatUiState,
    wrapLines: Boolean,
    onToggleWrapLines: () -> Unit,
    onAction: (LogcatUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        TopAppBar(
            title = { Text(text = stringResource(R.string.common_logcat)) },
            navigationIcon = {
                IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = AppIcons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            actions = {
                IconToggleButton(
                    checked = uiState.isSearchExpanded,
                    onCheckedChange = { onAction(LogcatUiAction.ToggleSearch) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.iconToggleButtonColors(),
                ) {
                    Icon(
                        imageVector = if (uiState.isSearchExpanded) AppIcons.Outlined.Close else AppIcons.Outlined.Search,
                        contentDescription = stringResource(R.string.common_search),
                    )
                }
                IconToggleButton(
                    checked = wrapLines,
                    onCheckedChange = { onToggleWrapLines() },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.iconToggleButtonColors(),
                ) {
                    Icon(
                        imageVector = AppIcons.AutoMirrored.Outlined.WrapText,
                        contentDescription = stringResource(R.string.common_wrap_lines),
                    )
                }
                IconToggleButton(
                    checked = uiState.isPaused,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAction(LogcatUiAction.TogglePause)
                    },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.iconToggleButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = if (uiState.isPaused) AppIcons.Outlined.PlayArrow else AppIcons.Outlined.Pause,
                        contentDescription = stringResource(
                            if (uiState.isPaused) R.string.logcat_resume else R.string.logcat_pause,
                        ),
                    )
                }
                LogcatOverflowMenu(
                    onCopyLogs = { onAction(LogcatUiAction.CopyLogs) },
                    onShareLogs = { onAction(LogcatUiAction.ShareLogs) },
                    onUploadLogs = { onAction(LogcatUiAction.PrepareUpload) },
                    onRefreshLogs = { onAction(LogcatUiAction.RefreshLogs) },
                    onClearLogs = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAction(LogcatUiAction.ClearLogs)
                    },
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
            ),
        )

        LogcatSearchBar(
            isExpanded = uiState.isSearchExpanded,
            searchQuery = uiState.searchQuery,
            onQueryChange = { newSearchQuery ->
                onAction(LogcatUiAction.UpdateSearchQuery(newSearchQuery))
            },
        )

        LogLevelFilterChipsRow(
            selectedLogLevel = uiState.selectedLogLevel,
            logCount = uiState.logs.size,
            levelCounts = uiState.levelCounts,
            onSelectLogLevel = { level ->
                onAction(LogcatUiAction.SelectLogLevel(level))
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LogcatTopBarPreview() {
    KubeNexusTheme {
        LogcatTopBar(
            uiState = LogcatUiState(),
            wrapLines = true,
            onToggleWrapLines = {},
            onAction = {},
            onNavigateBack = {},
        )
    }
}
