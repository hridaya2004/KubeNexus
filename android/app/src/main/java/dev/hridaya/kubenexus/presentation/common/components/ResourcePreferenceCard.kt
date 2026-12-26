package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ResourcePreferenceCard(
    title: String,
    subtitle: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector = AppIcons.AutoMirrored.Filled.KeyboardArrowRight,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: ListItemColors = segmentedListItemColors(),
) {
    val interactionSource = remember { MutableInteractionSource() }
    SegmentedListItem(
        onClick = onClick,
        interactionSource = interactionSource,
        enabled = enabled,
        shapes = shapes,
        modifier = modifier,
        colors = colors,
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = leading ?: {
            // Keeps the text of a child row under its parent's title.
            if (icon != null) {
                IconTile(icon, interactionSource = interactionSource)
            } else {
                Spacer(Modifier.size(40.dp))
            }
        },
        supportingContent = subtitle.takeIf { it.isNotBlank() }?.let { text ->
            {
                Column {
                    Text(text = text, style = MaterialTheme.typography.bodyMedium)
                    footer?.invoke()
                }
            }
        },
        trailingContent = trailing ?: {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
            )
        },
        onLongClick = onLongClick,
        onLongClickLabel = onLongClickLabel,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ResourcePreferenceCardPreview() {
    KubeNexusTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            ResourcePreferenceCard(
                title = "Deployments",
                subtitle = "Manage replica sets and rollout status",
                icon = AppIcons.Outlined.Layers,
                onClick = {},
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            )
        }
    }
}
