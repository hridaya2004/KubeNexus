package dev.hridaya.kubenexus.presentation.deployments.detail.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.resources.detail.EventCard

/**
 * Recent Deployment events.
 * The section title carries the event count; each row shows its own age, so
 * the latest event's age is always the first row's. Ages render from
 * [K8sEventSummary.lastTimestampMillis] on every composition instead of a
 * frozen preformatted string, matching how pod rows behave.
 */
@Composable
internal fun DeploymentEventsSection(
    events: List<K8sEventSummary>,
    modifier: Modifier = Modifier,
) {
    SegmentedListSection(
        title = stringResource(R.string.deployments_events_with_count, events.size),
        modifier = modifier,
    ) {
        events.forEachIndexed { index, event ->
            EventCard(event = event, shape = segmentedShape(index, events.size))
        }
    }
}
