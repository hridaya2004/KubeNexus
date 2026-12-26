package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable

/**
 * Says what the icon-only [button] does when it is held or hovered. One in the app bar needs
 * [isInAppBar], as there is only the status bar above it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ButtonTooltip(label: String, isInAppBar: Boolean = false, button: @Composable () -> Unit) {
    val position = if (isInAppBar) TooltipAnchorPosition.Below else TooltipAnchorPosition.Above
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(position),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        content = button,
    )
}
