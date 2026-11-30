package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation

/** A titled group of kinds, as Home lists them. */
data class ResourceGroup(
    val title: String,
    val resources: List<ResourcePresentation<*>>,
    /** Kinds announced in the group but not supported yet. */
    val upcoming: List<UpcomingResource> = emptyList(),
)

data class UpcomingResource(
    val title: String,
    val description: String,
    val icon: ImageVector,
)

/** Every resource kind the app presents. Adding a kind to the UI starts here. */
object ResourceCatalog {

    val groups: List<ResourceGroup> = listOf(
        ResourceGroup(
            title = "Workloads",
            resources = listOf(
                PodsPresentation,
                DeploymentsPresentation,
                readOnly(
                    ResourceKinds.ReplicaSets,
                    "ReplicaSets",
                    "Maintain a stable set of replica Pods",
                    Icons.Outlined.Widgets
                ),
                readOnly(
                    ResourceKinds.StatefulSets,
                    "StatefulSets",
                    "Pods with stable identity and storage",
                    Icons.Outlined.Dns
                ),
                readOnly(
                    ResourceKinds.DaemonSets,
                    "DaemonSets",
                    "One Pod on every node",
                    Icons.Outlined.Hub
                ),
                readOnly(ResourceKinds.Jobs, "Jobs", "Run Pods to completion", Icons.Outlined.Work),
                readOnly(
                    ResourceKinds.CronJobs,
                    "CronJobs",
                    "Jobs on a schedule",
                    Icons.Outlined.Schedule
                ),
            ),
        ),
        ResourceGroup(
            title = "Networking",
            resources = listOf(
                ServicesPresentation,
                readOnly(
                    ResourceKinds.Ingresses,
                    "Ingresses",
                    "HTTP routes into Services",
                    Icons.Outlined.Language
                ),
            ),
        ),
        ResourceGroup(
            title = "Configuration",
            resources = listOf(
                GenericPresentation(
                    kind = ResourceKinds.ConfigMaps,
                    title = "ConfigMaps",
                    description = "Configuration data for Pods",
                    icon = Icons.Outlined.Tune,
                ),
                GenericPresentation(
                    kind = ResourceKinds.Secrets,
                    title = "Secrets",
                    description = "Credentials and keys, hidden until revealed",
                    icon = Icons.Outlined.Lock,
                ),
            ),
        ),
        ResourceGroup(
            title = "Storage",
            resources = listOf(
                readOnly(
                    ResourceKinds.PersistentVolumeClaims,
                    "PersistentVolumeClaims",
                    "Storage requested by Pods",
                    Icons.Outlined.Storage
                ),
            ),
        ),
        ResourceGroup(
            title = "Cluster",
            resources = listOf(
                readOnly(
                    ResourceKinds.Namespaces,
                    "Namespaces",
                    "Open one to see everything inside it",
                    Icons.Outlined.Folder
                ),
            ),
        ),
    )

    /** A kind listed and described through the generic screens but not created from the app. */
    private fun readOnly(kind: GenericKind, title: String, description: String, icon: ImageVector) =
        GenericPresentation(
            kind = kind,
            title = title,
            description = description,
            icon = icon,
            creatable = false
        )

    val all: List<ResourcePresentation<*>> = groups.flatMap { it.resources }

    private val byKey: Map<String, ResourcePresentation<*>> = all.associateBy { it.kind.type.key }

    /** The built-in presentation for [typeKey], or null for a kind that is not built in. */
    fun find(typeKey: String): ResourcePresentation<*>? = byKey[typeKey]

    /** The presentation for [ResourceType.key]; navigation routes carry the key. */
    fun of(typeKey: String): ResourcePresentation<*> =
        checkNotNull(byKey[typeKey]) { "No presentation is registered for '$typeKey'" }
}
