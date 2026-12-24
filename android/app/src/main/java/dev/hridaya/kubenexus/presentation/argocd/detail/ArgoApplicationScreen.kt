package dev.hridaya.kubenexus.presentation.argocd.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ApplicationDeployment
import dev.hridaya.kubenexus.domain.argocd.ApplicationRefresh
import dev.hridaya.kubenexus.domain.argocd.ApplicationSource
import dev.hridaya.kubenexus.domain.argocd.ArgoApplication
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncOperation
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ApplicationConditionsSection
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ApplicationHistoryAccordion
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ApplicationOperationSection
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ApplicationResourcesAccordion
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ApplicationSourcesSection
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ApplicationStatusCard
import dev.hridaya.kubenexus.presentation.argocd.detail.components.ComparisonSheet
import dev.hridaya.kubenexus.presentation.argocd.detail.components.RollbackDialog
import dev.hridaya.kubenexus.presentation.argocd.detail.components.SyncDialog
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.resources.detail.DetailScaffold
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ArgoApplicationRoute(
    viewModel: ArgoApplicationViewModel,
    onNavigateBack: () -> Unit,
    activeCluster: String?,
    onOpenApplication: (ArgoApplicationId) -> Unit,
    onOpenResource: (ManagedResource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ArgoApplicationUiEffect.ShowSnackbar -> messenger.show(effect.message)
                ArgoApplicationUiEffect.NavigateBack -> onNavigateBack()
            }
        }
    }
    ArgoApplicationScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        activeCluster = activeCluster,
        onOpenApplication = onOpenApplication,
        onOpenResource = onOpenResource,
        modifier = modifier,
    )
}

@Composable
fun ArgoApplicationScreen(
    uiState: ArgoApplicationUiState,
    onAction: (ArgoApplicationUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    activeCluster: String?,
    onOpenApplication: (ArgoApplicationId) -> Unit,
    onOpenResource: (ManagedResource) -> Unit,
    modifier: Modifier = Modifier,
) {
    DetailScaffold(
        name = uiState.id.name,
        namespace = uiState.id.namespace,
        state = uiState.detail,
        onRefresh = { onAction(ArgoApplicationUiAction.Refresh()) },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { details, bottomInset ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp + bottomInset),
        ) {
            ApplicationStatusCard(details)
            ApplicationActions(
                isSyncing = details.application.isSyncing,
                enabled = !uiState.isMutating,
                isLoading = uiState.detail.isLoading,
                onAction = onAction,
            )
            ApplicationConditionsSection(details.conditions)
            details.operation?.let { ApplicationOperationSection(it) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ApplicationResourcesAccordion(
                    resources = details.resources,
                    comparing = uiState.comparison?.takeIf { it.isLoading }?.resource,
                    onCompare = { onAction(ArgoApplicationUiAction.Compare(it)) },
                    activeCluster = activeCluster,
                    onOpenApplication = onOpenApplication,
                    onOpenResource = onOpenResource,
                )
                ApplicationHistoryAccordion(
                    history = details.history,
                    isAutoSynced = details.isAutoSynced,
                    enabled = !uiState.isMutating && !details.application.isSyncing,
                    onRollback = { onAction(ArgoApplicationUiAction.OpenRollbackDialog(it)) },
                )
            }
            ApplicationSourcesSection(details.application.sources)
        }
    }

    uiState.syncOptions?.let { options ->
        SyncDialog(
            name = uiState.id.name,
            options = options,
            onOptionsChange = { onAction(ArgoApplicationUiAction.SyncOptionsChanged(it)) },
            onConfirm = { onAction(ArgoApplicationUiAction.ConfirmSync) },
            onDismiss = { onAction(ArgoApplicationUiAction.DismissSyncDialog) },
        )
    }
    uiState.rollbackTo?.let { deployment ->
        RollbackDialog(
            name = uiState.id.name,
            deployment = deployment,
            onConfirm = { onAction(ArgoApplicationUiAction.ConfirmRollback) },
            onDismiss = { onAction(ArgoApplicationUiAction.DismissRollbackDialog) },
        )
    }
    uiState.comparison?.takeUnless { it.isLoading }?.let { comparison ->
        ComparisonSheet(
            comparison = comparison,
            onDismiss = { onAction(ArgoApplicationUiAction.DismissComparison) },
        )
    }
}

@Composable
private fun ApplicationActions(
    isSyncing: Boolean,
    enabled: Boolean,
    isLoading: Boolean,
    onAction: (ArgoApplicationUiAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isSyncing) {
            LargeActionButton(
                text = stringResource(R.string.argocd_stop_sync),
                onClick = { onAction(ArgoApplicationUiAction.StopSync) },
                icon = AppIcons.Outlined.Stop,
                enabled = enabled,
                colors = ButtonDefaults.filledTonalButtonColors(),
            )
        } else {
            LargeActionButton(
                text = stringResource(R.string.argocd_sync),
                onClick = { onAction(ArgoApplicationUiAction.OpenSyncDialog) },
                icon = AppIcons.Outlined.CloudUpload,
                enabled = enabled,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LargeActionButton(
                text = stringResource(R.string.common_refresh),
                onClick = { onAction(ArgoApplicationUiAction.Refresh(ApplicationRefresh.Normal)) },
                enabled = !isLoading,
                colors = ButtonDefaults.filledTonalButtonColors(),
                modifier = Modifier.weight(1f),
            )
            LargeActionButton(
                text = stringResource(R.string.argocd_hard_refresh),
                onClick = { onAction(ArgoApplicationUiAction.Refresh(ApplicationRefresh.Hard)) },
                enabled = !isLoading,
                colors = ButtonDefaults.filledTonalButtonColors(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun ArgoApplicationScreenPreview() {
    val id = ArgoApplicationId("argocd", "guestbook")
    KubeNexusTheme {
        ArgoApplicationScreen(
            uiState = ArgoApplicationUiState(
                id = id,
                detail = DetailState(
                    details = ArgoApplicationDetails(
                        application = ArgoApplication(
                            id = id,
                            project = "default",
                            health = HealthStatus.Progressing,
                            sync = SyncStatus.OutOfSync,
                            isSyncing = true,
                            sources = listOf(
                                ApplicationSource(
                                    repoUrl = "https://github.com/argoproj/argocd-example-apps.git",
                                    path = "guestbook",
                                    chart = null,
                                    targetRevision = "HEAD",
                                ),
                            ),
                            createdAtMillis = null,
                        ),
                        healthMessage = null,
                        destinationCluster = "in-cluster",
                        destinationNamespace = "default",
                        isAutoSynced = false,
                        revisions = listOf("41847a3fefff0a8686b088cb749e45dbdaa53f5c"),
                        operation = SyncOperation("Running", "waiting for healthy state", "admin", null, null),
                        resources = listOf(
                            ManagedResource(
                                group = "apps",
                                kind = "Deployment",
                                namespace = "default",
                                name = "guestbook-ui",
                                sync = SyncStatus.OutOfSync,
                                health = HealthStatus.Progressing,
                                requiresPruning = false,
                            ),
                        ),
                        history = listOf(ApplicationDeployment(1, listOf("41847a3"), null, "admin")),
                        conditions = emptyList(),
                    ),
                    isLoading = false,
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            activeCluster = "homelab",
            onOpenApplication = {},
            onOpenResource = {},
        )
    }
}
