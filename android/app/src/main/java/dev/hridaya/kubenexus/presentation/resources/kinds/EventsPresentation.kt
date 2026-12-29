package dev.hridaya.kubenexus.presentation.resources.kinds

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.EventSummary
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.uiPlural
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ObjectKind
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.ui.icons.AppIcons

/**
 * What happens in the cluster. A row opens the object its event is about, so this kind is not in
 * the catalog, whose kinds have a page of their own.
 */
object EventsPresentation : ResourcePresentation<EventSummary> {

    override val kind: ResourceKind<EventSummary, K8sEventSummary> = ResourceKinds.Events
    override val title = "Events"
    override val description = uiText(R.string.resources_what_happens_in_the_cluster)
    override val icon: ImageVector = AppIcons.Outlined.Event
    override val isCreatable = false

    override fun row(item: EventSummary): ResourceRow {
        val event = item.event
        val isWarning = event.type == "Warning"
        val reason = event.reason.orEmpty()
        return ResourceRow(
            id = item.id,
            name = item.name,
            namespace = item.namespace,
            status = if (isWarning) StatusTone.Warning else StatusTone.Healthy,
            statusLabel = uiText(if (isWarning) R.string.resources_warning else R.string.resources_normal),
            badge = event.involvedKind?.let(::uiText),
            details = listOfNotNull(
                RowDetail(
                    if (event.count > 1) {
                        uiPlural(R.plurals.resources_reason_times, event.count, reason, event.count)
                    } else {
                        uiText(reason)
                    },
                ),
                event.message?.let { RowDetail(it) },
            ),
            createdAtMillis = item.creationTimestampMillis,
            searchTerms = listOfNotNull(event.reason, event.message, event.involvedKind),
            opens = event.involvedKind?.let { ObjectKind(item.involvedGroup, it) },
        )
    }
}
