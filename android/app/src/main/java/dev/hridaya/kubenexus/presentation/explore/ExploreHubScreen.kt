package dev.hridaya.kubenexus.presentation.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.argocd.install.ArgoCdEntry
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.resources.kinds.EventsPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

/** The Explore tab: what there is to look into beyond the cluster's own resources. */
@Composable
fun ExploreHubScreen(
    onOpenApiResources: () -> Unit,
    /** Null without a cluster, which has no events. */
    onOpenEvents: (() -> Unit)?,
    onOpenArgoCd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight,
    )
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(text = stringResource(R.string.common_explore)) },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(16.dp),
        ) {
            SegmentedListSection(title = stringResource(R.string.common_cluster)) {
                ResourcePreferenceCard(
                    title = stringResource(R.string.explore_api_resources),
                    subtitle = stringResource(R.string.explore_every_kind_the_cluster_serves),
                    icon = AppIcons.Outlined.Schema,
                    onClick = onOpenApiResources,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = if (onOpenEvents == null) 1 else 2),
                )
                if (onOpenEvents != null) {
                    ResourcePreferenceCard(
                        title = EventsPresentation.title,
                        subtitle = EventsPresentation.description.text(),
                        icon = EventsPresentation.icon,
                        onClick = onOpenEvents,
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    )
                }
            }
            SegmentedListSection(title = stringResource(R.string.common_integration)) {
                ArgoCdEntry(onOpen = onOpenArgoCd)
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun ExploreHubScreenPreview() {
    KubeNexusTheme {
        ExploreHubScreen(onOpenApiResources = {}, onOpenEvents = {}, onOpenArgoCd = {})
    }
}
