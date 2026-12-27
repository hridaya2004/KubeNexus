package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.StatusColors
import dev.hridaya.kubenexus.ui.theme.statusColors

/**
 * A health status as a shape, a colour and an icon, so it never rests on the
 * colour alone. [prominent] is for a page's [HeroCard]: solid, and turning once on first load if
 * the thing is alive, and morphing when the status changes. [label] is what a screen reader says; null when the text beside it already
 * says it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatusShape(
    tone: StatusTone,
    label: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    prominent: Boolean = false,
) {
    val shape = if (prominent) morphingShape(tone.polygon) else tone.polygon.toShape()
    // The pale containers all but vanish on a light page.
    val isSolid = prominent || MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val toneColors = if (isSolid) tone.solidColors(MaterialTheme.colorScheme, statusColors) else tone.containerColors()
    val colors = if (prominent) toneColors.fading() else toneColors
    val turn = rememberFirstLoadTurn(
        ready = prominent && (tone == StatusTone.Healthy || tone == StatusTone.Pending),
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { if (label != null) contentDescription = label },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { rotationZ = turn() }
                .background(colors.container, shape),
        )
        Icon(
            imageVector = tone.icon,
            contentDescription = null,
            tint = colors.content,
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal val StatusTone.polygon: RoundedPolygon
    get() = when (this) {
        StatusTone.Healthy -> MaterialShapes.Cookie9Sided
        StatusTone.Pending, StatusTone.Warning -> MaterialShapes.Pentagon
        StatusTone.Completed -> MaterialShapes.Cookie4Sided
        StatusTone.Failed -> MaterialShapes.SoftBurst
        StatusTone.Unknown -> MaterialShapes.Gem
    }

private val StatusTone.icon: ImageVector
    get() = when (this) {
        StatusTone.Healthy, StatusTone.Completed -> AppIcons.Filled.Check
        StatusTone.Pending -> AppIcons.Outlined.Schedule
        StatusTone.Warning -> AppIcons.Outlined.WarningAmber
        StatusTone.Failed -> AppIcons.Filled.Close
        StatusTone.Unknown -> AppIcons.Filled.Remove
    }

@Composable
private fun StatusTone.containerColors(): TileColors {
    val scheme = MaterialTheme.colorScheme
    return when (this) {
        StatusTone.Healthy -> TileColors(
            statusColors.successContainer,
            statusColors.onSuccessContainer,
        )

        StatusTone.Pending, StatusTone.Warning ->
            TileColors(statusColors.warningContainer, statusColors.onWarningContainer)

        StatusTone.Completed -> TileColors(scheme.secondaryContainer, scheme.onSecondaryContainer)
        StatusTone.Failed -> TileColors(scheme.errorContainer, scheme.onErrorContainer)
        StatusTone.Unknown -> TileColors(scheme.surfaceContainerHighest, scheme.onSurface)
    }
}

internal fun StatusTone.solidColors(scheme: ColorScheme, statusColors: StatusColors): TileColors = when (this) {
    StatusTone.Healthy -> TileColors(statusColors.running, scheme.surface)
    StatusTone.Pending, StatusTone.Warning -> TileColors(statusColors.pending, scheme.surface)
    StatusTone.Completed -> TileColors(scheme.secondary, scheme.onSecondary)
    // Not the scheme's error, which is a pale pink in dark theme.
    StatusTone.Failed -> TileColors(statusColors.failed, scheme.surface)
    StatusTone.Unknown -> TileColors(scheme.onSurfaceVariant, scheme.surface)
}
