package dev.hridaya.kubenexus.presentation.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * An entry of the navigation back stack. [TopLevel] is always the first and holds the tab
 * bar; every other screen opens over it.
 *
 * Resource screens name their kind by [dev.hridaya.kubenexus.domain.model.resource.ResourceType.key],
 * so one entry type serves every kind and a new kind needs no new navigation state.
 */
@Serializable
sealed interface Screen : NavKey {

    @Serializable
    data object TopLevel : Screen

    @Serializable
    data class ResourceList(val typeKey: String) : Screen

    @Serializable
    data class ResourceDetail(val typeKey: String, val namespace: String, val name: String) : Screen

    @Serializable
    data class CreateResource(val typeKey: String) : Screen

    @Serializable
    data class EditResource(val typeKey: String, val namespace: String, val name: String) : Screen

    /** Everything inside one namespace, grouped by kind. */
    @Serializable
    data class NamespaceResources(val name: String) : Screen

    @Serializable
    data object ManageClusters : Screen

    @Serializable
    data object Logcat : Screen

    @Serializable
    data object OpenSourceLicenses : Screen
}

/** Whether the screen shows data of the active cluster, and so cannot outlive a change of it. */
val Screen.isClusterBound: Boolean
    get() = when (this) {
        is Screen.ResourceList,
        is Screen.NamespaceResources,
        is Screen.ResourceDetail,
        is Screen.CreateResource,
        is Screen.EditResource -> true

        Screen.TopLevel,
        Screen.ManageClusters,
        Screen.Logcat,
        Screen.OpenSourceLicenses -> false
    }
