package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

/**
 * Lays accordions out as segmented blocks: a run of collapsed headers joins into one block,
 * and an open group (its header plus its [groups] row count) stands alone.
 */
internal fun <K> accordionSegments(
    groups: List<Pair<K, Int>>,
    isOpen: (K) -> Boolean,
): Map<K, AccordionSegment> {
    val blocks = mutableListOf<MutableList<Pair<K, Int>>>()
    for (group in groups) {
        val last = blocks.lastOrNull()
        if (last == null || isOpen(group.first) || isOpen(last.first().first)) {
            blocks += mutableListOf(group)
        } else {
            last += group
        }
    }
    val segments = mutableMapOf<K, AccordionSegment>()
    for (block in blocks) {
        val count = block.sumOf { (key, rows) -> if (isOpen(key)) rows + 1 else 1 }
        var index = 0
        for ((key, rows) in block) {
            segments[key] = AccordionSegment(index, count)
            index += if (isOpen(key)) rows + 1 else 1
        }
    }
    return segments
}

/** Where an accordion's header sits in its segmented block; its open rows follow it. */
internal data class AccordionSegment(val index: Int, val count: Int) {
    @Composable
    fun shapes(child: Int? = null): ListItemShapes = ListItemDefaults.segmentedShapes(
        index = if (child == null) index else index + 1 + child,
        count = count,
    )
}

/** A collapsible group of custom resources: tapping it shows or hides the group's kinds. */
@Composable
internal fun AccordionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    icon: ImageVector = AppIcons.Outlined.Folder,
    expandable: Boolean = true,
) {
    val resources = LocalResources.current
    val colors = segmentedListItemColors()
    ResourcePreferenceCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = onClick,
        shapes = shapes,
        enabled = expandable,
        // With nothing to open it is still information, so it is not faded out.
        colors = colors.copy(
            disabledContainerColor = colors.containerColor,
            disabledContentColor = colors.contentColor,
            disabledLeadingContentColor = colors.leadingContentColor,
            disabledSupportingContentColor = colors.supportingContentColor,
        ),
        modifier = modifier.semantics {
            if (!expandable) return@semantics
            stateDescription = resources.getString(
                if (expanded) R.string.common_expanded else R.string.common_collapsed,
            )
            if (expanded) {
                collapse {
                    onClick()
                    true
                }
            } else {
                expand {
                    onClick()
                    true
                }
            }
        },
        trailing = {
            if (!expandable) return@ResourcePreferenceCard
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "accordion_chevron",
            )
            Icon(
                imageVector = AppIcons.Filled.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(rotation),
            )
        },
    )
}
