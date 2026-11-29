package dev.hridaya.kubenexus.presentation.settings.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.domain.model.ThemeMode
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun AppThemeModePreferenceWidget(
    value: ThemeMode,
    onItemClick: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceButtonGroup(
        options = listOf(ThemeMode.DARK, ThemeMode.SYSTEM, ThemeMode.LIGHT),
        selected = value,
        label = { it.title },
        onSelect = onItemClick,
        modifier = modifier,
        icon = { mode ->
            when (mode) {
                ThemeMode.DARK -> Icons.Outlined.DarkMode
                ThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                ThemeMode.LIGHT -> Icons.Outlined.LightMode
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun AppThemeModePreferenceWidgetPreview() {
    KubeNexusTheme {
        AppThemeModePreferenceWidget(
            value = ThemeMode.SYSTEM,
            onItemClick = {},
        )
    }
}
