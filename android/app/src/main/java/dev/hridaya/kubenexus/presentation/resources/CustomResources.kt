package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import dev.hridaya.kubenexus.domain.model.APIResource
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** API groups the Kubernetes distribution itself serves; everything else is taken to be a custom resource. */
private val BUILT_IN_GROUPS = setOf(
    "", "apps", "batch", "autoscaling", "policy", "extensions",
    "admissionregistration.k8s.io", "apiextensions.k8s.io", "apiregistration.k8s.io",
    "authentication.k8s.io", "authorization.k8s.io", "certificates.k8s.io",
    "coordination.k8s.io", "discovery.k8s.io", "events.k8s.io",
    "flowcontrol.apiserver.k8s.io", "internal.apiserver.k8s.io", "networking.k8s.io",
    "node.k8s.io", "rbac.authorization.k8s.io", "resource.k8s.io", "scheduling.k8s.io",
    "storage.k8s.io", "metrics.k8s.io",
)

/**
 * The custom resources among [apiResources], shown through the generic list and detail screens.
 *
 * shortcut: custom resources are told apart by their API group, not by listing the cluster's
 * CustomResourceDefinitions, so a CRD in a `*.k8s.io` group that is not named above shows too;
 * upgrade if that matters.
 */
fun customResourcePresentations(apiResources: List<APIResource>): List<GenericPresentation> =
    apiResources
        .asSequence()
        .map { it.copy(group = it.group.ifBlank { it.groupVersion.substringBefore('/', "") }) }
        .filter { it.group !in BUILT_IN_GROUPS && '/' !in it.name }
        .filter { "list" in it.verbs && "get" in it.verbs }
        .map { it.copy(version = it.version.ifBlank { it.groupVersion.substringAfter('/') }) }
        .distinctBy { "${it.group}/${it.name}" }
        .sortedBy { it.kind.lowercase() }
        .map { resource ->
            GenericPresentation(
                kind = ResourceKinds.generic(
                    ResourceType(
                        group = resource.group,
                        version = resource.version,
                        plural = resource.name,
                        kind = resource.kind,
                        namespaced = resource.namespaced,
                    ),
                ),
                title = resource.kind,
                description = resource.name,
                icon = Icons.Outlined.Extension,
                creatable = false,
            )
        }
        .toList()

/**
 * The custom resources of the active cluster. Screens look kinds up here by
 * [ResourceType.key] because, unlike [ResourceCatalog], they are only known once the cluster has
 * been asked.
 */
object CustomResourceCatalog {

    private val current = MutableStateFlow<List<GenericPresentation>>(emptyList())

    val presentations: StateFlow<List<GenericPresentation>> = current.asStateFlow()

    fun update(presentations: List<GenericPresentation>) {
        current.value = presentations
    }
}
