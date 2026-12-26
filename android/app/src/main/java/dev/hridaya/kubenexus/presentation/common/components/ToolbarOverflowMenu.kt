package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** The "more" button of a floating toolbar, with its menu. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ToolbarOverflowMenu(items: List<OverflowItem>, contentDescription: String) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        ButtonTooltip(contentDescription) {
            IconButton(onClick = { isMenuOpen = true }, shapes = IconButtonDefaults.shapes()) {
                Icon(AppIcons.Outlined.MoreVert, contentDescription = contentDescription)
            }
        }
        OverflowMenu(expanded = isMenuOpen, onDismiss = { isMenuOpen = false }, items = items)
    }
}

internal data class OverflowItem(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val isEnabled: Boolean = true,
    val isDestructive: Boolean = false,
)

/** The menu that belongs to the box around it, open while [expanded]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OverflowMenu(expanded: Boolean, onDismiss: () -> Unit, items: List<OverflowItem>) {
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
            items.forEachIndexed { index, item ->
                val tint = if (item.isDestructive) MaterialTheme.colorScheme.error else Color.Unspecified
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(index, items.size).shape,
                    text = { Text(item.label, color = tint) },
                    leadingIcon = {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = tint.takeOrElse { LocalContentColor.current },
                        )
                    },
                    enabled = item.isEnabled,
                    onClick = {
                        onDismiss()
                        item.onClick()
                    },
                )
            }
        }
    }
}
