package dev.hridaya.kubenexus.presentation.deployments.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.presentation.common.components.ConditionRow
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.MetadataEntriesCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection

/** Everything below the overview cards: selector, conditions, strategy, metadata and events. */
@Composable
internal fun DeploymentDetailsSection(
    details: DeploymentDetails,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier,
    ) {
        if (details.selectorMatchLabels.isNotEmpty()) {
            SegmentedListSection(title = stringResource(R.string.common_selector)) {
                MetadataEntriesCard(details.selectorMatchLabels)
            }
        }

        if (details.conditions.isNotEmpty()) {
            SegmentedListSection(title = stringResource(R.string.common_conditions)) {
                SegmentedColumn(items = details.conditions) {
                    ConditionRow(it.type, it.status, it.reason, it.lastUpdateMillis)
                }
            }
        }

        val strategy = listOfNotNull(
            details.strategyType?.let { Fact(stringResource(R.string.common_type), it) },
            details.minReadySeconds?.let { Fact(stringResource(R.string.deployments_min_ready_seconds), "$it") },
        )
        if (strategy.isNotEmpty()) {
            SegmentedListSection(title = stringResource(R.string.deployments_strategy)) {
                SegmentedColumn(items = listOf(strategy)) { FactGrid(it) }
            }
        }

        if (details.labels.isNotEmpty()) {
            SegmentedListSection(title = stringResource(R.string.common_labels)) { MetadataEntriesCard(details.labels) }
        }

        if (details.annotations.isNotEmpty()) {
            SegmentedListSection(title = stringResource(R.string.common_annotations)) {
                MetadataEntriesCard(details.annotations)
            }
        }

        val events = details.events
        if (events == null) {
            SegmentedListSection(title = stringResource(R.string.common_events)) {
                Text(stringResource(R.string.resources_couldnt_load))
            }
        } else if (events.isNotEmpty()) {
            DeploymentEventsSection(events = events)
        }
    }
}
