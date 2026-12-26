package dev.hridaya.kubenexus.presentation.resources

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons

internal val WORKLOADS = R.string.resources_workloads
internal val NETWORKING = R.string.common_networking
internal val CONFIGURATION = R.string.resources_configuration

/** A titled group of kinds, as Home lists them. */
data class ResourceGroup(
    @param:StringRes val title: Int,
    val resources: List<ResourcePresentation<*>>,
    /** Kinds announced in the group but not supported yet. */
    val upcoming: List<UpcomingResource> = emptyList(),
)

data class UpcomingResource(
    val title: String,
    val description: UiText,
    val icon: ImageVector,
)

/** Every resource kind the app presents. Adding a kind to the UI starts here. */
object ResourceCatalog {

    val groups: List<ResourceGroup> = listOf(
        ResourceGroup(
            title = WORKLOADS,
            resources = listOf(
                PodsPresentation,
                DeploymentsPresentation,
                GenericPresentation(
                    ResourceKinds.ReplicaSets,
                    "ReplicaSets",
                    uiText(R.string.resources_maintain_a_stable_set_of),
                    AppIcons.Outlined.Widgets,
                    deletedWith = R.string.resources_with_all_its_pods,
                ),
                GenericPresentation(
                    ResourceKinds.StatefulSets,
                    "StatefulSets",
                    uiText(R.string.resources_pods_with_stable_identity_and),
                    AppIcons.Outlined.Dns,
                    changes = listOf(ObjectChange.Scale, ObjectChange.Restart),
                    deletedWith = R.string.resources_with_all_its_pods,
                ),
                GenericPresentation(
                    ResourceKinds.DaemonSets,
                    "DaemonSets",
                    uiText(R.string.resources_one_pod_on_every_node),
                    AppIcons.Outlined.Hub,
                    changes = listOf(ObjectChange.Restart),
                    deletedWith = R.string.resources_with_all_its_pods,
                ),
                GenericPresentation(
                    ResourceKinds.Jobs,
                    "Jobs",
                    uiText(R.string.resources_run_pods_to_completion),
                    AppIcons.Outlined.Work,
                    deletedWith = R.string.resources_with_all_its_pods,
                ),
                GenericPresentation(
                    ResourceKinds.CronJobs,
                    "CronJobs",
                    uiText(R.string.resources_jobs_on_a_schedule),
                    AppIcons.Outlined.Schedule,
                    changes = listOf(ObjectChange.RunNow, ObjectChange.Suspend),
                    deletedWith = R.string.resources_with_all_its_jobs,
                ),
            ),
        ),
        ResourceGroup(
            title = NETWORKING,
            resources = listOf(
                ServicesPresentation,
                GenericPresentation(
                    ResourceKinds.Ingresses,
                    "Ingresses",
                    uiText(R.string.resources_http_routes_into_services),
                    AppIcons.Outlined.Language,
                ),
            ),
        ),
        ResourceGroup(
            title = CONFIGURATION,
            resources = listOf(
                GenericPresentation(
                    kind = ResourceKinds.ConfigMaps,
                    title = "ConfigMaps",
                    description = uiText(R.string.resources_configuration_data_for_pods),
                    icon = AppIcons.Outlined.Tune,
                ),
                GenericPresentation(
                    kind = ResourceKinds.Secrets,
                    title = "Secrets",
                    description = uiText(R.string.resources_credentials_and_keys_hidden_until),
                    icon = AppIcons.Outlined.Lock,
                ),
            ),
        ),
        ResourceGroup(
            title = R.string.resources_storage,
            resources = listOf(
                GenericPresentation(
                    ResourceKinds.PersistentVolumeClaims,
                    "PersistentVolumeClaims",
                    uiText(R.string.resources_storage_requested_by_pods),
                    AppIcons.Outlined.Storage,
                    deletedWith = R.string.resources_with_its_data_unless_the,
                ),
            ),
        ),
        ResourceGroup(
            title = R.string.common_cluster,
            resources = listOf(
                GenericPresentation(
                    ResourceKinds.Namespaces,
                    "Namespaces",
                    uiText(R.string.resources_open_one_to_see_everything),
                    AppIcons.Outlined.Folder,
                    isDeletable = false,
                ),
                GenericPresentation(
                    ResourceKinds.Nodes,
                    "Nodes",
                    uiText(R.string.resources_machines_that_run_the_pods),
                    AppIcons.Outlined.Router,
                    changes = listOf(ObjectChange.Cordon),
                    isCreatable = false,
                    isDeletable = false,
                ),
            ),
        ),
    )

    val all: List<ResourcePresentation<*>> = groups.flatMap { it.resources }

    private val byKey: Map<String, ResourcePresentation<*>> = all.associateBy { it.key }

    /** The built-in presentation for [typeKey], or null for a kind that is not built in. */
    fun find(typeKey: String): ResourcePresentation<*>? = byKey[typeKey]

    /** The presentation for [ResourceType.key]; navigation routes carry the key. */
    fun of(typeKey: String): ResourcePresentation<*> =
        checkNotNull(byKey[typeKey]) { "No presentation is registered for '$typeKey'" }
}
