package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ButtonTooltip
import dev.hridaya.kubenexus.presentation.common.components.OverflowItem
import dev.hridaya.kubenexus.presentation.common.components.ToolbarOverflowMenu
import dev.hridaya.kubenexus.ui.icons.AppIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TerminalToolbar(
    isActive: Boolean,
    canAttach: Boolean,
    onAttach: () -> Unit,
    onDisconnect: () -> Unit,
    onShowKeyboard: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connectLabel = stringResource(if (isActive) R.string.pods_disconnect else R.string.pods_attach)
    HorizontalFloatingToolbar(expanded = true, modifier = modifier) {
        ButtonTooltip(connectLabel) {
            FilledIconButton(
                onClick = if (isActive) onDisconnect else onAttach,
                enabled = isActive || canAttach,
                colors = if (isActive) {
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    IconButtonDefaults.filledIconButtonColors()
                },
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = if (isActive) AppIcons.Outlined.Stop else AppIcons.Outlined.PlayArrow,
                    contentDescription = connectLabel,
                )
            }
        }
        ButtonTooltip(stringResource(R.string.pods_show_keyboard)) {
            IconButton(
                onClick = onShowKeyboard,
                enabled = isActive,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(AppIcons.Outlined.Keyboard, contentDescription = stringResource(R.string.pods_show_keyboard))
            }
        }
        ButtonTooltip(stringResource(R.string.common_copy)) {
            IconButton(onClick = onCopy, shapes = IconButtonDefaults.shapes()) {
                Icon(AppIcons.Outlined.ContentCopy, contentDescription = stringResource(R.string.common_copy))
            }
        }
        ButtonTooltip(stringResource(R.string.pods_paste)) {
            IconButton(onClick = onPaste, enabled = isActive, shapes = IconButtonDefaults.shapes()) {
                Icon(AppIcons.Outlined.ContentPaste, contentDescription = stringResource(R.string.pods_paste))
            }
        }
        ToolbarOverflowMenu(
            contentDescription = stringResource(R.string.pods_more_terminal_options),
            items = listOf(
                OverflowItem(stringResource(R.string.pods_select_all), AppIcons.Outlined.SelectAll, onSelectAll),
                OverflowItem(stringResource(R.string.common_clear), AppIcons.Outlined.Clear, onClear),
            ),
        )
    }
}
