package dev.hridaya.kubenexus.presentation.namespaces.map

import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** A zero-width space: a name wraps after a hyphen, which it would not on its own. */
private const val BREAK = '\u200B'

@Composable
internal fun MapNodeCard(
    node: MapNode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    Surface(
        selected = selected,
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.semantics { contentDescription = node.spokenName(resources) },
    ) {
        MapCardContent(node, statusOf = node)
    }
}

/** A group as a stack of cards named after its main workload; the badge counts what is in it. */
@Composable
internal fun CollapsedGroupCard(group: MapGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    Box(modifier) {
        listOf(8.dp, 4.dp).forEach { depth ->
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = depth / 2, y = depth),
                content = {},
            )
        }
        Surface(
            onClick = onClick,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .matchParentSize()
                .semantics {
                    contentDescription = resources.getQuantityString(
                        R.plurals.namespaces_connected_objects,
                        group.nodes.size,
                        group.main.kindAndName,
                        group.nodes.size,
                    )
                    stateDescription = listOfNotNull(
                        resources.getString(R.string.common_collapsed),
                        group.worst?.row?.statusLabel?.resolve(resources),
                    )
                        .joinToString()
                },
        ) {
            MapCardContent(group.main, statusOf = group.worst)
        }
        Badge(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 6.dp, y = (-6).dp)
                .clearAndSetSemantics {},
        ) { Text(group.nodes.size.toString()) }
    }
}

/** The frame around an expanded group; tapping its heading collapses it. */
@Composable
internal fun ExpandedGroupFrame(group: MapGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Box {
            Surface(
                onClick = onClick,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = resources.getQuantityString(
                            R.plurals.namespaces_group_connected_objects,
                            group.nodes.size,
                            group.main.row.name,
                            group.nodes.size,
                        )
                        stateDescription = resources.getString(R.string.common_expanded)
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clearAndSetSemantics {}
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = group.main.row.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(AppIcons.Outlined.ExpandLess, contentDescription = null)
                }
            }
        }
    }
}

/** [statusOf] is the object whose status is shown, which for a group may be another member. */
@Composable
private fun MapCardContent(node: MapNode, statusOf: MapNode?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .padding(horizontal = 10.dp),
    ) {
        Box {
            IconTile(node.presentation.icon, size = 36.dp)
            statusOf?.row?.status?.let { tone ->
                StatusShape(
                    tone = tone,
                    label = null,
                    size = 20.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 6.dp),
                )
            }
        }
        Column {
            Text(
                text = node.presentation.singularTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = node.row.name.replace("-", "-$BREAK"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val MapNode.kindAndName: String
    get() = "${presentation.singularTitle} ${row.name}"

private fun MapNode.spokenName(resources: Resources): String =
    listOfNotNull(kindAndName, row.statusLabel?.resolve(resources)).joinToString()
