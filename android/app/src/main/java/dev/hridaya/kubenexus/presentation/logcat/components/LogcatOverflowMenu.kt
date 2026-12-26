package dev.hridaya.kubenexus.presentation.logcat.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

@Composable
fun LogcatOverflowMenu(
    onCopyLogs: () -> Unit,
    onShareLogs: () -> Unit,
    onUploadLogs: () -> Unit,
    onRefreshLogs: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(onClick = { isMenuExpanded = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(
                imageVector = AppIcons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.logcat_more_options),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenuPopup(
            expanded = isMenuExpanded,
            onDismissRequest = { isMenuExpanded = false },
        ) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(0, 5).shape,
                    text = { Text(stringResource(R.string.logcat_copy_all)) },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.ContentCopy, contentDescription = null)
                    },
                    onClick = {
                        isMenuExpanded = false
                        onCopyLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(1, 5).shape,
                    text = { Text(stringResource(R.string.logcat_share_logs)) },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.Share, contentDescription = null)
                    },
                    onClick = {
                        isMenuExpanded = false
                        onShareLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(2, 5).shape,
                    text = { Text(stringResource(R.string.common_share_as_link)) },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.CloudUpload, contentDescription = null)
                    },
                    onClick = {
                        isMenuExpanded = false
                        onUploadLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(3, 5).shape,
                    text = { Text(stringResource(R.string.logcat_refresh_dump)) },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.Refresh, contentDescription = null)
                    },
                    onClick = {
                        isMenuExpanded = false
                        onRefreshLogs()
                    },
                )
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(4, 5).shape,
                    text = { Text(stringResource(R.string.logcat_clear_logs)) },
                    leadingIcon = {
                        Icon(AppIcons.Outlined.DeleteOutline, contentDescription = null)
                    },
                    onClick = {
                        isMenuExpanded = false
                        onClearLogs()
                    },
                )
            }
        }
    }
}
