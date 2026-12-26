package dev.hridaya.kubenexus.presentation.pods.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabIndicatorScope
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.domain.resources.ContainerDetail
import dev.hridaya.kubenexus.domain.resources.PodConditionDetail
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.DetailTopBar
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.LogReaderEffects
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalEngine
import dev.hridaya.kubenexus.presentation.pods.components.terminal.GhosttyTerminalView
import dev.hridaya.kubenexus.presentation.pods.detail.components.DescribeTabContent
import dev.hridaya.kubenexus.presentation.pods.detail.components.LogsTabContent
import dev.hridaya.kubenexus.presentation.resources.DeleteResourceDialog
import dev.hridaya.kubenexus.presentation.resources.detail.DetailContent
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlin.math.floor
import kotlin.math.max

@Composable
fun PodDetailRoute(
    viewModel: PodDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current

    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PodDetailUiEffect.ShowMessage -> messenger.show(effect.message)

                is PodDetailUiEffect.NavigateBack -> onNavigateBack()
            }
        }
    }

    // Tied to visibility, because the ViewModel outlives the UI.
    LifecycleStartEffect(viewModel) {
        viewModel.startMetricsPolling()
        onStopOrDispose { viewModel.stopMetricsPolling() }
    }
    LogReaderEffects(viewModel.logs, title = uiState.podName)

    PodDetailScreen(
        uiState = uiState,
        engine = viewModel.terminalEngine,
        logs = viewModel.logs,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun PodDetailScreen(
    uiState: PodDetailUiState,
    onAction: (PodDetailUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    engine: GhosttyTerminalEngine? = null,
    logs: LogReader? = null,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopBar(
                title = uiState.podName,
                subtitle = uiState.namespace,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        val pagerState = rememberPagerState(initialPage = uiState.selectedTab.ordinal) {
            PodDetailTab.entries.size
        }
        // A tab tap animates the pager; a swipe selects the tab once it settles, so the tabs
        // passed over on a long jump are never selected on the way.
        LaunchedEffect(uiState.selectedTab) {
            if (pagerState.currentPage != uiState.selectedTab.ordinal) {
                pagerState.animateScrollToPage(uiState.selectedTab.ordinal)
            }
        }
        LaunchedEffect(pagerState.settledPage) {
            val settled = PodDetailTab.entries[pagerState.settledPage]
            if (settled != uiState.selectedTab) onAction(PodDetailUiAction.SelectTab(settled))
        }
        val bottomInset = innerPadding.calculateBottomPadding()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom())
                .consumeWindowInsets(innerPadding),
        ) {
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = Color.Transparent,
                divider = {},
                indicator = { FollowingTabIndicator(pagerState) },
            ) {
                PodDetailTab.entries.forEach { tab ->
                    Tab(
                        selected = pagerState.currentPage == tab.ordinal,
                        onClick = { onAction(PodDetailUiAction.SelectTab(tab)) },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val icon = when (tab) {
                                    PodDetailTab.DESCRIBE -> AppIcons.Outlined.Info
                                    PodDetailTab.LOGS -> AppIcons.Outlined.Description
                                    PodDetailTab.TERMINAL -> AppIcons.Outlined.Terminal
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(tab.title),
                                    style = if (pagerState.currentPage == tab.ordinal) {
                                        MaterialTheme.typography.titleSmallEmphasized
                                    } else {
                                        MaterialTheme.typography.titleSmall
                                    },
                                )
                            }
                        },
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (PodDetailTab.entries[page]) {
                    PodDetailTab.DESCRIBE -> {
                        DetailContent(
                            state = uiState.detail,
                            onRefresh = { onAction(PodDetailUiAction.RefreshDescribe) },
                        ) { details ->
                            DescribeTabContent(
                                details = details,
                                uiState = uiState,
                                onAction = onAction,
                                onNavigateToLogs = { containerName ->
                                    onAction(PodDetailUiAction.SelectContainer(containerName))
                                    onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
                                },
                                onNavigateToTerminal = { containerName ->
                                    onAction(PodDetailUiAction.SelectContainer(containerName))
                                    onAction(PodDetailUiAction.SelectTab(PodDetailTab.TERMINAL))
                                },
                                bottomInset = bottomInset,
                            )
                        }
                    }

                    PodDetailTab.LOGS -> {
                        if (logs != null) {
                            LogsTabContent(
                                uiState = uiState,
                                logs = logs,
                                onAction = onAction,
                                modifier = Modifier.padding(bottom = bottomInset),
                            )
                        }
                    }

                    PodDetailTab.TERMINAL -> {
                        if (engine != null) {
                            GhosttyTerminalView(
                                uiState = uiState,
                                engine = engine,
                                onAction = onAction,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = bottomInset),
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showsDeleteConfirmDialog) {
        DeleteResourceDialog(
            presentation = PodsPresentation,
            name = uiState.podName,
            namespace = uiState.namespace,
            onConfirm = { onAction(PodDetailUiAction.ConfirmDeletePod) },
            onDismiss = { onAction(PodDetailUiAction.ShowDeleteDialog(false)) },
            isDeleting = uiState.isDeletingPod,
        )
    }
}

@PreviewScreenSizes
@Composable
private fun PodDetailScreenPreview() {
    KubeNexusTheme {
        PodDetailScreen(
            uiState = PodDetailUiState(
                podName = "nginx-deployment-78f56c879d-gqw87",
                namespace = "default",
                detail = DetailState(
                    details = PodDetails(
                        name = "nginx-deployment-78f56c879d-gqw87",
                        namespace = "default",
                        status = PodStatus.RUNNING,
                        node = "worker-node-1",
                        ip = "10.244.1.42",
                        hostIp = "192.168.1.15",
                        startTime = "2026-08-18T14:32:00Z",
                        labels = mapOf("app" to "nginx", "env" to "production"),
                        annotations = mapOf("deployment.kubernetes.io/revision" to "1"),
                        containers = listOf(
                            ContainerDetail(
                                name = "nginx",
                                image = "nginx:1.25-alpine",
                                isReady = true,
                                restartCount = 0,
                                state = "Running",
                            ),
                        ),
                        conditions = listOf(
                            PodConditionDetail(type = "Ready", status = "True"),
                            PodConditionDetail(type = "ContainersReady", status = "True"),
                        ),
                        events = emptyList(),
                    ),
                    isLoading = false,
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}

/** The tab indicator, sliding and resizing with the pager's drag rather than jumping on settle. */
@Composable
private fun TabIndicatorScope.FollowingTabIndicator(pagerState: PagerState) {
    TabRowDefaults.PrimaryIndicator(
        width = Dp.Unspecified,
        modifier = Modifier.tabIndicatorLayout { measurable, constraints, tabPositions ->
            val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val from = floor(position).toInt().coerceIn(0, tabPositions.lastIndex)
            val to = (from + 1).coerceAtMost(tabPositions.lastIndex)
            val fraction = (position - from).coerceIn(0f, 1f)
            val start = tabPositions[from]
            val end = tabPositions[to]
            val width = lerp(start.contentWidth, end.contentWidth, fraction)
            val center = lerp(start.left + start.width / 2, end.left + end.width / 2, fraction)
            val left = center - width / 2
            val placeable = measurable.measure(
                constraints.copy(minWidth = width.roundToPx(), maxWidth = width.roundToPx()),
            )
            layout(constraints.maxWidth, max(placeable.height, constraints.minHeight)) {
                placeable.place(left.roundToPx(), max(constraints.minHeight - placeable.height, 0))
            }
        },
    )
}
