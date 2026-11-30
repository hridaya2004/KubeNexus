package dev.hridaya.kubenexus.presentation.namespaces

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.home.components.AccordionHeader
import dev.hridaya.kubenexus.presentation.home.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.main.NAMESPACES
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListLoading
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun NamespaceResourcesDestination(
    screen: Screen.NamespaceResources,
    clusterId: String?,
    onNavigateBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: NamespaceResourcesViewModel = hiltViewModel(
        creationCallback = { factory: NamespaceResourcesViewModel.Factory ->
            factory.create(clusterId, screen.name)
        },
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NamespaceResourcesScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onOpenObject = { section, row ->
            onOpen(
                Screen.ResourceDetail(
                    section.presentation.kind.type.key,
                    row.namespace,
                    row.name
                )
            )
        },
        onOpenDetails = { onOpen(Screen.ResourceDetail(NAMESPACES, "", screen.name)) },
        modifier = modifier,
    )
}

/** A namespace's objects, one collapsible group per kind; tapping an object opens its own screen. */
@Composable
fun NamespaceResourcesScreen(
    uiState: NamespaceResourcesUiState,
    onAction: (NamespaceResourcesUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenObject: (NamespaceSection, ResourceRow) -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = uiState.namespace) },
                subtitle = {
                    Text(
                        text = when {
                            uiState.isLoading -> "Loading…"
                            uiState.failedKinds > 0 -> "${uiState.objectCount} objects · ${uiState.failedKinds} kinds didn't refresh"
                            else -> "${uiState.objectCount} objects in ${uiState.sections.size} kinds"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenDetails, shapes = IconButtonDefaults.shapes()) {
                        Icon(Icons.Outlined.Info, contentDescription = "Namespace details")
                    }
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onAction(NamespaceResourcesUiAction.Refresh) },
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading -> ResourceListLoading()

                uiState.sections.isEmpty() -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                ) {
                    Text(
                        text = "Nothing in '${uiState.namespace}' yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                else -> LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    uiState.sections.forEach { section ->
                        val key = section.presentation.kind.type.key
                        val isOpen = key in expanded
                        val count = if (isOpen) section.rows.size + 1 else 1
                        item(key = "section/$key", contentType = "section") {
                            AccordionHeader(
                                title = section.presentation.title,
                                subtitle = if (section.rows.size == 1) "1 object" else "${section.rows.size} objects",
                                expanded = isOpen,
                                onClick = {
                                    expanded = if (isOpen) expanded - key else expanded + key
                                },
                                shapes = ListItemDefaults.segmentedShapes(index = 0, count = count),
                                icon = section.presentation.icon,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        if (isOpen) {
                            itemsIndexed(
                                section.rows,
                                key = { _, row -> "$key/${row.id}" },
                                contentType = { _, _ -> "object" },
                            ) { index, row ->
                                ResourcePreferenceCard(
                                    title = row.name,
                                    subtitle = row.summaryLine(),
                                    icon = null,
                                    onClick = { onOpenObject(section, row) },
                                    shapes = ListItemDefaults.segmentedShapes(
                                        index = index + 1,
                                        count = count
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ResourceRow.summaryLine(): String =
    details.firstOrNull()
        ?.let { detail -> detail.label?.let { "$it ${detail.text}" } ?: detail.text }
        ?: badge.orEmpty()
