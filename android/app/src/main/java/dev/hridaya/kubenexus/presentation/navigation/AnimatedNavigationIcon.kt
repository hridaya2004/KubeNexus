package dev.hridaya.kubenexus.presentation.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.Group
import androidx.compose.ui.graphics.vector.PathData
import androidx.compose.ui.graphics.vector.RenderVectorGroup
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

private const val VIEWPORT = 24f
private const val CENTER = VIEWPORT / 2

internal data class IconPose(val rotationZ: Float, val reveal: Float)

/** The pose of an icon [progress] of the way (0 to 1) through its selection animation. */
internal fun IconMotion.poseAt(progress: Float): IconPose = IconPose(
    rotationZ = when (this) {
        IconMotion.Reveal -> 0f
        IconMotion.Spin -> 360f * progress
        IconMotion.Turn -> 180f * progress
    },
    reveal = progress,
)

/**
 * A navigation bar icon that animates between its outlined and filled forms. The filled icon is
 * wiped in from the bottom up, and the [Destination.motion] may also turn the icon. Spring and
 * timing come from the motion scheme, so they follow the system animation scale.
 */
@Composable
fun AnimatedNavigationIcon(
    destination: Destination,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "navigationIcon",
    )
    val painter = rememberVectorPainter(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = VIEWPORT,
        viewportHeight = VIEWPORT,
        autoMirror = false,
    ) { _, _ ->
        val pose = destination.motion.poseAt(progress)
        val edge = VIEWPORT * (1f - pose.reveal)
        Group(rotation = pose.rotationZ, pivotX = CENTER, pivotY = CENTER) {
            Group(clipPathData = band(top = 0f, bottom = edge)) {
                RenderVectorGroup(destination.unselectedIcon.root)
            }
            Group(clipPathData = band(top = edge, bottom = VIEWPORT)) {
                RenderVectorGroup(destination.selectedIcon.root)
            }
        }
    }
    Icon(painter = painter, contentDescription = null, modifier = modifier)
}

private fun band(top: Float, bottom: Float) = PathData {
    moveTo(0f, top)
    lineTo(VIEWPORT, top)
    lineTo(VIEWPORT, bottom)
    lineTo(0f, bottom)
    close()
}
