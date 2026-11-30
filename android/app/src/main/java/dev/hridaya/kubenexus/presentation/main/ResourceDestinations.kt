package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.namespaceOrNull
import dev.hridaya.kubenexus.presentation.deployments.detail.DeploymentDetailRoute
import dev.hridaya.kubenexus.presentation.deployments.detail.DeploymentDetailViewModel
import dev.hridaya.kubenexus.presentation.home.HomeViewModel
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailRoute
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailViewModel
import dev.hridaya.kubenexus.presentation.resources.CustomResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.detail.GenericDetailRoute
import dev.hridaya.kubenexus.presentation.resources.detail.GenericDetailViewModel
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorRoute
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorUiEffect
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorViewModel
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListRoute
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListViewModel
import dev.hridaya.kubenexus.presentation.services.detail.ServiceDetailRoute
import dev.hridaya.kubenexus.presentation.services.detail.ServiceDetailViewModel

/*
 * Maps resource screens to the composables that show them.
 *
 * Every kind is listed by the shared list screen. Kinds with purpose-built
 * detail or create screens (pod logs and exec, deployment scaling, service
 * port-forwarding, guided forms) are routed to them here, and only here.
 */

private val PODS = ResourceKinds.Pods.type.key
internal val NAMESPACES = ResourceKinds.Namespaces.type.key
private val DEPLOYMENTS = ResourceKinds.Deployments.type.key
private val SERVICES = ResourceKinds.Services.type.key

/**
 * The presentation for [typeKey]: a built-in one, or a custom resource once the cluster has
 * reported it. Null until then, for example when a custom resource screen is restored before the
 * cluster's API resources are, so the caller shows nothing for that moment.
 */
@Composable
private fun rememberPresentation(typeKey: String): ResourcePresentation<*>? {
    val custom by CustomResourceCatalog.presentations.collectAsStateWithLifecycle()
    return ResourceCatalog.find(typeKey) ?: custom.find { it.kind.type.key == typeKey }
}

@Composable
internal fun ResourceListDestination(
    screen: Screen.ResourceList,
    clusterId: String?,
    initialNamespace: String?,
    onNavigateBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation = rememberPresentation(screen.typeKey) ?: return
    val viewModel: ResourceListViewModel = hiltViewModel(
        creationCallback = { factory: ResourceListViewModel.Factory ->
            factory.create(presentation, clusterId, initialNamespace)
        },
    )
    ResourceListRoute(
        presentation = presentation,
        viewModel = viewModel,
        onNavigateBack = onNavigateBack,
        onOpenResource = { row ->
            onOpen(
                if (screen.typeKey == NAMESPACES) {
                    Screen.NamespaceResources(row.name)
                } else {
                    Screen.ResourceDetail(screen.typeKey, row.namespace, row.name)
                },
            )
        },
        onCreateResource = if (presentation.creatable) {
            { onOpen(Screen.CreateResource(screen.typeKey)) }
        } else {
            null
        },
        modifier = modifier,
    )
}

@Composable
internal fun ResourceDetailDestination(
    screen: Screen.ResourceDetail,
    onNavigateBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (screen.typeKey) {
        PODS -> {
            val viewModel: PodDetailViewModel = hiltViewModel(
                creationCallback = { factory: PodDetailViewModel.Factory ->
                    factory.create(podName = screen.name, namespace = screen.namespace)
                },
            )
            PodDetailRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                modifier = modifier
            )
        }

        DEPLOYMENTS -> {
            val viewModel: DeploymentDetailViewModel = hiltViewModel(
                creationCallback = { factory: DeploymentDetailViewModel.Factory ->
                    factory.create(deploymentName = screen.name, namespace = screen.namespace)
                },
            )
            DeploymentDetailRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                onNavigateToPodDetail = { podName, podNamespace ->
                    onOpen(Screen.ResourceDetail(PODS, podNamespace, podName))
                },
                modifier = modifier,
            )
        }

        SERVICES -> {
            val viewModel: ServiceDetailViewModel = hiltViewModel(
                creationCallback = { factory: ServiceDetailViewModel.Factory ->
                    factory.create(serviceName = screen.name, namespace = screen.namespace)
                },
            )
            ServiceDetailRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                modifier = modifier
            )
        }

        else -> {
            val presentation =
                rememberPresentation(screen.typeKey) as? GenericPresentation ?: return
            val viewModel: GenericDetailViewModel = hiltViewModel(
                creationCallback = { factory: GenericDetailViewModel.Factory ->
                    factory.create(
                        presentation.kind,
                        namespace = screen.namespace,
                        name = screen.name
                    )
                },
            )
            GenericDetailRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                onEdit = {
                    onOpen(
                        Screen.EditResource(
                            screen.typeKey,
                            screen.namespace,
                            screen.name
                        )
                    )
                },
                modifier = modifier
            )
        }
    }
}

@Composable
internal fun CreateResourceDestination(
    screen: Screen.CreateResource,
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (screen.typeKey) {
        PODS -> CreatePodOverlay(
            homeViewModel = homeViewModel,
            onDismiss = onDismiss,
            modifier = modifier
        )

        DEPLOYMENTS -> CreateDeploymentOverlay(
            homeViewModel = homeViewModel,
            onDismiss = onDismiss,
            modifier = modifier
        )

        SERVICES -> CreateServiceOverlay(
            homeViewModel = homeViewModel,
            onDismiss = onDismiss,
            modifier = modifier
        )

        else -> {
            val presentation = ResourceCatalog.of(screen.typeKey) as? GenericPresentation
                ?: error("No create screen is registered for '${screen.typeKey}'")
            DataObjectEditorDestination(
                kind = presentation.kind,
                editNamespace = null,
                editName = null,
                homeViewModel = homeViewModel,
                onDismiss = onDismiss,
                modifier = modifier,
            )
        }
    }
}

@Composable
internal fun EditResourceDestination(
    screen: Screen.EditResource,
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation = ResourceCatalog.of(screen.typeKey) as? GenericPresentation
        ?: error("No edit screen is registered for '${screen.typeKey}'")
    DataObjectEditorDestination(
        kind = presentation.kind,
        editNamespace = screen.namespace,
        editName = screen.name,
        homeViewModel = homeViewModel,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

@Composable
private fun DataObjectEditorDestination(
    kind: GenericKind,
    editNamespace: String?,
    editName: String?,
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalAppMessenger.current
    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val viewModel: DataObjectEditorViewModel = hiltViewModel(
        creationCallback = { factory: DataObjectEditorViewModel.Factory ->
            factory.create(
                kind = kind,
                clusterId = homeUiState.activeCluster?.id,
                namespace = editNamespace ?: namespaceOrNull(homeUiState.selectedNamespace)
                ?: "default",
                availableNamespaces = homeUiState.availableNamespaces,
                name = editName,
            )
        },
    )
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is DataObjectEditorUiEffect.Saved -> {
                    onDismiss()
                    effect.message?.let(messenger::show)
                }
            }
        }
    }
    DataObjectEditorRoute(viewModel = viewModel, onNavigateBack = onDismiss, modifier = modifier)
}
