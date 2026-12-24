package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.pods.detail.MetricsRange

/** The latest of [values], large, over a line of all of them drawn from zero to their peak. */
@Composable
internal fun UsageChart(
    label: String,
    values: List<Double>,
    format: (Double) -> String,
    color: Color,
    range: MetricsRange,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val latest = format(values.last())
    val peak = format(values.max())
    Surface(
        shape = MaterialTheme.shapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.clearAndSetSemantics {
            contentDescription = resources.getString(
                R.string.pods_now_peak_over_the_last,
                label,
                latest,
                peak,
                resources.getString(range.label),
            )
        },
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = latest, style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                text = stringResource(R.string.pods_peak_named, peak),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) { drawUsage(values, color) }
        }
    }
}

private fun DrawScope.drawUsage(values: List<Double>, color: Color) {
    val stroke = 2.5.dp.toPx()
    val max = values.max().coerceAtLeast(1e-9)
    val step = size.width / (values.size - 1).coerceAtLeast(1)

    // Inset by the stroke, so the line is not cut at the peak or at zero.
    fun pointAt(index: Int) = Offset(
        step * index,
        stroke + (size.height - 2 * stroke) * (1f - (values[index] / max).toFloat()),
    )

    val line = Path().apply {
        moveTo(pointAt(0).x, pointAt(0).y)
        for (index in 1..values.lastIndex) {
            val from = pointAt(index - 1)
            val to = pointAt(index)
            val middle = (from.x + to.x) / 2f
            cubicTo(middle, from.y, middle, to.y, to.x, to.y)
        }
    }
    val area = Path().apply {
        addPath(line)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), Color.Transparent)))
    drawPath(line, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
}
