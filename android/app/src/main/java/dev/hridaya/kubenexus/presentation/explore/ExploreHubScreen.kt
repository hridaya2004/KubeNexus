package dev.hridaya.kubenexus.presentation.explore

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

/** The Explore tab: what there is to look into beyond the cluster's own resources. */
@Composable
fun ExploreHubScreen(
    onOpenApiResources: () -> Unit,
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
                title = { Text(text = "Explore") },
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
            SegmentedListSection(title = "Cluster") {
                ResourcePreferenceCard(
                    title = "API resources",
                    subtitle = "Every kind the cluster serves, explained",
                    icon = AppIcons.Outlined.Schema,
                    onClick = onOpenApiResources,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                )
            }
            SegmentedListSection(title = "Integration") {
                ResourcePreferenceCard(
                    title = "Argo CD",
                    subtitle = "Watch, sync and roll back applications",
                    icon = null,
                    // Never tinted, see legal/TRADEMARK-NOTICE.md.
                    leading = {
                        Image(
                            painter = painterResource(R.drawable.argocd),
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                        )
                    },
                    onClick = onOpenArgoCd,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                )
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun ExploreHubScreenPreview() {
    KubeNexusTheme {
        ExploreHubScreen(onOpenApiResources = {}, onOpenArgoCd = {})
    }
}
