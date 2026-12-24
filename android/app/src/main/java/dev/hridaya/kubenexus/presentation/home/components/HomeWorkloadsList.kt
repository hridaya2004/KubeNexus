package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AccordionHeader
import dev.hridaya.kubenexus.presentation.common.components.ResourceGroupHeader
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.accordionSegments
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceGroup
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.groupsWith
import dev.hridaya.kubenexus.presentation.resources.isGatewayApi
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** The resource kinds of the active cluster, grouped as [groupsWith] lists them. */
@Composable
fun HomeWorkloadsList(
    lastRefreshedAt: Long?,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
    customResources: List<ResourcePresentation<*>> = emptyList(),
    listState: LazyListState = rememberLazyListState(),
) {
    val groups = remember(customResources) { ResourceCatalog.groupsWith(customResources) }
    val customGroups = remember(customResources) {
        customResources.filterNot { it.isGatewayApi }.groupBy { it.kind.type.group }.toSortedMap()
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
        groups.forEachIndexed { groupIndex, group ->
            item(key = "header/${group.title}", contentType = "header") {
                Box(Modifier.itemMotion()) {
                    // The refresh time belongs to the whole list, so it is shown once.
                    ResourceGroupHeader(
                        title = stringResource(group.title),
                        lastRefreshedAt = lastRefreshedAt.takeIf { groupIndex == 0 },
                        modifier = Modifier.padding(top = GROUP_SPACING),
                    )
                }
            }
            item(key = "group/${group.title}", contentType = "group") {
                Box(Modifier.itemMotion()) {
                    GroupEntries(
                        group = group,
                        onOpenResources = onOpenResources,
                    )
                }
            }
        }

        if (customGroups.isNotEmpty()) {
            item(key = "header/custom", contentType = "header") {
                Box(Modifier.itemMotion()) {
                    ResourceGroupHeader(
                        title = stringResource(R.string.home_custom_resources),
                        lastRefreshedAt = null,
                        modifier = Modifier.padding(top = GROUP_SPACING),
                    )
                }
            }
            val segments = accordionSegments(
                groups = customGroups.map { (apiGroup, resources) -> apiGroup to resources.size },
                isOpen = { it in expandedGroups },
            )
            customGroups.forEach { (apiGroup, resources) ->
                val expanded = apiGroup in expandedGroups
                val segment = segments.getValue(apiGroup)
                item(key = "custom/$apiGroup", contentType = "accordion") {
                    AccordionHeader(
                        title = apiGroup,
                        subtitle = pluralStringResource(
                            R.plurals.common_resources_count,
                            resources.size,
                            resources.size,
                        ),
                        expanded = expanded,
                        onClick = {
                            expandedGroups =
                                if (expanded) expandedGroups - apiGroup else expandedGroups + apiGroup
                        },
                        shapes = segment.shapes(),
                        modifier = Modifier.itemMotion()
                            .padding(top = if (segment.index == 0) ACCORDION_SPACING else 0.dp),
                    )
                }
                if (expanded) {
                    itemsIndexed(
                        resources,
                        key = { _, presentation -> presentation.key },
                        contentType = { _, _ -> "custom-resource" },
                    ) { index, presentation ->
                        ResourcePreferenceCard(
                            title = presentation.title,
                            subtitle = presentation.description.text(),
                            icon = null,
                            onClick = { onOpenResources(presentation) },
                            shapes = segment.shapes(child = index),
                            modifier = Modifier.itemMotion(),
                        )
                    }
                }
            }
        }
    }
}

private val GROUP_SPACING = 10.dp
private val ACCORDION_SPACING = 6.dp

@Composable
private fun GroupEntries(
    group: ResourceGroup,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
) {
    val count = group.resources.size + group.upcoming.size
    Column(
        modifier = Modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        group.resources.forEachIndexed { index, presentation ->
            ResourcePreferenceCard(
                title = presentation.title,
                subtitle = presentation.description.text(),
                icon = presentation.icon,
                onClick = { onOpenResources(presentation) },
                shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            )
        }
        group.upcoming.forEachIndexed { index, upcoming ->
            ResourcePreferenceCard(
                title = upcoming.title,
                subtitle = upcoming.description.text(),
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
            lastRefreshedAt = System.currentTimeMillis(),
            onOpenResources = {},
        )
    }
}
