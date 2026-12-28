package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** One of several values to choose between, in a [ChoiceRow], which shows its [icon], or a [ChoiceMenu]. */
internal class Choice<T>(val value: T, val label: String, val icon: (@Composable () -> Unit)? = null)

/** A scrolling row of [choices], which keeps the [selected] one in view. */
@Composable
internal fun <T> ChoiceRow(
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        // It may have been chosen in a menu.
        val index = choices.indexOfFirst { it.value == selected }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.scrollToItem(index)
        }
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(choices) { choice ->
            ChoiceToggleButton(
                selected = choice.value == selected,
                onClick = { onSelect(choice.value) },
                icon = choice.icon,
                label = { Text(choice.label) },
            )
        }
    }
}

/**
 * An app bar button with [choices] in its menu. A dot marks it while [isActive].
 */
@Composable
internal fun <T> ChoiceMenu(
    icon: ImageVector,
    label: String,
    choices: List<Choice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    isActive: Boolean = false,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        ButtonTooltip(label, isInAppBar = true) {
            IconButton(onClick = { isMenuOpen = true }, shapes = IconButtonDefaults.shapes()) {
                BadgedBox(badge = { if (isActive) Badge() }) {
                    Icon(imageVector = icon, contentDescription = label)
                }
            }
        }
        DropdownMenuPopup(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                choices.forEachIndexed { index, choice ->
                    SelectableDropdownMenuItem(
                        shapes = MenuDefaults.itemShape(index, choices.size),
                        text = { Text(choice.label) },
                        selected = choice.value == selected,
                        selectedLeadingIcon = {
                            Icon(
                                imageVector = AppIcons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                            )
                        },
                        onClick = {
                            isMenuOpen = false
                            onSelect(choice.value)
                        },
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ChoicePreview() {
    val choices = listOf<Choice<String?>>(
        Choice(null, "All"),
        Choice("Failed", "Failed (1)") {
            StatusShape(tone = StatusTone.Failed, label = null, size = ToggleButtonDefaults.IconSize)
        },
    )
    KubeNexusTheme {
        Column {
            ChoiceMenu(AppIcons.Outlined.FilterList, "Filter", choices, "Failed", onSelect = {}, isActive = true)
            ChoiceRow(choices, "Failed", onSelect = {})
        }
    }
}
