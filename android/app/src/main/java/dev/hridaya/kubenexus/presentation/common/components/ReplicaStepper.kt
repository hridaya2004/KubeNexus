package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollField
import androidx.compose.material3.ScrollFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberScrollFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** A replica count with minus and plus around a wheel to scroll. */
@Composable
internal fun ReplicaStepper(
    value: String,
    onValueChange: (String) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
) {
    val count = value.trim().toIntOrNull()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        FilledTonalIconButton(
            onClick = { onValueChange(steppedReplicas(value, -1, range)) },
            enabled = count != null && count > range.first,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(AppIcons.Filled.Remove, contentDescription = stringResource(R.string.common_decrease_replicas))
        }
        ReplicaWheel(
            count = (count ?: range.first).coerceIn(range),
            onCountChange = { onValueChange(it.toString()) },
            range = range,
            modifier = Modifier
                .weight(1f, fill = false)
                .width(FIELD_WIDTH * LocalDensity.current.fontScale.coerceIn(1f, 1.5f))
                .height(ScrollFieldDefaults.ScrollFieldHeight),
        )
        FilledTonalIconButton(
            onClick = { onValueChange(steppedReplicas(value, 1, range)) },
            enabled = count == null || count < range.last,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(AppIcons.Filled.Add, contentDescription = stringResource(R.string.common_increase_replicas))
        }
    }
}

@Composable
private fun ReplicaWheel(
    count: Int,
    onCountChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
) {
    val state = rememberScrollFieldState(range.count(), index = count - range.first)
    val currentOnCountChange by rememberUpdatedState(onCountChange)
    // The last count both sides had, so its echo does not pull back a wheel that is still turning.
    var lastSeen by remember { mutableIntStateOf(count) }

    LaunchedEffect(count) {
        if (count != lastSeen) state.selectedOption = count - range.first
        lastSeen = count
    }
    LaunchedEffect(state) {
        snapshotFlow { range.first + state.selectedOption }.collect { turnedTo ->
            if (turnedTo != lastSeen) {
                lastSeen = turnedTo
                currentOnCountChange(turnedTo)
            }
        }
    }
    ScrollField(
        state = state,
        contentDescription = stringResource(R.string.common_replicas_from_to, range.first, range.last),
        fieldAccessibilityDescription = { "${range.first + it}" },
        modifier = modifier,
    ) { index, selected, enabled ->
        // The default item shows the index with a leading zero, as for a clock.
        val colors = ScrollFieldDefaults.colors()
        Text(
            text = "${range.first + index}",
            style = if (selected) {
                MaterialTheme.typography.headlineMediumEmphasized
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = when {
                !enabled -> colors.disabledContentColor
                selected -> colors.selectedContentColor
                else -> colors.contentColor
            },
            maxLines = 1,
        )
    }
}

private val FIELD_WIDTH = 88.dp

/** [value] moved by [delta] within [range]; text that is no number starts at the lowest count. */
internal fun steppedReplicas(value: String, delta: Int, range: IntRange): String =
    (value.trim().toIntOrNull()?.plus(delta) ?: range.first).coerceIn(range).toString()
