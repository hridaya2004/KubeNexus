package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/** A full-width 56dp button, for the action a page or sheet leads to. */
@Composable
fun LargeActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val height = ButtonDefaults.MediumContainerHeight
    val iconModifier = Modifier.size(ButtonDefaults.iconSizeFor(height))
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = colors,
        shapes = ButtonDefaults.shapesFor(height),
        contentPadding = ButtonDefaults.contentPaddingFor(height),
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height),
    ) {
        if (loading) {
            AppLoadingIndicator(modifier = iconModifier, color = LocalContentColor.current)
        } else if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = iconModifier)
        }
        if (loading || icon != null) {
            Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        }
        Text(text = text, style = ButtonDefaults.textStyleFor(height))
    }
}
