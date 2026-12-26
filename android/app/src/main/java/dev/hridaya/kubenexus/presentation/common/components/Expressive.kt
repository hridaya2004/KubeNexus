package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class TileColors(val container: Color, val content: Color)

@Composable
fun defaultTileColors(): TileColors = TileColors(
    MaterialTheme.colorScheme.secondaryContainer,
    MaterialTheme.colorScheme.onSecondaryContainer,
)

/** The one large container on a page, for what the page is about. */
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColorFor(containerColor),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), content = content)
    }
}

/**
 * A circle that turns into a rounded square while [interactionSource] is pressed. [held] keeps it
 * there when something other than a press, such as a drag, has hold of the item.
 */
@Composable
fun iconShape(interactionSource: InteractionSource, held: Boolean = false): Shape {
    val isPressed by interactionSource.collectIsPressedAsState()
    val cornerPercent by animateIntAsState(
        targetValue = if (isPressed || held) 30 else 50,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "icon_shape",
    )
    return RoundedCornerShape(cornerPercent)
}

/**
 * A decorative icon in a coloured circle, such as a row's leading icon. Give it the row's
 * [interactionSource] so that pressing the row morphs the icon.
 */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    colors: TileColors = defaultTileColors(),
    size: Dp = 40.dp,
    interactionSource: InteractionSource? = null,
    shape: Shape = interactionSource?.let { iconShape(it) } ?: CircleShape,
) {
    Surface(
        shape = shape,
        color = colors.container,
        contentColor = colors.content,
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

/** The heading of a group on a page. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
            .semantics { heading() },
    )
}

@Immutable
data class Fact(val label: String, val value: String, val isMonospace: Boolean = false)

/**
 * Labelled values in as many equal columns as fit at [minColumnWidth], which grows with the font
 * scale so nothing is cut off.
 */
@Composable
fun FactGrid(facts: List<Fact>, modifier: Modifier = Modifier, minColumnWidth: Dp = 120.dp) {
    val columnWidth = minColumnWidth * LocalDensity.current.fontScale
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        facts.forEach { fact ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = columnWidth)
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(text = fact.label, style = MaterialTheme.typography.titleSmallEmphasized)
                Text(
                    text = fact.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = if (fact.isMonospace) FontFamily.Monospace else null,
                )
            }
        }
    }
}
