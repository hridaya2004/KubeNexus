package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ButtonTooltip
import dev.hridaya.kubenexus.presentation.resources.list.ResourceSort
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** The button that says how a list is sorted, with the [options] to sort it by. */
@Composable
internal fun ResourceSortMenu(
    options: List<ResourceSort>,
    selected: ResourceSort,
    onSelect: (ResourceSort) -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.resources_sort_named, stringResource(selected.label))
    Box {
        ButtonTooltip(label, isInAppBar = true) {
            IconButton(onClick = { isMenuOpen = true }, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = AppIcons.Outlined.SwapVert,
                    contentDescription = label,
                )
            }
        }
        DropdownMenuPopup(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                options.forEachIndexed { index, sort ->
                    SelectableDropdownMenuItem(
                        shapes = MenuDefaults.itemShape(index, options.size),
                        text = { Text(stringResource(sort.label)) },
                        selected = sort == selected,
                        selectedLeadingIcon = {
                            Icon(
                                imageVector = AppIcons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                            )
                        },
                        onClick = {
                            isMenuOpen = false
                            onSelect(sort)
                        },
                    )
                }
            }
        }
    }
}
