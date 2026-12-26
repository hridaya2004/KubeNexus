package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.common.components.DetachedBottomSheet
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons

@Composable
fun CreateFabMenu(
    expanded: Boolean,
    visible: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    creatableResources: List<ResourcePresentation<*>>,
    onAddResourceClick: (ResourcePresentation<*>) -> Unit,
    onAddClusterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    HandleBack(enabled = expanded) { onExpandedChange(false) }

    val items = creatableResources.filter { it.isCreatable }.map { presentation ->
        MenuEntry(stringResource(R.string.common_add_named, presentation.singularTitle), presentation.icon) {
            onAddResourceClick(
                presentation,
            )
        }
    } + MenuEntry(stringResource(R.string.common_add_cluster), AppIcons.Outlined.CloudQueue, onAddClusterClick)

    val windowHeight =
        with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    if (MENU_ITEM_HEIGHT * items.size + MENU_RESERVED_HEIGHT > windowHeight) {
        CreateFabSheet(
            expanded = expanded,
            visible = visible,
            onExpandedChange = onExpandedChange,
            items = items,
            modifier = modifier,
        )
        return
    }

    FloatingActionButtonMenu(
        expanded = expanded,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = onExpandedChange,
                containerColor = ToggleFloatingActionButtonDefaults.containerColor(
                    initialColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .semantics {
                        traversalIndex = -1f
                        contentDescription = resources.getString(R.string.home_toggle_menu)
                        stateDescription = resources.getString(
                            if (expanded) R.string.common_expanded else R.string.common_collapsed,
                        )
                    }
                    .animateFloatingActionButton(
                        visible = visible || expanded,
                        alignment = Alignment.BottomEnd,
                    ),
            ) {
                Icon(
                    imageVector = if (checkedProgress > 0.5f) AppIcons.Filled.Close else AppIcons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.animateIcon(
                        checkedProgress = { checkedProgress },
                        color = ToggleFloatingActionButtonDefaults.iconColor(
                            initialColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ),
                )
            }
        },
    ) {
        items.forEach { item ->
            FloatingActionButtonMenuItem(
                onClick = {
                    onExpandedChange(false)
                    item.onClick()
                },
                text = { Text(item.label) },
                icon = { Icon(item.icon, contentDescription = null) },
            )
        }
    }
}

/**
 * Stands in for the menu on windows too short to stack every entry, since the menu does not
 * scroll and would clip its top and slide its last entry under the button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateFabSheet(
    expanded: Boolean,
    visible: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MenuEntry>,
    modifier: Modifier = Modifier,
) {
    FloatingActionButton(
        onClick = { onExpandedChange(true) },
        containerColor = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(16.dp)
            .animateFloatingActionButton(
                visible = visible,
                alignment = Alignment.BottomEnd,
            ),
    ) {
        Icon(imageVector = AppIcons.Filled.Add, contentDescription = stringResource(R.string.common_create))
    }

    if (expanded) {
        DetachedBottomSheet(
            onDismissRequest = { onExpandedChange(false) },
            // The screen dims itself while the menu is open.
            scrimColor = Color.Transparent,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                items.forEachIndexed { index, item ->
                    SegmentedListItem(
                        onClick = {
                            onExpandedChange(false)
                            item.onClick()
                        },
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = items.size,
                        ),
                        colors = segmentedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                        leadingContent = { Icon(item.icon, contentDescription = null) },
                    ) {
                        Text(item.label)
                    }
                }
            }
        }
    }
}

private val MENU_ITEM_HEIGHT = 64.dp
private val MENU_RESERVED_HEIGHT = 240.dp

private data class MenuEntry(val label: String, val icon: ImageVector, val onClick: () -> Unit)
