package dev.hridaya.kubenexus.presentation.deployments.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
            SegmentedListSection(title = "Selector") { MetadataEntriesCard(details.selectorMatchLabels) }
        }

        if (details.conditions.isNotEmpty()) {
            SegmentedListSection(title = "Conditions") {
                SegmentedColumn(items = details.conditions) {
                    ConditionRow(it.type, it.status, it.reason, it.lastUpdateMillis)
                }
            }
        }

        val strategy = listOfNotNull(
            details.strategyType?.let { Fact("Type", it) },
            details.minReadySeconds?.let { Fact("Min ready seconds", "$it") },
        )
        if (strategy.isNotEmpty()) {
            SegmentedListSection(title = "Strategy") {
                SegmentedColumn(items = listOf(strategy)) { FactGrid(it) }
            }
        }

        if (details.labels.isNotEmpty()) {
            SegmentedListSection(title = "Labels") { MetadataEntriesCard(details.labels) }
        }

        if (details.annotations.isNotEmpty()) {
            SegmentedListSection(title = "Annotations") { MetadataEntriesCard(details.annotations) }
        }

        if (details.events.isNotEmpty()) {
            DeploymentEventsSection(events = details.events)
        }
    }
}
