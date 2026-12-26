package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.create.startDraft
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.create.CreateResourceRoute
import dev.hridaya.kubenexus.presentation.deployments.detail.DeploymentDetailRoute
import dev.hridaya.kubenexus.presentation.deployments.detail.DeploymentDetailViewModel
import dev.hridaya.kubenexus.presentation.deployments.logs.DeploymentLogsRoute
import dev.hridaya.kubenexus.presentation.deployments.logs.DeploymentLogsViewModel
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailRoute
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailTab
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailViewModel
import dev.hridaya.kubenexus.presentation.resources.ObjectKind
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.detail.GenericDetailRoute
import dev.hridaya.kubenexus.presentation.resources.detail.GenericDetailViewModel
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorRoute
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorUiEffect
import dev.hridaya.kubenexus.presentation.resources.edit.DataObjectEditorViewModel
import dev.hridaya.kubenexus.presentation.resources.edit.ManifestEditorRoute
import dev.hridaya.kubenexus.presentation.resources.edit.ManifestEditorViewModel
import dev.hridaya.kubenexus.presentation.resources.kinds.EventsPresentation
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
 * port-forwarding, the data editor) are routed to them here, and only here.
 */

private val PODS = ResourceKinds.Pods.type.key
private val NAMESPACES = ResourceKinds.Namespaces.type.key
private val DEPLOYMENTS = ResourceKinds.Deployments.type.key
private val CONFIG_MAPS = ResourceKinds.ConfigMaps.type.key
private val SECRETS = ResourceKinds.Secrets.type.key
private val SERVICES = ResourceKinds.Services.type.key

/**
 * The presentation for [typeKey]: a built-in one, or a custom resource once the cluster has
 * reported it. Null until then, for example when a custom resource screen is restored before the
 * cluster's API resources are, so the caller shows nothing for that moment.
 */
private fun List<GenericPresentation>.presentationOf(typeKey: String): ResourcePresentation<*>? =
    ResourceCatalog.find(typeKey)
        ?: EventsPresentation.takeIf { it.key == typeKey }
        ?: find { it.key == typeKey }

/** Where [resource] is shown, or null for a kind the active cluster does not have. */
internal fun screenOf(resource: ManagedResource, allKinds: List<GenericPresentation>): Screen? =
    screenOf(ObjectKind(resource.group, resource.kind), resource.namespace, resource.name, allKinds)

private fun screenOf(
    objectKind: ObjectKind,
    namespace: String,
    name: String,
    allKinds: List<GenericPresentation>,
): Screen? {
    val type = (ResourceCatalog.all + allKinds).map { it.kind.type }
        .find { it.group == objectKind.group && it.kind == objectKind.kind } ?: return null
    return if (type.key == NAMESPACES) {
        Screen.NamespaceResources(name)
    } else {
        Screen.ResourceDetail(type.key, if (type.isNamespaced) namespace else "", name)
    }
}

@Composable
internal fun ResourceListDestination(
    screen: Screen.ResourceList,
    customResources: List<GenericPresentation>,
    onNavigateBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation = customResources.presentationOf(screen.typeKey) ?: return
    val viewModel: ResourceListViewModel = hiltViewModel(
        creationCallback = { factory: ResourceListViewModel.Factory -> factory.create(presentation) },
    )
    ResourceListRoute(
        presentation = presentation,
        viewModel = viewModel,
        initialSort = screen.sort,
        onNavigateBack = onNavigateBack,
        onOpenResource = { row ->
            val opened = row.opens
            if (opened != null) {
                screenOf(opened, row.namespace, row.name, customResources)?.let(onOpen)
            } else {
                onOpen(
                    if (screen.typeKey == NAMESPACES) {
                        Screen.NamespaceResources(row.name)
                    } else {
                        Screen.ResourceDetail(screen.typeKey, row.namespace, row.name)
                    },
                )
            }
        },
        onOpenLogs = { row ->
            onOpen(Screen.ResourceDetail(screen.typeKey, row.namespace, row.name, shouldOpenLogs = true))
        },
        onCreateResource = if (presentation.isCreatable) {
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
    customResources: List<GenericPresentation>,
    onNavigateBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (screen.typeKey) {
        PODS -> {
            val viewModel: PodDetailViewModel = hiltViewModel(
                creationCallback = { factory: PodDetailViewModel.Factory ->
                    factory.create(
                        podName = screen.name,
                        namespace = screen.namespace,
                    )
                },
            )
            var hasOpenedLogs by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                if (screen.shouldOpenLogs && !hasOpenedLogs) {
                    hasOpenedLogs = true
                    viewModel.onAction(PodDetailUiAction.SelectTab(PodDetailTab.LOGS))
                }
            }
            PodDetailRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                modifier = modifier,
            )
        }

        DEPLOYMENTS -> if (screen.shouldOpenLogs) {
            val viewModel: DeploymentLogsViewModel = hiltViewModel(
                creationCallback = { factory: DeploymentLogsViewModel.Factory ->
                    factory.create(deploymentName = screen.name, namespace = screen.namespace)
                },
            )
            DeploymentLogsRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                modifier = modifier,
            )
        } else {
            val viewModel: DeploymentDetailViewModel = hiltViewModel(
                creationCallback = { factory: DeploymentDetailViewModel.Factory ->
                    factory.create(deploymentName = screen.name, namespace = screen.namespace)
                },
            )
            DeploymentDetailRoute(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                onOpenLogs = { onOpen(screen.copy(shouldOpenLogs = true)) },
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
                onOpenPod = { pod ->
                    onOpen(Screen.ResourceDetail(PODS, pod.namespace, pod.name))
                },
                modifier = modifier,
            )
        }

        else -> {
            val presentation =
                customResources.presentationOf(screen.typeKey) as? GenericPresentation ?: return
            val viewModel: GenericDetailViewModel = hiltViewModel(
                creationCallback = { factory: GenericDetailViewModel.Factory ->
                    factory.create(
                        presentation.kind,
                        namespace = screen.namespace,
                        name = screen.name,
                    )
                },
            )
            GenericDetailRoute(
                presentation = presentation,
                viewModel = viewModel,
                onNavigateBack = onNavigateBack,
                onOpenPod = { pod ->
                    onOpen(Screen.ResourceDetail(PODS, pod.namespace, pod.name))
                },
                onEdit = { asManifest ->
                    onOpen(
                        Screen.EditResource(
                            screen.typeKey,
                            screen.namespace,
                            screen.name,
                            asManifest,
                        ),
                    )
                },
                modifier = modifier,
            )
        }
    }
}

@Composable
internal fun CreateResourceDestination(
    screen: Screen.CreateResource,
    customResources: List<GenericPresentation>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (screen.typeKey) {
        // A Secret must stay out of the generic form, which shows every value in its review.
        CONFIG_MAPS, SECRETS -> DataObjectEditorDestination(
            kind = if (screen.typeKey == SECRETS) ResourceKinds.Secrets else ResourceKinds.ConfigMaps,
            editNamespace = null,
            editName = null,
            onDismiss = onDismiss,
            modifier = modifier,
        )

        else -> {
            val presentation = customResources.presentationOf(screen.typeKey) ?: return
            CreateResourceRoute(startDraft(presentation.kind.type), onDismiss, modifier)
        }
    }
}

@Composable
internal fun EditResourceDestination(
    screen: Screen.EditResource,
    customResources: List<GenericPresentation>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation =
        customResources.presentationOf(screen.typeKey) as? GenericPresentation ?: return
    if (screen.shouldEditAsManifest) {
        ManifestEditorDestination(
            kind = presentation.kind,
            namespace = screen.namespace,
            name = screen.name,
            onDismiss = onDismiss,
            modifier = modifier,
        )
    } else {
        DataObjectEditorDestination(
            kind = presentation.kind,
            editNamespace = screen.namespace,
            editName = screen.name,
            onDismiss = onDismiss,
            modifier = modifier,
        )
    }
}

@Composable
private fun ManifestEditorDestination(
    kind: GenericKind,
    namespace: String,
    name: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ManifestEditorViewModel = hiltViewModel(
        creationCallback = { factory: ManifestEditorViewModel.Factory ->
            factory.create(kind = kind, namespace = namespace, name = name)
        },
    )
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { onDismiss() }
    }
    ManifestEditorRoute(viewModel = viewModel, onNavigateBack = onDismiss, modifier = modifier)
}

@Composable
private fun DataObjectEditorDestination(
    kind: GenericKind,
    editNamespace: String?,
    editName: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalAppMessenger.current
    val viewModel: DataObjectEditorViewModel = hiltViewModel(
        creationCallback = { factory: DataObjectEditorViewModel.Factory ->
            factory.create(kind = kind, namespace = editNamespace, name = editName)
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
