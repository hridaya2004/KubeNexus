package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ChoiceToggleButton
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.resources.list.StatusOption
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** "All", then each status with how many rows have it. Tapping the selected one clears it. */
@Composable
internal fun StatusFilterRow(
    options: List<StatusOption>,
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        ChoiceToggleButton(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.common_all)) },
        )
        options.forEach { option ->
            ChoiceToggleButton(
                selected = option.label == selected,
                onClick = { onSelect(option.label.takeIf { it != selected }) },
                icon = option.tone?.let { tone ->
                    { StatusShape(tone = tone, label = null, size = ToggleButtonDefaults.IconSize) }
                },
                label = { Text(stringResource(R.string.resources_status_with_count, option.label, option.count)) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StatusFilterRowPreview() {
    KubeNexusTheme {
        StatusFilterRow(
            options = listOf(
                StatusOption("Failed", StatusTone.Failed, 1),
                StatusOption("Running", StatusTone.Healthy, 9),
            ),
            selected = "Failed",
            onSelect = {},
        )
    }
}
