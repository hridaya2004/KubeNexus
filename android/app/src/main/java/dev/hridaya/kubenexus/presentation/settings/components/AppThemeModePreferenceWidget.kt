package dev.hridaya.kubenexus.presentation.settings.components

import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.settings.ThemeMode
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.ui.icons.AppIcons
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
        label = { mode ->
            when (mode) {
                ThemeMode.DARK -> stringResource(R.string.settings_dark)
                ThemeMode.SYSTEM -> stringResource(R.string.common_system)
                ThemeMode.LIGHT -> stringResource(R.string.settings_light)
            }
        },
        onSelect = onItemClick,
        modifier = modifier,
        buttonSize = ToggleButtonSize.Medium,
        icon = { mode ->
            when (mode) {
                ThemeMode.DARK -> AppIcons.Outlined.DarkMode
                ThemeMode.SYSTEM -> AppIcons.Outlined.SettingsBrightness
                ThemeMode.LIGHT -> AppIcons.Outlined.LightMode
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
