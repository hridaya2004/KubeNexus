package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

/**
 * Presents any kind declared with `ResourceKinds.generic`: a row of name, namespace and age,
 * and the shared generic detail screen. Adding such a kind to the UI is one instance of this
 * in the catalog.
 */
class GenericPresentation(
    override val kind: GenericKind,
    override val title: String,
    override val description: UiText,
    override val icon: ImageVector,
    override val isCreatable: Boolean = true,
) : ResourcePresentation<GenericObjectSummary> {

    override fun row(item: GenericObjectSummary) = ResourceRow(
        id = item.id,
        name = item.name,
        namespace = item.namespace,
        createdAtMillis = item.creationTimestampMillis,
    )
}
