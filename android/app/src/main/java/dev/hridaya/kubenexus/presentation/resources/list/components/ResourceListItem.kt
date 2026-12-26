package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.OverflowItem
import dev.hridaya.kubenexus.presentation.common.components.OverflowMenu
import dev.hridaya.kubenexus.presentation.common.share.AppClipboard
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** One object's card, with a long-press menu of what its kind can do from the list. */
@Composable
fun ResourceListItem(
    row: ResourceRow,
    presentation: ResourcePresentation<*>,
    showNamespace: Boolean,
    shape: Shape,
    onOpen: () -> Unit,
    onOpenLogs: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    var isMenuOpen by remember { mutableStateOf(false) }
    Box(modifier) {
        ResourceCard(
            row = row,
            showNamespace = showNamespace,
            onClick = onOpen,
            onLongClick = { isMenuOpen = true },
            shape = shape,
        )
        OverflowMenu(
            expanded = isMenuOpen,
            onDismiss = { isMenuOpen = false },
            items = listOfNotNull(
                OverflowItem(
                    label = stringResource(R.string.resources_copy_name),
                    icon = AppIcons.Outlined.ContentCopy,
                    onClick = {
                        AppClipboard.copy(
                            context,
                            resources.getString(R.string.common_name),
                            row.name,
                            sensitive = false,
                        )
                    },
                ),
                OverflowItem(stringResource(R.string.common_logs), AppIcons.Outlined.Description, onOpenLogs)
                    .takeIf { presentation.hasLogs },
                OverflowItem(
                    stringResource(R.string.common_delete),
                    AppIcons.Outlined.Delete,
                    onDelete,
                    isDestructive = true,
                )
                    .takeIf { presentation.isDeletable },
            ),
        )
    }
}
