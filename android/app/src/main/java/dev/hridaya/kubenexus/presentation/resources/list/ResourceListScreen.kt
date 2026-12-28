package dev.hridaya.kubenexus.presentation.resources.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFloatingActionButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.aboveSnackbar
import dev.hridaya.kubenexus.presentation.common.components.Choice
import dev.hridaya.kubenexus.presentation.common.components.ChoiceMenu
import dev.hridaya.kubenexus.presentation.common.components.HeaderSearchAction
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterSheet
import dev.hridaya.kubenexus.presentation.common.components.RefreshIssue
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.ScalingTopAppBar
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.components.freeActionsWidth
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.rememberCollapsingHeader
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.rememberFabVisible
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.DeleteResourceDialog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListEmpty
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListFilterAction
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListFilters
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListItem
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListLoading
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListNoMatch
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListSyncError
import dev.hridaya.kubenexus.presentation.resources.list.components.statusChoices
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ResourceListRoute(
    presentation: ResourcePresentation<*>,
    viewModel: ResourceListViewModel,
    onNavigateBack: () -> Unit,
    onOpenResource: (ResourceRow) -> Unit,
    modifier: Modifier = Modifier,
    onCreateResource: (() -> Unit)? = null,
    onOpenLogs: (ResourceRow) -> Unit = {},
    initialSort: ResourceSort = ResourceSort.Name,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(uiState.message) {
        uiState.message?.let {
            messenger.show(it)
            viewModel.onAction(ResourceListUiAction.MessageShown)
        }
    }
    ResourceListScreen(
        presentation = presentation,
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onOpenResource = onOpenResource,
        onCreateResource = onCreateResource,
        onOpenLogs = onOpenLogs,
        initialSort = initialSort,
        modifier = modifier,
    )
}

/** The searchable, namespace-filtered list of one resource kind. */
@Composable
fun ResourceListScreen(
    presentation: ResourcePresentation<*>,
    uiState: ResourceListUiState,
    onAction: (ResourceListUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenResource: (ResourceRow) -> Unit,
    modifier: Modifier = Modifier,
    onCreateResource: (() -> Unit)? = null,
    onOpenLogs: (ResourceRow) -> Unit = {},
    initialSort: ResourceSort = ResourceSort.Name,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(initialSort) }
    val resources = LocalResources.current
    val statusOptions = remember(uiState.rows, status, resources) {
        statusOptions(uiState.rows, status, resources)
    }
    val visibleRows = remember(uiState.rows, searchQuery, status, sort, resources) {
        uiState.rows.arranged(searchQuery, status, sort, resources)
    }
    val refresh = { onAction(ResourceListUiAction.Refresh) }
    val showAllNamespaces = { onAction(ResourceListUiAction.SetNamespaces(emptySet())) }

    var deleting by remember { mutableStateOf<ResourceRow?>(null) }
    deleting?.let { row ->
        DeleteResourceDialog(
            presentation = presentation,
            name = row.name,
            namespace = row.namespace,
            onConfirm = {
                onAction(ResourceListUiAction.Delete(row.namespace, row.name))
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }

    var showsNamespaceSheet by rememberSaveable { mutableStateOf(false) }
    if (showsNamespaceSheet) {
        NamespaceFilterSheet(
            namespaces = uiState.namespaces,
            selected = uiState.selectedNamespaces,
            pinned = uiState.pinnedNamespaces,
            showSystem = uiState.showsSystemNamespaces,
            offline = uiState.isOffline,
            onTogglePinned = { onAction(ResourceListUiAction.TogglePinned(it)) },
            onShowSystemChange = { onAction(ResourceListUiAction.SetShowSystemNamespaces(it)) },
            onApply = { onAction(ResourceListUiAction.SetNamespaces(it)) },
            onDismiss = { showsNamespaceSheet = false },
        )
    }

    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    val listState = rememberLazyListState()
    val isFabVisible = listState.rememberFabVisible()
    val header = rememberCollapsingHeader(scrollBehavior)
    val statuses = statusChoices(statusOptions, status)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ResourceListTopBar(
                presentation = presentation,
                count = visibleRows.size,
                isOffline = uiState.isOffline,
                onNavigateBack = onNavigateBack,
                actions = {
                    HeaderSearchAction(header, query = searchQuery)
                    ResourceListFilterAction(
                        header = header,
                        isNamespaced = presentation.isNamespaced,
                        selectedNamespaces = uiState.selectedNamespaces,
                        statuses = statuses,
                        status = status,
                        onSelectStatus = { status = it },
                        onOpenNamespaces = { showsNamespaceSheet = true },
                    )
                    ChoiceMenu(
                        icon = AppIcons.Outlined.SwapVert,
                        label = stringResource(R.string.resources_sort_named, stringResource(sort.label)),
                        choices = ResourceSort.entries
                            .filter { it != ResourceSort.WorstStatus || statusOptions.isNotEmpty() }
                            .map { Choice(it, stringResource(it.label)) },
                        selected = sort,
                        onSelect = { sort = it },
                    )
                },
                scrollBehavior = scrollBehavior,
                freeActionsWidth = { freeActionsWidth(header) },
            )
        },
        floatingActionButton = {
            if (onCreateResource != null) {
                AddResourceButton(
                    kindTitle = presentation.singularTitle,
                    visible = isFabVisible,
                    onClick = onCreateResource,
                )
            }
        },
    ) { innerPadding ->
        RefreshableBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = refresh,
            appBarScrollConnection = header.nestedScrollConnection,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom()),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Above the list and not inside it, so the chips stay put while the content below changes.
                ResourceListFilters(
                    header = header,
                    isNamespaced = presentation.isNamespaced,
                    uiState = uiState,
                    searchQuery = searchQuery,
                    onSearch = { searchQuery = it },
                    statuses = statuses,
                    status = status,
                    onSelectStatus = { status = it },
                    onOpenNamespaces = { showsNamespaceSheet = true },
                    onAction = onAction,
                )

                when {
                    uiState.isLoading -> ResourceListLoading()

                    uiState.showsSyncError -> ResourceListSyncError(
                        title = presentation.title,
                        onRetry = refresh,
                    )

                    uiState.rows.isEmpty() -> ResourceListEmpty(
                        title = presentation.title,
                        icon = presentation.icon,
                        selectedNamespaces = uiState.selectedNamespaces,
                        onShowAllNamespaces = showAllNamespaces,
                    )

                    visibleRows.isEmpty() -> ResourceListNoMatch(
                        title = presentation.title,
                        onClearSearch = {
                            searchQuery = ""
                            status = null
                        },
                        onSearchAllNamespaces =
                            showAllNamespaces.takeIf { uiState.selectedNamespaces.isNotEmpty() },
                    )

                    else -> LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp + innerPadding.calculateBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        uiState.banner?.let { issue ->
                            item(key = "sync-issue", contentType = "issue") {
                                Box(Modifier.itemMotion()) {
                                    RefreshIssue(
                                        message = issue.text(),
                                        onRetry = refresh,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                    )
                                }
                            }
                        }
                        itemsIndexed(
                            visibleRows,
                            key = { _, row -> row.id },
                            contentType = { _, _ -> "resource" },
                        ) { index, row ->
                            ResourceListItem(
                                row = row,
                                presentation = presentation,
                                showNamespace = uiState.showsNamespaces,
                                shape = segmentedShape(index, visibleRows.size),
                                onOpen = { onOpenResource(row) },
                                onOpenLogs = { onOpenLogs(row) },
                                onDelete = { deleting = row },
                                modifier = Modifier.itemMotion(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceListTopBar(
    presentation: ResourcePresentation<*>,
    count: Int,
    isOffline: Boolean,
    onNavigateBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    freeActionsWidth: Density.() -> Float,
) {
    val counted = if (count == 1) presentation.singularTitle else presentation.title
    val listed = "$count ${counted.lowercase()}"
    ScalingTopAppBar(
        title = presentation.title,
        subtitle = {
            Text(
                text = if (isOffline) stringResource(R.string.resources_offline_named, listed) else listed,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                )
            }
        },
        actions = actions,
        scrollBehavior = scrollBehavior,
        freeActionsWidth = freeActionsWidth,
    )
}

@Composable
private fun AddResourceButton(kindTitle: String, visible: Boolean, onClick: () -> Unit) {
    MediumFloatingActionButton(
        onClick = onClick,
        modifier = Modifier
            .aboveSnackbar()
            .animateFloatingActionButton(visible = visible, alignment = Alignment.BottomEnd),
    ) {
        Icon(
            imageVector = AppIcons.Filled.Add,
            contentDescription = stringResource(R.string.common_add_named, kindTitle),
            modifier = Modifier.size(FloatingActionButtonDefaults.MediumIconSize),
        )
    }
}

@PreviewScreenSizes
@Composable
private fun ResourceListScreenPreview() {
    KubeNexusTheme {
        ResourceListScreen(
            presentation = ServicesPresentation,
            uiState = ResourceListUiState(
                isLoaded = true,
                rows = listOf(
                    ResourceRow(
                        id = "default_web",
                        name = "web-frontend",
                        namespace = "default",
                        badge = uiText("ClusterIP"),
                        details = listOf(
                            RowDetail(
                                "10.96.0.42",
                                label = uiText("IP:"),
                                isMonospace = true,
                            ),
                        ),
                        createdAtMillis = System.currentTimeMillis(),
                    ),
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            onOpenResource = {},
            onCreateResource = {},
        )
    }
}
