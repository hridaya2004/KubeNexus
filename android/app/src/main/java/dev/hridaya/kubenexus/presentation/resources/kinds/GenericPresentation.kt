package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/**
 * Presents any kind declared with `ResourceKinds.generic`: a row of name, namespace and age,
 * and the shared generic detail screen. Adding such a kind to the UI is one instance of this
 * in the catalog.
 */
class GenericPresentation(
    override val kind: ResourceKind<GenericObjectSummary, GenericObjectDetails>,
    override val title: String,
    override val description: String,
    override val icon: ImageVector,
) : ResourcePresentation<GenericObjectSummary> {

    // There is no create screen for generic kinds yet.
    override val creatable: Boolean = false

    override fun row(item: GenericObjectSummary) = ResourceRow(
        id = item.id,
        name = item.name,
        namespace = item.namespace,
        createdAtMillis = item.creationTimestampMillis,
    )
}
