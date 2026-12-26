package dev.hridaya.kubenexus.presentation.namespaces

import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.AccordionHeader
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ButtonTooltip
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.presentation.common.components.accordionSegments
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.namespaces.map.NamespaceMap
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.detail.EventCard
import dev.hridaya.kubenexus.presentation.resources.detail.isWarning
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListLoading
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun NamespaceResourcesDestination(
    screen: Screen.NamespaceResources,
    onNavigateBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: NamespaceResourcesViewModel = hiltViewModel(
        creationCallback = { factory: NamespaceResourcesViewModel.Factory ->
            factory.create(screen.name)
        },
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    NamespaceResourcesScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onOpenObject = { kind, row ->
            onOpen(Screen.ResourceDetail(kind.key, row.namespace, row.name))
        },
        onOpenDetails = { onOpen(Screen.ResourceDetail(ResourceKinds.Namespaces.type.key, "", screen.name)) },
        modifier = modifier,
    )
}

/** A namespace's objects, as one collapsible group per kind or as a map of how they connect. */
@Composable
fun NamespaceResourcesScreen(
    uiState: NamespaceResourcesUiState,
    onAction: (NamespaceResourcesUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenObject: (ResourcePresentation<*>, ResourceRow) -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = uiState.namespace) },
                subtitle = {
                    Text(
                        text = when {
                            uiState.isLoading -> stringResource(R.string.common_loading_ellipsis)
                            uiState.failedKinds > 0 -> stringResource(
                                R.string.namespaces_objects_kinds_didnt_refresh,
                                countOf(R.plurals.namespaces_objects_count, uiState.objectCount),
                                countOf(R.plurals.namespaces_kinds_count, uiState.failedKinds),
                            )

                            else -> stringResource(
                                R.string.namespaces_objects_in_kinds,
                                countOf(R.plurals.namespaces_objects_count, uiState.objectCount),
                                countOf(R.plurals.namespaces_kinds_count, uiState.sections.size),
                            )
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            AppIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                actions = {
                    ButtonTooltip(stringResource(R.string.namespaces_namespace_details), isInAppBar = true) {
                        IconButton(onClick = onOpenDetails, shapes = IconButtonDefaults.shapes()) {
                            Icon(
                                AppIcons.Outlined.Info,
                                contentDescription = stringResource(R.string.namespaces_namespace_details),
                            )
                        }
                    }
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        val isOnEvents = uiState.view == NamespaceView.Events
        RefreshableBox(
            isRefreshing = if (isOnEvents) {
                uiState.isLoadingEvents && uiState.events != null
            } else {
                uiState.isRefreshing
            },
            onRefresh = { onAction(NamespaceResourcesUiAction.Refresh) },
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom()),
        ) {
            Column {
                SingleChoiceButtonGroup(
                    options = NamespaceView.entries,
                    selected = uiState.view,
                    label = { stringResource(it.label) },
                    onSelect = { onAction(NamespaceResourcesUiAction.ShowView(it)) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                when {
                    isOnEvents -> NamespaceEvents(
                        uiState,
                        onAction,
                        innerPadding.calculateBottomPadding(),
                    )

                    uiState.isLoading -> ResourceListLoading()

                    uiState.sections.isEmpty() -> Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            // Pull to refresh only reacts to scrollable content.
                            .verticalScroll(rememberScrollState())
                            .padding(32.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.namespaces_nothing_in_yet, uiState.namespace),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    uiState.view == NamespaceView.Map -> NamespaceMap(
                        state = uiState.map,
                        isSyncing = uiState.isSyncing,
                        onAction = onAction,
                        onOpen = { onOpenObject(it.presentation, it.row) },
                        bottomInset = innerPadding.calculateBottomPadding(),
                    )

                    else -> LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 32.dp + innerPadding.calculateBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val segments = accordionSegments(
                            groups = uiState.sections.map { it.presentation.key to it.rows.size },
                            isOpen = { it in expanded },
                        )
                        uiState.sections.forEach { section ->
                            val key = section.presentation.key
                            val isOpen = key in expanded
                            val segment = segments.getValue(key)
                            item(key = "section/$key", contentType = "section") {
                                Box(Modifier.itemMotion()) {
                                    AccordionHeader(
                                        title = section.presentation.title,
                                        subtitle = section.summary(),
                                        expanded = isOpen,
                                        onClick = {
                                            expanded =
                                                if (isOpen) expanded - key else expanded + key
                                        },
                                        shapes = segment.shapes(),
                                        icon = section.presentation.icon,
                                        modifier = Modifier.padding(top = if (segment.index == 0) 6.dp else 0.dp),
                                    )
                                }
                            }
                            if (isOpen) {
                                itemsIndexed(
                                    section.rows,
                                    key = { _, row -> "$key/${row.id}" },
                                    contentType = { _, _ -> "object" },
                                ) { index, row ->
                                    Box(Modifier.itemMotion()) {
                                        ResourcePreferenceCard(
                                            title = row.name,
                                            subtitle = row.summaryLine(),
                                            icon = null,
                                            onClick = { onOpenObject(section.presentation, row) },
                                            shapes = segment.shapes(child = index),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun countOf(@PluralsRes counted: Int, count: Int): String =
    pluralStringResource(counted, count, count)

@Composable
private fun NamespaceSection.summary(): String {
    val objects = countOf(R.plurals.namespaces_objects_count, rows.size)
    val unwell = rows.count { it.status?.needsAttention == true }
    return if (unwell == 0) {
        objects
    } else {
        "$objects, ${countOf(R.plurals.namespaces_need_attention_count, unwell)}"
    }
}

@Composable
private fun NamespaceEvents(
    uiState: NamespaceResourcesUiState,
    onAction: (NamespaceResourcesUiAction) -> Unit,
    bottomInset: Dp,
) {
    val all = uiState.events?.getOrNull().orEmpty()
    val shown = if (uiState.showsWarningsOnly) all.filter { it.isWarning } else all
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 32.dp + bottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            SingleChoiceButtonGroup(
                options = listOf(false, true),
                selected = uiState.showsWarningsOnly,
                label = { stringResource(if (it) R.string.common_warnings else R.string.common_all) },
                onSelect = { onAction(NamespaceResourcesUiAction.ShowWarningsOnly(it)) },
                buttonSize = ToggleButtonSize.ExtraSmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        when (val events = uiState.events) {
            null -> item {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    AppLoadingIndicator()
                }
            }

            is Result.Error -> item {
                Column {
                    Text(events.error.message)
                    OutlinedButton(
                        onClick = { onAction(NamespaceResourcesUiAction.Refresh) },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(R.string.common_retry))
                    }
                }
            }

            is Result.Success -> if (shown.isEmpty()) {
                item {
                    Text(
                        stringResource(
                            if (uiState.showsWarningsOnly) {
                                R.string.namespaces_no_recent_warnings
                            } else {
                                R.string.common_no_recent_events
                            },
                        ),
                    )
                }
            }
        }
        itemsIndexed(shown, contentType = { _, _ -> "event" }) { index, event ->
            EventCard(event, shape = segmentedShape(index, shown.size), showObject = true)
        }
    }
}

@Composable
private fun ResourceRow.summaryLine(): String =
    details.firstOrNull()
        ?.let { detail -> detail.label?.let { "${it.text()} ${detail.text.text()}" } ?: detail.text.text() }
        ?: badge?.text().orEmpty()
