package dev.hridaya.kubenexus.ui.theme

import android.app.UiModeManager
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dev.hridaya.kubenexus.domain.settings.ThemeMode

/** How much of the primary color each tinted container shows over the background. */
private const val LOW_TINT = 0.05f
private const val MEDIUM_TINT = 0.10f
private const val HIGH_TINT = 0.15f
private const val HIGHEST_TINT = 0.21f

val LocalThemeMode = compositionLocalOf { ThemeMode.SYSTEM }
val LocalOnThemeModeChange = compositionLocalOf<(ThemeMode) -> Unit> { {} }
val LocalAmoledDark = compositionLocalOf { false }
val LocalOnAmoledDarkChange = compositionLocalOf<(Boolean) -> Unit> { {} }
val LocalDynamicColor = compositionLocalOf { false }
val LocalOnDynamicColorChange = compositionLocalOf<(Boolean) -> Unit> { {} }

@Composable
@ReadOnlyComposable
fun ThemeMode.isDark(): Boolean {
    val isSystemInDark = isSystemInDarkTheme()
    return when (this) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDark
    }
}

/**
 * Material's top app bar colors, except that the bar always sits on the page background, so a
 * scrolled or collapsed bar never lifts to a contrasting container color in any theme.
 */
@Composable
fun appBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = MaterialTheme.colorScheme.background,
)

/** The wallpaper's colors if [dynamicColor], the app's own faded blue otherwise. */
fun appColorScheme(
    context: Context,
    isDark: Boolean,
    amoledDark: Boolean,
    dynamicColor: Boolean,
): ColorScheme {
    val scheme = when {
        dynamicColor && isDark -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        isDark -> BlueDarkColorScheme
        else -> BlueLightColorScheme
    }
    return when {
        isDark && amoledDark ->
            scheme.copy(background = Color.Black, surface = Color.Black).withTintedContainers()

        isDark -> scheme.withLegibleContainers()
        else -> scheme
    }
}

/** Some phones hand out dark containers no lighter than the page, which turns cards into holes. */
internal fun ColorScheme.withLegibleContainers(): ColorScheme =
    if (surfaceContainer.luminance() > background.luminance()) this else withTintedContainers()

/** Containers that step up from the background in the scheme's own primary color. */
private fun ColorScheme.withTintedContainers(): ColorScheme {
    fun tint(alpha: Float) = primary.copy(alpha = alpha).compositeOver(background)
    return copy(
        surfaceContainerLowest = background,
        surfaceContainerLow = tint(LOW_TINT),
        surfaceContainer = tint(MEDIUM_TINT),
        surfaceContainerHigh = tint(HIGH_TINT),
        surfaceContainerHighest = tint(HIGHEST_TINT),
        surfaceVariant = tint(HIGHEST_TINT),
    )
}

@Composable
fun KubeNexusTheme(
    themeMode: ThemeMode = LocalThemeMode.current,
    amoledDark: Boolean = LocalAmoledDark.current,
    dynamicColor: Boolean = LocalDynamicColor.current,
    content: @Composable () -> Unit,
) {
    val isDark = themeMode.isDark()
    val context = LocalContext.current

    val colorScheme = remember(isDark, amoledDark, dynamicColor, context) {
        appColorScheme(context, isDark, amoledDark, dynamicColor)
    }

    val statusColors = remember(colorScheme, isDark, dynamicColor) {
        appStatusColors(colorScheme, isDark, dynamicColor)
    }

    val logColors = remember(isDark) {
        if (isDark) DarkLogLevelColors else LightLogLevelColors
    }

    CompositionLocalProvider(
        LocalStatusColors provides statusColors,
        LocalLogLevelColors provides logColors,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                content = content,
            )
        }
    }
}

/** Hands the choice to the system so the splash screen and window background match it. */
fun ThemeMode.applyToSystem(context: Context) {
    context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
        when (this) {
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
        },
    )
}
