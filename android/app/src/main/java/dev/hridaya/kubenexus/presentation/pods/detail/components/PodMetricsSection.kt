package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.presentation.common.formatBytes
import dev.hridaya.kubenexus.presentation.common.formatCores
import dev.hridaya.kubenexus.presentation.pods.detail.MetricsRange
import kotlin.math.roundToLong

/** CPU and memory over [selectedRange], one chart each. */
@Composable
fun PodMetricsSection(
    samples: List<PodMetricSample>,
    selectedRange: MetricsRange,
    isLoading: Boolean,
    onSelectRange: (MetricsRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowed = remember(samples, selectedRange) { selectedRange.window(samples) }
    Column(modifier = modifier) {
        SectionTitle(text = stringResource(R.string.pods_resource_usage), modifier = Modifier.padding(bottom = 6.dp))
        SingleChoiceButtonGroup(
            options = MetricsRange.entries,
            selected = selectedRange,
            label = { stringResource(it.label) },
            onSelect = onSelectRange,
        )
        Spacer(Modifier.height(8.dp))
        if (windowed.size < 2) {
            Text(
                text = if (isLoading || windowed.isEmpty()) {
                    stringResource(R.string.pods_collecting_usage_samples)
                } else {
                    stringResource(R.string.pods_not_enough_samples_yet)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val cardModifier = Modifier
                    .weight(1f)
                    .widthIn(min = 140.dp * LocalDensity.current.fontScale)
                UsageChart(
                    label = stringResource(R.string.common_cpu),
                    values = windowed.map { it.cpuCores },
                    format = ::formatCores,
                    color = MaterialTheme.colorScheme.primary,
                    range = selectedRange,
                    modifier = cardModifier,
                )
                UsageChart(
                    label = stringResource(R.string.common_memory),
                    values = windowed.map { it.memoryBytes.toDouble() },
                    format = { formatBytes(it.roundToLong()) },
                    color = MaterialTheme.colorScheme.tertiary,
                    range = selectedRange,
                    modifier = cardModifier,
                )
            }
        }
    }
}
