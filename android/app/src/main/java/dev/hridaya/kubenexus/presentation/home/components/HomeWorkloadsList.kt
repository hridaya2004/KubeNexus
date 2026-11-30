package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.core.common.util.TimeFormatter
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceGroup
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** The resource kinds of the active cluster, grouped as [ResourceCatalog.groups] lists them. */
@Composable
fun HomeWorkloadsList(
    isRefreshing: Boolean,
    lastRefreshedAt: Long?,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
    groups: List<ResourceGroup> = ResourceCatalog.groups,
    customResources: List<ResourcePresentation<*>> = emptyList(),
    listState: LazyListState = rememberLazyListState(),
) {
    val customGroups = remember(customResources) {
        customResources.groupBy { it.kind.type.group }.toSortedMap()
    }
    var expandedGroups by rememberSaveable { mutableStateOf(emptyList<String>()) }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = modifier.fillMaxSize(),
    ) {
        if (isRefreshing) {
            item(key = "refresh", contentType = "refresh") {
                LinearWavyProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }

        groups.forEachIndexed { groupIndex, group ->
            item(key = "header/${group.title}", contentType = "header") {
                // The refresh time belongs to the whole list, so it is shown once.
                ResourceGroupHeader(
                    title = group.title,
                    lastRefreshedAt = lastRefreshedAt.takeIf { groupIndex == 0 },
                    modifier = Modifier.padding(top = GROUP_SPACING),
                )
            }
            item(key = "group/${group.title}", contentType = "group") {
                GroupEntries(
                    group = group,
                    onOpenResources = onOpenResources,
                )
            }
        }

        if (customGroups.isNotEmpty()) {
            item(key = "header/custom", contentType = "header") {
                ResourceGroupHeader(
                    title = "Custom resources",
                    lastRefreshedAt = null,
                    modifier = Modifier.padding(top = GROUP_SPACING),
                )
            }
            customGroups.forEach { (apiGroup, resources) ->
                val expanded = apiGroup in expandedGroups
                val count = if (expanded) resources.size + 1 else 1
                item(key = "custom/$apiGroup", contentType = "accordion") {
                    AccordionHeader(
                        title = apiGroup,
                        subtitle = if (resources.size == 1) "1 resource" else "${resources.size} resources",
                        expanded = expanded,
                        onClick = {
                            expandedGroups =
                                if (expanded) expandedGroups - apiGroup else expandedGroups + apiGroup
                        },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = count),
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            )
                            .padding(top = ACCORDION_SPACING),
                    )
                }
                if (expanded) {
                    itemsIndexed(
                        resources,
                        key = { _, presentation -> presentation.kind.type.key },
                        contentType = { _, _ -> "custom-resource" },
                    ) { index, presentation ->
                        ResourcePreferenceCard(
                            title = presentation.title,
                            subtitle = presentation.description,
                            icon = null,
                            onClick = { onOpenResources(presentation) },
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index + 1,
                                count = count
                            ),
                            modifier = Modifier.animateItem(
                                fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                placementSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                fadeOutSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            ),
                        )
                    }
                }
            }
        }
    }
}

private val GROUP_SPACING = 10.dp
private val ACCORDION_SPACING = 6.dp

/** A collapsible group of custom resources: tapping it shows or hides the group's kinds. */
@Composable
internal fun AccordionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Folder,
) {
    ResourcePreferenceCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = onClick,
        shapes = shapes,
        modifier = modifier.semantics {
            stateDescription = if (expanded) "Expanded" else "Collapsed"
            if (expanded) collapse { onClick(); true } else expand { onClick(); true }
        },
        trailing = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                )
            }
        },
    )
}

@Composable
internal fun ResourceGroupHeader(
    title: String?,
    lastRefreshedAt: Long?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = if (title == null) Arrangement.End else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
        }

        if (lastRefreshedAt != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = TimeFormatter.formatLastRefreshed(lastRefreshedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GroupEntries(
    group: ResourceGroup,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
) {
    val count = group.resources.size + group.upcoming.size
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        group.resources.forEachIndexed { index, presentation ->
            ResourcePreferenceCard(
                title = presentation.title,
                subtitle = presentation.description,
                icon = presentation.icon,
                onClick = { onOpenResources(presentation) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            )
        }
        group.upcoming.forEachIndexed { index, upcoming ->
            ResourcePreferenceCard(
                title = upcoming.title,
                subtitle = upcoming.description,
                icon = upcoming.icon,
                onClick = {},
                shapes = ListItemDefaults.segmentedShapes(
                    index = group.resources.size + index,
                    count = count
                ),
                enabled = false,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeWorkloadsListPreview() {
    KubeNexusTheme {
        HomeWorkloadsList(
            isRefreshing = false,
            lastRefreshedAt = System.currentTimeMillis(),
            onOpenResources = {},
        )
    }
}
