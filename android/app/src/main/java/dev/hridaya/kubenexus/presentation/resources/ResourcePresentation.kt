package dev.hridaya.kubenexus.presentation.resources

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.presentation.common.UiText

/**
 * How one resource kind appears in the shared screens: its names, its icon and
 * how a summary becomes a list row.
 *
 * This is the presentation counterpart of the data layer's codec. A kind with
 * one of these is listed, searched, filtered and refreshed by the shared list
 * screen without any screen code of its own.
 */
interface ResourcePresentation<Summary : KubeObjectSummary> : Favourite {

    val kind: ResourceKind<Summary, *>

    /** The key the kind is routed and stored under. */
    override val key: String
        get() = kind.type.key

    val isNamespaced: Boolean
        get() = kind.type.isNamespaced

    /** Plural, as used for screen titles: "Services". */
    override val title: String

    /** Singular, as used in actions and messages: "Service". */
    val singularTitle: String
        get() = kind.type.kind

    /** One line on what the kind is for, shown on Home. */
    override val description: UiText

    val icon: ImageVector

    /**
     * Whether the app can create this kind. The shared screens offer "add" only when it can;
     * a kind without a create screen is listed and described but not created.
     */
    val isCreatable: Boolean
        get() = true

    /** Whether the list offers to open an object's logs. */
    val hasLogs: Boolean
        get() = false

    /** Whether the app offers to delete an object of this kind. */
    val isDeletable: Boolean
        get() = false

    /** What goes with a deleted object, for the question asked first: "with all its pods". */
    @get:StringRes
    val deletedWith: Int?
        get() = null

    fun row(item: Summary): ResourceRow
}
