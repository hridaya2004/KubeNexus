package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.resources.ObjectLinks
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.RefreshIssue
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceResourcesUiAction
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceSection
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListLoading
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

private const val ZOOM_STEP = 1.4f

/** How the namespace's objects connect, with the selected one described below the map. */
@Composable
internal fun NamespaceMap(
    state: ResourceMapUiState,
    isSyncing: Boolean,
    onAction: (NamespaceResourcesUiAction) -> Unit,
    onOpen: (MapNode) -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val groups = state.groups
    val camera = rememberMapCamera()
    var choosingKinds by rememberSaveable { mutableStateOf(false) }
    val clearSelection = { onAction(NamespaceResourcesUiAction.SelectNode(null)) }
    HandleBack(enabled = state.selected != null, onBack = clearSelection)

    Column(modifier.fillMaxSize()) {
        if (state.missingKinds.isNotEmpty()) {
            RefreshIssue(
                message = "Couldn't list ${state.missingKinds.summary()}. Their connections are missing.",
                onRetry = { onAction(NamespaceResourcesUiAction.Refresh) },
                modifier = Modifier.padding(16.dp),
            )
        }
        Box(Modifier.weight(1f)) {
            when {
                groups == null -> ResourceListLoading()

                groups.isEmpty() -> Text(
                    text = "None of the kinds you chose are in this namespace.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                )

                else -> MapCanvas(
                    state = state,
                    camera = camera,
                    onToggleGroup = { onAction(NamespaceResourcesUiAction.ToggleGroup(it)) },
                    onSelect = { onAction(NamespaceResourcesUiAction.SelectNode(it)) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { camera.covered = it.height.toFloat() }
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
            ) {
                MapToolbar(
                    hiddenKinds = state.hiddenKinds.size,
                    latestOnly = state.latestOnly,
                    canMove = !groups.isNullOrEmpty(),
                    canRefresh = !isSyncing,
                    camera = camera,
                    onChooseKinds = { choosingKinds = true },
                    onRefresh = { onAction(NamespaceResourcesUiAction.Refresh) },
                )
                AnimatedPresence(state.selected, rises = true) { node ->
                    MapSelectionCard(
                        node = node,
                        onOpen = { onOpen(node) },
                        onClose = clearSelection,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
    }

    if (choosingKinds) {
        MapKindsSheet(
            kinds = state.kinds,
            hidden = state.hiddenKinds,
            latestOnly = state.latestOnly,
            onLatestOnlyChange = { onAction(NamespaceResourcesUiAction.ShowLatestOnly(it)) },
            onApply = { onAction(NamespaceResourcesUiAction.HideKinds(it)) },
            onDismiss = { choosingKinds = false },
        )
    }
}

private fun List<String>.summary() = if (size <= 2) joinToString(" and ") else "$size kinds"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MapToolbar(
    hiddenKinds: Int,
    latestOnly: Boolean,
    canMove: Boolean,
    canRefresh: Boolean,
    camera: MapCamera,
    onChooseKinds: () -> Unit,
    onRefresh: () -> Unit,
) {
    val filters = hiddenKinds + if (latestOnly) 1 else 0
    HorizontalFloatingToolbar(expanded = true) {
        IconButton(onClick = onChooseKinds, shapes = IconButtonDefaults.shapes()) {
            BadgedBox(
                badge = {
                    if (filters > 0) {
                        Badge(Modifier.clearAndSetSemantics {}) { Text(filters.toString()) }
                    }
                },
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.FilterList,
                    contentDescription = listOfNotNull(
                        "Choose kinds",
                        "$hiddenKinds hidden".takeIf { hiddenKinds > 0 },
                        "latest ReplicaSets only".takeIf { latestOnly },
                    ).joinToString(),
                )
            }
        }
        IconButton(onClick = onRefresh, enabled = canRefresh, shapes = IconButtonDefaults.shapes()) {
            Icon(AppIcons.Outlined.Refresh, contentDescription = "Refresh")
        }
        IconButton(
            onClick = { camera.zoom(1 / ZOOM_STEP) },
            enabled = canMove,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(AppIcons.Filled.Remove, contentDescription = "Zoom out")
        }
        IconButton(
            onClick = { camera.zoom(ZOOM_STEP) },
            enabled = canMove,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(AppIcons.Filled.Add, contentDescription = "Zoom in")
        }
        IconButton(
            onClick = camera::fit,
            enabled = canMove,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(AppIcons.Outlined.FitScreen, contentDescription = "Show the whole map")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NamespaceMapPreview() {
    val pods = listOf(
        Pod("a", "web", "shop", links = ObjectLinks(uid = "1")),
        Pod("b", "worker", "shop", PodStatus.FAILED, links = ObjectLinks(ownerUids = listOf("1"))),
    )
    KubeNexusTheme {
        NamespaceMap(
            state = ResourceMapUiState(
                groups = buildMap(
                    listOf(NamespaceSection(PodsPresentation, pods.map(PodsPresentation::row), pods)),
                    hiddenKinds = emptySet(),
                    latestOnly = false,
                ),
            ),
            isSyncing = false,
            onAction = {},
            onOpen = {},
            bottomInset = 0.dp,
        )
    }
}
