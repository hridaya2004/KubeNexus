package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors
import kotlin.math.roundToInt

/**
 * A collapsing app bar with one title, which scales and moves between its large and its small
 * place, like `TITLE_COLLAPSE_MODE_SCALE` of the CollapsingToolbarLayout in views. The Material
 * app bars fade between two titles instead. Sizes and type are those of the flexible Material
 * app bars: medium, or large if [isLarge]. The title may reach [freeActionsWidth] pixels into the
 * [actions], for those still on their way in.
 */
@Composable
internal fun ScalingTopAppBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    subtitle: (@Composable () -> Unit)? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    isLarge: Boolean = false,
    freeActionsWidth: Density.() -> Float = { 0f },
) {
    val type = MaterialTheme.typography
    val colors = appBarColors()
    val titleStyle = if (isLarge) type.displaySmall else type.headlineMedium
    val subtitleStyle = if (isLarge) type.titleMedium else type.labelLarge
    val titleScale = type.titleLarge.fontSize.value / titleStyle.fontSize.value
    val subtitleScale = type.labelMedium.fontSize.value / subtitleStyle.fontSize.value
    val expandedHeight = when {
        isLarge && subtitle != null -> TopAppBarDefaults.LargeFlexibleAppBarWithSubtitleExpandedHeight
        isLarge -> TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight
        subtitle != null -> TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight
        else -> TopAppBarDefaults.MediumFlexibleAppBarWithoutSubtitleExpandedHeight
    }

    Layout(
        contents = listOf(
            {
                CompositionLocalProvider(LocalContentColor provides colors.navigationIconContentColor) {
                    Box { navigationIcon() }
                }
            },
            {
                Text(
                    text = title,
                    style = titleStyle,
                    color = colors.titleContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.semantics { heading() },
                )
            },
            {
                CompositionLocalProvider(LocalContentColor provides colors.subtitleContentColor) {
                    ProvideTextStyle(subtitleStyle) { Box { subtitle?.invoke() } }
                }
            },
            {
                CompositionLocalProvider(LocalContentColor provides colors.actionIconContentColor) {
                    Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            },
        ),
        modifier = modifier
            .background(colors.containerColor)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .semantics { isTraversalGroup = true },
    ) { (navigationMeasurables, titleMeasurables, subtitleMeasurables, actionMeasurables), constraints ->
        val edge = 4.dp.roundToPx()
        val margin = 16.dp.roundToPx()
        val collapsedHeight = TopAppBarDefaults.MediumAppBarCollapsedHeight.roundToPx()
        val loose = Constraints(maxWidth = constraints.maxWidth, maxHeight = collapsedHeight)
        val navigation = navigationMeasurables.first().measure(loose)
        val actionRow = actionMeasurables.first().measure(loose)

        val collapsed = scrollBehavior.state.collapsedFraction
        // Ahead of the way up, so that the title has passed the navigation icon when they meet.
        val across = LinearOutSlowInEasing.transform(collapsed)
        val collapsedStart = if (navigation.width > 0) edge + navigation.width + edge else margin
        val start = lerp(margin, collapsedStart, across)
        val takenByActions = (actionRow.width - freeActionsWidth().roundToInt()).coerceAtLeast(0)
        val end = lerp(margin, edge + takenByActions + edge, across)
        val room = (constraints.maxWidth - start - end).coerceAtLeast(0)

        fun fitting(scale: Float) = Constraints(maxWidth = (room / scale).roundToInt())
        val titleNow = lerp(1f, titleScale, collapsed)
        val subtitleNow = lerp(1f, subtitleScale, collapsed)
        val titlePlaceable = titleMeasurables.first().measure(fitting(titleNow))
        val subtitlePlaceable = subtitleMeasurables.first().measure(fitting(subtitleNow))

        val textHeight = titlePlaceable.height + subtitlePlaceable.height
        // Taller than its default when a large font needs it.
        val fullHeight = expandedHeight.roundToPx().coerceAtLeast(collapsedHeight + textHeight + margin / 2)
        scrollBehavior.state.heightOffsetLimit = (collapsedHeight - fullHeight).toFloat()
        val height = lerp(fullHeight, collapsedHeight, collapsed)

        val smallHeight = titlePlaceable.height * titleScale + subtitlePlaceable.height * subtitleScale
        val top = lerp((fullHeight - textHeight - margin / 2).toFloat(), (collapsedHeight - smallHeight) / 2, collapsed)

        layout(constraints.maxWidth, height) {
            val startEdge = TransformOrigin(if (layoutDirection == LayoutDirection.Rtl) 1f else 0f, 0f)
            fun Placeable.placeText(y: Float, scale: Float) = placeRelativeWithLayer(start, 0) {
                translationY = y
                scaleX = scale
                scaleY = scale
                transformOrigin = startEdge
            }
            navigation.placeRelative(edge, (collapsedHeight - navigation.height) / 2)
            titlePlaceable.placeText(top, titleNow)
            subtitlePlaceable.placeText(top + titlePlaceable.height * titleNow, subtitleNow)
            actionRow.placeRelative(
                x = constraints.maxWidth - edge - actionRow.width,
                y = (collapsedHeight - actionRow.height) / 2,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ScalingTopAppBarPreview() {
    KubeNexusTheme {
        ScalingTopAppBar(
            title = "Deployments",
            subtitle = { Text("43 deployments") },
            navigationIcon = {
                IconButton(onClick = {}) {
                    Icon(AppIcons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }
            },
            scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
        )
    }
}
