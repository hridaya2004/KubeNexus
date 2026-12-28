package dev.hridaya.kubenexus.presentation.argocd.applications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ApplicationSource
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.presentation.argocd.label
import dev.hridaya.kubenexus.presentation.argocd.login.ArgoCdLoginRoute
import dev.hridaya.kubenexus.presentation.argocd.title
import dev.hridaya.kubenexus.presentation.argocd.tone
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.Choice
import dev.hridaya.kubenexus.presentation.common.components.ChoiceMenu
import dev.hridaya.kubenexus.presentation.common.components.ChoiceRow
import dev.hridaya.kubenexus.presentation.common.components.HeaderAction
import dev.hridaya.kubenexus.presentation.common.components.HeaderPart
import dev.hridaya.kubenexus.presentation.common.components.HeaderSearchAction
import dev.hridaya.kubenexus.presentation.common.components.HeaderSearchField
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent
import dev.hridaya.kubenexus.presentation.common.components.ScalingTopAppBar
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.components.fadingWith
import dev.hridaya.kubenexus.presentation.common.components.freeActionsWidth
import dev.hridaya.kubenexus.presentation.common.components.itemMotion
import dev.hridaya.kubenexus.presentation.common.components.rememberCollapsingHeader
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.detail.DetailContent
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceCard
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceListNoMatch
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** The applications of an Argo CD server, or the way to sign in to one. */
@Composable
fun ArgoApplicationsRoute(
    viewModel: ArgoApplicationsViewModel,
    onNavigateBack: () -> Unit,
    onOpenApplication: (ArgoApplicationId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ArgoApplicationsUiEffect.ShowSnackbar -> messenger.show(effect.message)
            }
        }
    }

    when {
        !uiState.isSessionLoaded -> LoadingContent(modifier = modifier)
        uiState.session?.isSignedIn == true -> ArgoApplicationsScreen(
            uiState = uiState,
            onAction = viewModel::onAction,
            onNavigateBack = onNavigateBack,
            onOpenApplication = onOpenApplication,
            modifier = modifier,
        )

        else -> ArgoCdLoginRoute(
            viewModel = hiltViewModel(),
            onNavigateBack = onNavigateBack,
            modifier = modifier,
        )
    }
}

@Composable
fun ArgoApplicationsScreen(
    uiState: ArgoApplicationsUiState,
    onAction: (ArgoApplicationsUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenApplication: (ArgoApplicationId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithoutSubtitleExpandedHeight,
    )
    val applications = uiState.applications.details.orEmpty()
    val filters = ApplicationFilter.entries.map { option ->
        Choice(option, "${stringResource(option.label)} (${applications.count(option.matches)})")
    }
    val selectFilter = { filter: ApplicationFilter -> onAction(ArgoApplicationsUiAction.SelectFilter(filter)) }
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(applications, uiState.filter, query) {
        applications.filter(uiState.filter.matches).map { it to it.toRow() }
            .filter { (_, row) -> row.matches(query) }
    }
    val header = rememberCollapsingHeader(scrollBehavior)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            ScalingTopAppBar(
                title = stringResource(R.string.argocd_argo_cd),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                actions = {
                    if (uiState.applications.details != null) {
                        HeaderSearchAction(header, query = query)
                        HeaderAction(header) {
                            ChoiceMenu(
                                icon = AppIcons.Outlined.FilterList,
                                label = stringResource(
                                    R.string.common_filter_named,
                                    stringResource(uiState.filter.label),
                                ),
                                choices = filters,
                                selected = uiState.filter,
                                onSelect = selectFilter,
                                isActive = uiState.filter != ApplicationFilter.All,
                            )
                        }
                    }
                    val isLoadingInfo = uiState.info?.isLoading == true
                    IconButton(
                        onClick = { onAction(ArgoApplicationsUiAction.OpenInfo) },
                        enabled = !isLoadingInfo,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        if (isLoadingInfo) {
                            AppLoadingIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Icon(
                                AppIcons.Outlined.Info,
                                contentDescription = stringResource(R.string.argocd_server_and_account),
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                freeActionsWidth = { freeActionsWidth(header) },
            )
        },
    ) { innerPadding ->
        DetailContent(
            state = uiState.applications,
            onRefresh = { onAction(ArgoApplicationsUiAction.Refresh) },
            modifier = Modifier
                .padding(innerPadding.excludingBottom())
                .consumeWindowInsets(innerPadding),
            appBarScrollConnection = header.nestedScrollConnection,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                HeaderPart(header) {
                    Column {
                        HeaderSearchField(
                            header = header,
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = stringResource(R.string.argocd_search_applications),
                            modifier = Modifier
                                .fadingWith(header)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        ChoiceRow(
                            choices = filters,
                            selected = uiState.filter,
                            onSelect = selectFilter,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                ApplicationList(
                    visible = visible,
                    onClearSearch = {
                        query = ""
                        selectFilter(ApplicationFilter.All)
                    },
                    onOpenApplication = onOpenApplication,
                    bottomInset = innerPadding.calculateBottomPadding(),
                )
            }
        }
    }

    if (uiState.session != null && uiState.info?.isLoading == false) {
        ServerInfoSheet(
            session = uiState.session,
            info = uiState.info,
            onSignOut = { onAction(ArgoApplicationsUiAction.OpenLogoutDialog) },
            onDismiss = { onAction(ArgoApplicationsUiAction.DismissInfo) },
        )
    }
    if (uiState.showsLogoutDialog) {
        LogoutDialog(
            onConfirm = { onAction(ArgoApplicationsUiAction.ConfirmLogout) },
            onDismiss = { onAction(ArgoApplicationsUiAction.DismissLogoutDialog) },
        )
    }
}

@Composable
private fun ApplicationList(
    visible: List<Pair<ArgoApplication, ResourceRow>>,
    onClearSearch: () -> Unit,
    onOpenApplication: (ArgoApplicationId) -> Unit,
    bottomInset: Dp,
) {
    if (visible.isEmpty()) {
        ResourceListNoMatch(
            title = stringResource(R.string.argocd_applications),
            onClearSearch = onClearSearch,
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 24.dp + bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(visible, key = { _, (_, row) -> row.id }) { index, (application, row) ->
                ResourceCard(
                    row = row,
                    // Argo CD's own namespace, which says nothing about where it deploys.
                    showNamespace = false,
                    onClick = { onOpenApplication(application.id) },
                    shape = segmentedShape(index, visible.size),
                    modifier = Modifier.itemMotion(),
                )
            }
        }
    }
}

internal fun ArgoApplication.toRow(): ResourceRow = ResourceRow(
    id = "${id.namespace}/${id.name}",
    name = id.name,
    namespace = id.namespace,
    status = health.tone,
    statusLabel = uiText(health.name),
    badge = if (isSyncing) uiText(R.string.argocd_syncing) else uiText(sync.label),
    details = listOf(RowDetail(health.name)) + sources.map { source ->
        RowDetail(source.title, isMonospace = true, spokenText = source.repoUrl)
    },
    createdAtMillis = createdAtMillis,
    searchTerms = sources.map { it.repoUrl } + listOf(project, health.name, sync.label),
)

@Composable
private fun LogoutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(AppIcons.Outlined.PowerSettingsNew, contentDescription = null) },
        title = { Text(stringResource(R.string.argocd_sign_out_of_argo_cd_question)) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.argocd_sign_out))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@PreviewScreenSizes
@Composable
private fun ArgoApplicationsScreenPreview() {
    fun application(name: String, health: HealthStatus, sync: SyncStatus) = ArgoApplication(
        id = ArgoApplicationId("argocd", name),
        project = "default",
        health = health,
        sync = sync,
        isSyncing = false,
        sources = listOf(
            ApplicationSource("https://github.com/argoproj/argocd-example-apps.git", name, null, "HEAD"),
        ),
        createdAtMillis = null,
    )
    KubeNexusTheme {
        ArgoApplicationsScreen(
            uiState = ArgoApplicationsUiState(
                session = ArgoCdSession(ArgoCdServer("argocd.example.com"), "admin", isSignedIn = true),
                isSessionLoaded = true,
                applications = DetailState(
                    details = listOf(
                        application("guestbook", HealthStatus.Healthy, SyncStatus.Synced),
                        application("helm-guestbook", HealthStatus.Degraded, SyncStatus.OutOfSync),
                    ),
                    isLoading = false,
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            onOpenApplication = {},
        )
    }
}
