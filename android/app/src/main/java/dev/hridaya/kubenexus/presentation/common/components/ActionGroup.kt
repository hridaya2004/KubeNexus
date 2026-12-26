package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/**
 * What can be done to the object of a page, side by side. A pressed button grows into its
 * neighbours, and those that do not fit move into a menu.
 */
@Composable
internal fun ActionGroup(actions: List<OverflowItem>, modifier: Modifier = Modifier) {
    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        modifier = modifier.fillMaxWidth(),
    ) {
        actions.forEach { action ->
            customItem(
                buttonGroupContent = {
                    val interactionSource = remember { MutableInteractionSource() }
                    LargeActionButton(
                        text = action.label,
                        onClick = action.onClick,
                        icon = action.icon,
                        enabled = action.isEnabled,
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        interactionSource = interactionSource,
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(interactionSource),
                    )
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        text = { Text(action.label) },
                        enabled = action.isEnabled,
                        onClick = {
                            menuState.dismiss()
                            action.onClick()
                        },
                    )
                },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActionGroupPreview() {
    KubeNexusTheme {
        ActionGroup(
            listOf(
                OverflowItem("Scale", AppIcons.Outlined.Tune, onClick = {}),
                OverflowItem("Restart", AppIcons.Outlined.RestartAlt, onClick = {}),
            ),
        )
    }
}
