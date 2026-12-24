package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

private val KEY_HEIGHT = ButtonDefaults.ExtraSmallContainerHeight

/** One key of the terminal keys bar: sends its key when tapped. */
@Composable
internal fun TerminalKeyButton(
    label: String,
    onClick: () -> Unit,
) {
    val spokenName = KEY_NAMES[label]?.let { stringResource(it) }
    Button(
        onClick = onClick,
        shapes = ButtonDefaults.shapesFor(KEY_HEIGHT),
        colors = ButtonDefaults.filledTonalButtonColors(),
        contentPadding = ButtonDefaults.contentPaddingFor(KEY_HEIGHT),
        modifier = Modifier
            .height(KEY_HEIGHT)
            .semantics { spokenName?.let { contentDescription = it } },
    ) {
        KeyLabel(label)
    }
}

/** A sticky modifier key (CTRL, ALT): stays checked until the next key uses it. */
@Composable
internal fun TerminalModifierKey(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FilledTonalToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        buttonSize = ToggleButtonSize.ExtraSmall,
    ) {
        KeyLabel(label)
    }
}

@Composable
private fun KeyLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMediumEmphasized.copy(
            fontFamily = FontFamily.Monospace,
        ),
    )
}

private val KEY_NAMES = mapOf(
    "^C" to R.string.pods_control_c,
    "^D" to R.string.pods_control_d,
    "^Z" to R.string.pods_control_z,
    "↑" to R.string.pods_up_arrow,
    "↓" to R.string.pods_down_arrow,
    "←" to R.string.pods_left_arrow,
    "→" to R.string.pods_right_arrow,
)

@Preview(showBackground = true)
@Composable
private fun TerminalKeyButtonPreview() {
    KubeNexusTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            TerminalKeyButton(label = "ESC", onClick = {})
            TerminalKeyButton(label = "TAB", onClick = {})
            TerminalModifierKey(label = "CTRL", checked = true, onCheckedChange = {})
            TerminalModifierKey(label = "ALT", checked = false, onCheckedChange = {})
            TerminalKeyButton(label = "↑", onClick = {})
        }
    }
}
