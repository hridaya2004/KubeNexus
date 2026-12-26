package dev.hridaya.kubenexus.presentation.deployments.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.DeleteResourceButton
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.deployments.detail.components.DeploymentDetailsSection
import dev.hridaya.kubenexus.presentation.deployments.detail.components.DeploymentImagesCard
import dev.hridaya.kubenexus.presentation.deployments.detail.components.DeploymentPodsSection
import dev.hridaya.kubenexus.presentation.deployments.detail.components.DeploymentStatusCard
import dev.hridaya.kubenexus.presentation.deployments.detail.components.RestartDeploymentDialog
import dev.hridaya.kubenexus.presentation.deployments.detail.components.ScaleDeploymentDialog
import dev.hridaya.kubenexus.presentation.resources.DeleteResourceDialog
import dev.hridaya.kubenexus.presentation.resources.detail.DetailScaffold
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentsPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun DeploymentDetailRoute(
    viewModel: DeploymentDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLogs: () -> Unit = {},
    onNavigateToPodDetail: (podName: String, namespace: String) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current

    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DeploymentDetailUiEffect.NavigateBack -> onNavigateBack()
                is DeploymentDetailUiEffect.ShowSnackbar -> messenger.show(effect.message)
            }
        }
    }

    DeploymentDetailScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onOpenLogs = onOpenLogs,
        onPodClick = { pod -> onNavigateToPodDetail(pod.name, pod.namespace) },
        modifier = modifier,
    )
}

@Composable
fun DeploymentDetailScreen(
    uiState: DeploymentDetailUiState,
    onAction: (DeploymentDetailUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenLogs: () -> Unit = {},
    onPodClick: (Pod) -> Unit = {},
) {
    DetailScaffold(
        name = uiState.deploymentName,
        namespace = uiState.namespace,
        state = uiState.detail,
        onRefresh = { onAction(DeploymentDetailUiAction.Refresh) },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    ) { deployment, bottomInset ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnimatedPresence(Unit.takeIf { uiState.isMutating }) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AppLoadingIndicator()
                }
            }

            DeploymentStatusCard(
                deployment = deployment,
                modifier = Modifier.fillMaxWidth(),
            )

            LargeActionButton(
                text = stringResource(R.string.common_logs),
                onClick = onOpenLogs,
                icon = AppIcons.Outlined.Description,
                colors = ButtonDefaults.filledTonalButtonColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LargeActionButton(
                    text = stringResource(R.string.deployments_scale),
                    onClick = { onAction(DeploymentDetailUiAction.OpenScaleDialog) },
                    icon = AppIcons.Outlined.Tune,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier.weight(1f),
                )
                LargeActionButton(
                    text = stringResource(R.string.deployments_restart),
                    onClick = { onAction(DeploymentDetailUiAction.OpenRestartDialog) },
                    icon = AppIcons.Outlined.RestartAlt,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    modifier = Modifier.weight(1f),
                )
            }

            DeploymentImagesCard(
                images = deployment.images,
                modifier = Modifier.fillMaxWidth(),
            )

            DeploymentPodsSection(
                pods = uiState.associatedPods,
                isLoading = uiState.isPodsLoading,
                errorMessage = uiState.podsErrorMessage,
                onPodClick = onPodClick,
                modifier = Modifier.fillMaxWidth(),
            )

            DeploymentDetailsSection(
                details = deployment,
                modifier = Modifier.fillMaxWidth(),
            )

            DeleteResourceButton(
                text = stringResource(R.string.deployments_delete_deployment),
                onClick = { onAction(DeploymentDetailUiAction.OpenDeleteDialog) },
                enabled = !uiState.isMutating,
            )
        }
    }

    if (uiState.showsScaleDialog) {
        ScaleDeploymentDialog(
            currentReplicas = uiState.scaleInput,
            onReplicasChanged = { onAction(DeploymentDetailUiAction.ScaleInputChanged(it)) },
            onConfirm = { onAction(DeploymentDetailUiAction.ConfirmScale) },
            onDismiss = { onAction(DeploymentDetailUiAction.DismissScaleDialog) },
        )
    }

    if (uiState.showsRestartDialog) {
        RestartDeploymentDialog(
            deploymentName = uiState.deploymentName,
            onConfirm = { onAction(DeploymentDetailUiAction.ConfirmRestart) },
            onDismiss = { onAction(DeploymentDetailUiAction.DismissRestartDialog) },
        )
    }

    if (uiState.showsDeleteDialog) {
        DeleteResourceDialog(
            presentation = DeploymentsPresentation,
            name = uiState.deploymentName,
            namespace = uiState.namespace,
            onConfirm = { onAction(DeploymentDetailUiAction.ConfirmDelete) },
            onDismiss = { onAction(DeploymentDetailUiAction.DismissDeleteDialog) },
        )
    }
}

@PreviewScreenSizes
@Composable
private fun DeploymentDetailScreenPreview() {
    KubeNexusTheme {
        DeploymentDetailScreen(
            uiState = DeploymentDetailUiState(
                deploymentName = "web-frontend",
                namespace = "default",
                detail = DetailState(
                    details = DeploymentDetails(
                        name = "web-frontend",
                        namespace = "default",
                        creationTimestampMillis = System.currentTimeMillis(),
                        desiredReplicas = 3,
                        readyReplicas = 2,
                        availableReplicas = 2,
                        updatedReplicas = 3,
                        strategyType = "RollingUpdate",
                        minReadySeconds = null,
                        selectorMatchLabels = mapOf("app" to "web-frontend"),
                        labels = mapOf("app" to "web-frontend"),
                        annotations = emptyMap(),
                        conditions = emptyList(),
                        images = listOf("nginx:1.27", "registry.example.com/sidecar:v0.9"),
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
