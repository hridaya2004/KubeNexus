package dev.hridaya.kubenexus.presentation.settings.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.CheckSwitch
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.common.components.defaultTileColors
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun PreferenceNavigationItem(
    title: String,
    onClick: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    icon: ImageVector,
    iconColors: TileColors = defaultTileColors(),
    subtitle: String? = null,
) {
    PreferenceRow(
        title = title,
        subtitle = subtitle,
        shapes = shapes,
        modifier = modifier,
        onClick = onClick,
        icon = icon,
        iconColors = iconColors,
        trailingContent = {
            Icon(
                imageVector = AppIcons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
            )
        },
    )
}

@Composable
fun PreferenceSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    PreferenceRow(
        title = title,
        subtitle = subtitle,
        shapes = shapes,
        modifier = modifier,
        onClick = { onCheckedChange(!checked) },
        enabled = enabled,
        icon = icon,
        trailingContent = { CheckSwitch(checked, onCheckedChange, enabled) },
    )
}

/** The app's name and version. */
@Composable
fun AboutHero(versionName: String, modifier: Modifier = Modifier) {
    HeroCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White),
            ) {
                // Launcher artwork keeps its outer third empty for the launcher to crop.
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.requiredSize(96.dp),
                )
            }
            Column {
                Text(text = "KubeNexus", style = MaterialTheme.typography.headlineSmallEmphasized)
                // Registered mark of LF Projects, LLC: adjectival use only, never in the product
                // name. See legal/TRADEMARK-NOTICE.md.
                Text(
                    text = stringResource(R.string.settings_client_for_kubernetes_clusters_v, versionName),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

data class ModuleInfo(
    val title: String,
    val subtitle: String,
    val version: String,
    val icon: ImageVector,
)

@Composable
fun ModuleItem(
    module: ModuleInfo,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
) {
    PreferenceRow(
        title = module.title,
        subtitle = module.subtitle,
        shapes = shapes,
        modifier = modifier,
        icon = module.icon,
        trailingContent = {
            Text(
                text = module.version,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
            )
        },
    )
}

@Composable
private fun PreferenceRow(
    title: String,
    icon: ImageVector,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    iconColors: TileColors = defaultTileColors(),
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val leadingContent: @Composable () -> Unit = {
        IconTile(
            icon = icon,
            colors = iconColors,
            interactionSource = interactionSource,
            modifier = if (enabled) Modifier else Modifier.alpha(0.38f),
        )
    }
    val supportingContent: (@Composable () -> Unit)? = subtitle?.let { { Text(it) } }
    val content: @Composable () -> Unit = { Text(title) }
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            enabled = enabled,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = segmentedListItemColors(),
            content = content,
        )
    } else {
        SegmentedListItem(
            onClick = onClick,
            interactionSource = interactionSource,
            shapes = shapes,
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            enabled = enabled,
            leadingContent = leadingContent,
            trailingContent = trailingContent,
            supportingContent = supportingContent,
            colors = segmentedListItemColors(),
            content = content,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PreferenceItemsPreview() {
    KubeNexusTheme {
        SegmentedListSection(title = "Preview") {
            PreferenceNavigationItem(
                icon = AppIcons.Outlined.BugReport,
                title = "Logcat",
                subtitle = "Inspect application logs",
                onClick = {},
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
            )
            ModuleItem(
                module = ModuleInfo(
                    title = "Android App",
                    subtitle = "dev.hridaya.kubenexus",
                    version = "abc1234",
                    icon = AppIcons.Outlined.Android,
                ),
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            )
            AboutHero(versionName = "1.0.2")
        }
    }
}
