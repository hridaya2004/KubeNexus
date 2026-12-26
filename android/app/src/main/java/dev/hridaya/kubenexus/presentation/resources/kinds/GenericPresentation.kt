package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.ObjectChange
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/**
 * Presents any kind declared with `ResourceKinds.generic`: a row of name, namespace, age and,
 * where the kind has one, status, and the shared generic detail screen. Adding such a kind to the UI is one instance of this
 * in the catalog.
 */
class GenericPresentation(
    override val kind: GenericKind,
    override val title: String,
    override val description: UiText,
    override val icon: ImageVector,
    /** What else the page of an object offers besides deleting it. */
    val changes: List<ObjectChange> = emptyList(),
    override val isCreatable: Boolean = true,
    override val isDeletable: Boolean = true,
    @get:StringRes override val deletedWith: Int? = null,
) : ResourcePresentation<GenericObjectSummary> {

    override fun row(item: GenericObjectSummary) = ResourceRow(
        id = item.id,
        name = item.name,
        namespace = item.namespace,
        status = item.status?.tone,
        statusLabel = item.status?.label,
        badge = item.status?.label.takeIf { (item.status as? ObjectStatus.Schedule)?.isSuspended == true },
        details = listOfNotNull(item.status?.detail),
        createdAtMillis = item.creationTimestampMillis,
        searchTerms = listOfNotNull((item.status as? ObjectStatus.Schedule)?.cron),
    )
}
