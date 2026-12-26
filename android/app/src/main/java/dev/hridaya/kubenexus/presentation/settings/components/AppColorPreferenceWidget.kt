package dev.hridaya.kubenexus.presentation.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.LocalAmoledDark
import dev.hridaya.kubenexus.ui.theme.LocalStatusColors
import dev.hridaya.kubenexus.ui.theme.LocalThemeMode
import dev.hridaya.kubenexus.ui.theme.StatusColors
import dev.hridaya.kubenexus.ui.theme.appColorScheme
import dev.hridaya.kubenexus.ui.theme.appStatusColors
import dev.hridaya.kubenexus.ui.theme.isDark

/** The app's own colours or the wallpaper's colours, each shown as a small status page in its own colours. */
@Composable
fun AppColorPreferenceWidget(
    dynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isDark = LocalThemeMode.current.isDark()
    val isAmoledDark = LocalAmoledDark.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        listOf(
            false to stringResource(R.string.settings_default),
            true to stringResource(R.string.settings_dynamic),
        ).forEach { (dynamic, label) ->
            val scheme = remember(context, isDark, isAmoledDark, dynamic) {
                appColorScheme(context, isDark, isAmoledDark, dynamic)
            }
            ColorOption(
                scheme = scheme,
                statusColors = appStatusColors(scheme, isDark, dynamic),
                label = label,
                selected = dynamic == dynamicColor,
                onClick = { onDynamicColorChange(dynamic) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ColorOption(
    scheme: ColorScheme,
    statusColors: StatusColors,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(4.dp),
    ) {
        CompositionLocalProvider(LocalStatusColors provides statusColors) {
            MaterialTheme(colorScheme = scheme) { StatusPageMiniature(selected) }
        }
        Text(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.labelLargeEmphasized
            } else {
                MaterialTheme.typography.labelLarge
            },
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun StatusPageMiniature(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colors.background,
        border = if (selected) {
            BorderStroke(3.dp, colors.primary)
        } else {
            BorderStroke(1.dp, colors.outlineVariant)
        },
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            MiniatureRow(colors.primaryContainer, colors.onPrimaryContainer) {
                StatusShape(StatusTone.Healthy, label = null, size = 32.dp, prominent = true)
            }
            MiniatureRow(colors.surfaceContainer, colors.onSurfaceVariant) {
                Box(
                    Modifier
                        .size(20.dp)
                        .background(colors.secondaryContainer, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun MiniatureRow(container: Color, content: Color, leading: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(container, MaterialTheme.shapes.medium)
            .padding(10.dp),
    ) {
        leading()
        Box(
            Modifier
                .weight(1f)
                .height(8.dp)
                .background(content, CircleShape),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppColorPreferenceWidgetPreview() {
    KubeNexusTheme {
        AppColorPreferenceWidget(dynamicColor = false, onDynamicColorChange = {})
    }
}
