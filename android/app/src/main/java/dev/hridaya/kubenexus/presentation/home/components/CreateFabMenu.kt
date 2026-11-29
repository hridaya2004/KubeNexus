package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation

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
    HandleBack(enabled = expanded) { onExpandedChange(false) }

    val items = creatableResources.filter { it.creatable }.map { presentation ->
        MenuEntry("Add ${presentation.singularTitle}", presentation.icon) {
            onAddResourceClick(
                presentation
            )
        }
    } + MenuEntry("Add Cluster", Icons.Outlined.CloudQueue, onAddClusterClick)

    val windowHeight = LocalConfiguration.current.screenHeightDp.dp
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
                modifier = Modifier
                    .semantics {
                        traversalIndex = -1f
                        contentDescription = "Toggle menu"
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                    .animateFloatingActionButton(
                        visible = visible || expanded,
                        alignment = Alignment.BottomEnd,
                    ),
            ) {
                Icon(
                    imageVector = if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.animateIcon({ checkedProgress }),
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
        modifier = modifier
            .padding(16.dp)
            .animateFloatingActionButton(
                visible = visible,
                alignment = Alignment.BottomEnd,
            ),
    ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = "Create")
    }

    if (expanded) {
        ModalBottomSheet(onDismissRequest = { onExpandedChange(false) }) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding(),
            ) {
                items.forEach { item ->
                    ListItem(
                        leadingContent = { Icon(item.icon, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            onExpandedChange(false)
                            item.onClick()
                        },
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
