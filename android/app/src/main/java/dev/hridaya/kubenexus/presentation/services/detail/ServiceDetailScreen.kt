package dev.hridaya.kubenexus.presentation.services.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ServiceDetails
import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.aboveSnackbar
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.DeleteResourceButton
import dev.hridaya.kubenexus.presentation.common.components.MetadataEntriesCard
import dev.hridaya.kubenexus.presentation.common.components.ObjectMetadataCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.rememberNotificationPermissionRequest
import dev.hridaya.kubenexus.presentation.portforward.ForwardedPortsSection
import dev.hridaya.kubenexus.presentation.portforward.PortForwardUiState
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsUiAction
import dev.hridaya.kubenexus.presentation.portforward.sessions.PortForwardSessionsViewModel
import dev.hridaya.kubenexus.presentation.resources.DeleteResourceDialog
import dev.hridaya.kubenexus.presentation.resources.detail.DetailScaffold
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.presentation.resources.detail.EventsAccordion
import dev.hridaya.kubenexus.presentation.resources.detail.PodsAccordion
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.presentation.services.detail.components.ServiceExternalIpsCard
import dev.hridaya.kubenexus.presentation.services.detail.components.ServiceOverviewCard
import dev.hridaya.kubenexus.presentation.services.detail.components.ServicePortForwardDialog
import dev.hridaya.kubenexus.presentation.services.detail.components.ServicePortsCard
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ServiceDetailRoute(
    viewModel: ServiceDetailViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPod: (Pod) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val servicePortForwardViewModel: ServicePortForwardViewModel = hiltViewModel(
        key = "port_forward_service_${uiState.namespace}_${uiState.serviceName}",
        creationCallback = { factory: ServicePortForwardViewModel.Factory ->
            factory.create(
                serviceName = uiState.serviceName,
                namespace = uiState.namespace,
            )
        },
    )
    val messenger = LocalAppMessenger.current
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ServiceDetailUiEffect.NavigateBack -> onNavigateBack()
                is ServiceDetailUiEffect.ShowSnackbar -> messenger.show(effect.message)
            }
        }
    }
    val portForwardUiState by servicePortForwardViewModel.uiState.collectAsStateWithLifecycle()
    val portForwardSessionsViewModel: PortForwardSessionsViewModel = hiltViewModel()
    val requestNotificationPermission = rememberNotificationPermissionRequest()

    ServiceDetailScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        portForwardUiState = portForwardUiState,
        onPortForwardStart = { localPort, servicePort ->
            uiState.detail.details?.let { service ->
                requestNotificationPermission()
                servicePortForwardViewModel.start(service, localPort, servicePort)
            }
        },
        onPortForwardAction = portForwardSessionsViewModel::onAction,
        onPortForwardDismissError = servicePortForwardViewModel::dismissError,
        onOpenPod = onOpenPod,
        modifier = modifier,
    )
}

@Composable
fun ServiceDetailScreen(
    uiState: ServiceDetailUiState,
    onAction: (ServiceDetailUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    portForwardUiState: PortForwardUiState = PortForwardUiState(),
    onPortForwardStart: (localPort: Int, servicePort: Int) -> Unit = { _, _ -> },
    onPortForwardAction: (PortForwardSessionsUiAction) -> Unit = {},
    onPortForwardDismissError: () -> Unit = {},
    onOpenPod: (Pod) -> Unit = {},
) {
    val detail = uiState.detail
    DetailScaffold(
        name = uiState.serviceName,
        namespace = uiState.namespace,
        state = detail,
        onRefresh = { onAction(ServiceDetailUiAction.Refresh) },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        floatingActionButton = {
            if (detail.details != null) {
                MediumExtendedFloatingActionButton(
                    onClick = { onAction(ServiceDetailUiAction.ShowPortForwardDialog(true)) },
                    modifier = Modifier.aboveSnackbar(),
                    icon = {
                        Icon(
                            AppIcons.Outlined.SwapHoriz,
                            contentDescription = stringResource(R.string.services_port_forward),
                        )
                    },
                    text = { Text(stringResource(R.string.services_port_forward)) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
    ) { service, bottomInset ->
        ServiceDetailContent(
            service = service,
            forwards = portForwardUiState.forwards,
            onPortForwardAction = onPortForwardAction,
            bottomInset = bottomInset,
            modifier = Modifier.fillMaxSize(),
            events = {
                EventsAccordion(
                    events = detail.events,
                    onRetry = { onAction(ServiceDetailUiAction.LoadEvents) },
                )
            },
            end = {
                DeleteResourceButton(
                    text = stringResource(R.string.resources_delete_named, ServicesPresentation.singularTitle),
                    onClick = { onAction(ServiceDetailUiAction.ShowDeleteDialog(true)) },
                    enabled = !uiState.isDeleting,
                )
            },
        ) {
            PodsAccordion(
                pods = detail.pods,
                onLoad = { onAction(ServiceDetailUiAction.LoadPods) },
                onOpen = onOpenPod,
            )
        }
    }

    if (uiState.showsPortForwardDialog && detail.details != null) {
        ServicePortForwardDialog(
            service = detail.details,
            uiState = portForwardUiState,
            onStart = onPortForwardStart,
            onDismissError = onPortForwardDismissError,
            onDismiss = { onAction(ServiceDetailUiAction.ShowPortForwardDialog(false)) },
        )
    }

    if (uiState.showsDeleteDialog) {
        DeleteResourceDialog(
            presentation = ServicesPresentation,
            name = uiState.serviceName,
            namespace = uiState.namespace,
            onConfirm = { onAction(ServiceDetailUiAction.ConfirmDelete) },
            onDismiss = { onAction(ServiceDetailUiAction.ShowDeleteDialog(false)) },
        )
    }
}

@Composable
private fun ServiceDetailContent(
    service: ServiceDetails,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    forwards: List<ActivePortForwardSession> = emptyList(),
    onPortForwardAction: (PortForwardSessionsUiAction) -> Unit = {},
    events: @Composable () -> Unit,
    end: @Composable () -> Unit,
    pods: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .padding(bottom = 112.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ServiceOverviewCard(
            service = service,
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedPresence(forwards.takeIf { it.isNotEmpty() }) { active ->
            ForwardedPortsSection(
                forwards = active,
                onAction = onPortForwardAction,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (service.ports.isNotEmpty()) {
            ServicePortsCard(
                ports = service.ports,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        pods()

        SegmentedListSection(title = stringResource(R.string.common_selector)) {
            if (service.selector.isEmpty()) {
                Text(
                    text = stringResource(R.string.services_no_selector),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                MetadataEntriesCard(service.selector)
            }
        }

        if (service.externalIPs.isNotEmpty()) {
            ServiceExternalIpsCard(
                externalIPs = service.externalIPs,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        ObjectMetadataCard(
            labels = service.labels,
            annotations = service.annotations,
            modifier = Modifier.fillMaxWidth(),
        )

        events()

        end()
    }
}

@PreviewScreenSizes
@Composable
private fun ServiceDetailScreenPreview() {
    KubeNexusTheme {
        ServiceDetailScreen(
            uiState = ServiceDetailUiState(
                serviceName = "web-frontend",
                namespace = "default",
                detail = DetailState(
                    details = ServiceDetails(
                        name = "web-frontend",
                        namespace = "default",
                        creationTimestampMillis = System.currentTimeMillis(),
                        type = "NodePort",
                        clusterIP = "10.96.0.42",
                        clusterIPs = listOf("10.96.0.42"),
                        externalIPs = listOf("203.0.113.7"),
                        selector = mapOf("app" to "web"),
                        ports = listOf(
                            ServicePortDetail(
                                port = 80,
                                targetPort = 8080,
                                nodePort = 31580,
                                protocol = "TCP",
                                name = "http",
                            ),
                        ),
                        labels = mapOf("app" to "web"),
                        annotations = emptyMap(),
                    ),
                    isLoading = false,
                ),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
