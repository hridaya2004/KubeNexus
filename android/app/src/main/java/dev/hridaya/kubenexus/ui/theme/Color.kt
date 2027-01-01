package dev.hridaya.kubenexus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.hridaya.kubenexus.domain.clusters.ClusterConnectionStatus
import dev.hridaya.kubenexus.domain.logcat.LogLevel

/** A faded Play Store blue on cool, nearly neutral surfaces, with a teal accent. */
internal val BlueLightColorScheme = lightColorScheme(
    primary = Color(0xFF3A64AE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E3F8),
    onPrimaryContainer = Color(0xFF23427A),
    inversePrimary = Color(0xFFA9C4F0),
    secondary = Color(0xFF52607A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0DDF0),
    onSecondaryContainer = Color(0xFF35455F),
    tertiary = Color(0xFF2F6B70),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFE7E8),
    onTertiaryContainer = Color(0xFF1F4F52),
    error = Color(0xFFB3363C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFADCDC),
    onErrorContainer = Color(0xFF86222A),
    background = Color(0xFFFAFBFE),
    onBackground = Color(0xFF1A1C20),
    surface = Color(0xFFFAFBFE),
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE0E4EC),
    onSurfaceVariant = Color(0xFF474C56),
    surfaceTint = Color(0xFF3A64AE),
    inverseSurface = Color(0xFF2E3137),
    inverseOnSurface = Color(0xFFF0F2F8),
    outline = Color(0xFF757B87),
    outlineVariant = Color(0xFFC6CBD6),
    surfaceBright = Color(0xFFFAFBFE),
    surfaceDim = Color(0xFFD8DCE5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F6FB),
    surfaceContainer = Color(0xFFEDF1F8),
    surfaceContainerHigh = Color(0xFFE7EBF3),
    surfaceContainerHighest = Color(0xFFDFE4ED),
)

internal val BlueDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA9C4F0),
    onPrimary = Color(0xFF17315F),
    primaryContainer = Color(0xFF2C4A7C),
    onPrimaryContainer = Color(0xFFDAE6FB),
    inversePrimary = Color(0xFF3A64AE),
    secondary = Color(0xFFBBC8DD),
    onSecondary = Color(0xFF263247),
    secondaryContainer = Color(0xFF303D53),
    onSecondaryContainer = Color(0xFFD7E1F2),
    tertiary = Color(0xFF9CCFD2),
    onTertiary = Color(0xFF0F3A3D),
    tertiaryContainer = Color(0xFF254C4F),
    onTertiaryContainer = Color(0xFFCFE7E8),
    error = Color(0xFFF4B0B0),
    onError = Color(0xFF5C1318),
    errorContainer = Color(0xFF7C2A30),
    onErrorContainer = Color(0xFFFADCDC),
    background = Color(0xFF111317),
    onBackground = Color(0xFFE3E6ED),
    surface = Color(0xFF111317),
    onSurface = Color(0xFFE3E6ED),
    surfaceVariant = Color(0xFF41454E),
    onSurfaceVariant = Color(0xFFC1C6D1),
    surfaceTint = Color(0xFFA9C4F0),
    inverseSurface = Color(0xFFE3E6ED),
    inverseOnSurface = Color(0xFF2E3137),
    outline = Color(0xFF8B909C),
    outlineVariant = Color(0xFF41454E),
    surfaceBright = Color(0xFF363A42),
    surfaceDim = Color(0xFF111317),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF171A1F),
    surfaceContainer = Color(0xFF1C2026),
    surfaceContainerHigh = Color(0xFF252930),
    surfaceContainerHighest = Color(0xFF2F343D),
)

/**
 * Semantic status colors for Kubernetes workloads and cluster connection states.
 */
@Immutable
data class StatusColors(
    val connected: Color,
    val connecting: Color,
    val disconnected: Color,
    val offline: Color,
    val running: Color,
    val pending: Color,
    val failed: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
) {
    fun forConnectionStatus(status: ClusterConnectionStatus): Color = when (status) {
        ClusterConnectionStatus.CONNECTED -> connected
        ClusterConnectionStatus.CONNECTING -> connecting
        ClusterConnectionStatus.DISCONNECTED -> disconnected
        ClusterConnectionStatus.OFFLINE -> offline
    }
}

val LightStatusColors = StatusColors(
    connected = Color(0xFF2F6B45),
    connecting = Color(0xFF8F4A1E),
    disconnected = Color(0xFFA3332D),
    offline = Color(0xFF55606B),
    running = Color(0xFF2F6B45),
    pending = Color(0xFF8F4A1E),
    failed = Color(0xFFA3332D),
    successContainer = Color(0xFFCFE6D4),
    onSuccessContainer = Color(0xFF1F4A2F),
    warningContainer = Color(0xFFF5DCC0),
    onWarningContainer = Color(0xFF6B3510),
)

val DarkStatusColors = StatusColors(
    connected = Color(0xFF8CCB9B),
    connecting = Color(0xFFE9B27A),
    disconnected = Color(0xFFF19A92),
    offline = Color(0xFFA3ABB5),
    running = Color(0xFF8CCB9B),
    pending = Color(0xFFE9B27A),
    failed = Color(0xFFF19A92),
    successContainer = Color(0xFF24452F),
    onSuccessContainer = Color(0xFFCDEBD5),
    warningContainer = Color(0xFF573418),
    onWarningContainer = Color(0xFFF8DFC7),
)

/** Statuses in the wallpaper's own colors, told apart by the scheme's primary, tertiary and error. */
private fun ColorScheme.toStatusColors() = StatusColors(
    connected = primary,
    connecting = tertiary,
    disconnected = error,
    offline = onSurfaceVariant,
    running = primary,
    pending = tertiary,
    // Plain error is too close to primaryContainer, which the failed badge sits on.
    failed = onErrorContainer,
    successContainer = primaryContainer,
    onSuccessContainer = onPrimaryContainer,
    warningContainer = tertiaryContainer,
    onWarningContainer = onTertiaryContainer,
)

fun appStatusColors(scheme: ColorScheme, isDark: Boolean, dynamicColor: Boolean): StatusColors = when {
    dynamicColor -> scheme.toStatusColors()
    isDark -> DarkStatusColors
    else -> LightStatusColors
}

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

val statusColors: StatusColors
    @Composable
    @ReadOnlyComposable
    get() = LocalStatusColors.current

/**
 * Semantic log-level colors for the logcat viewer.
 */
@Immutable
data class LogLevelColors(
    val verbose: Color,
    val debug: Color,
    val info: Color,
    val warn: Color,
    val error: Color,
    val fatal: Color,
) {
    fun forLevel(level: LogLevel): Color = when (level) {
        LogLevel.VERBOSE -> verbose
        LogLevel.DEBUG -> debug
        LogLevel.INFO -> info
        LogLevel.WARN -> warn
        LogLevel.ERROR -> error
        LogLevel.FATAL -> fatal
        LogLevel.UNKNOWN -> verbose
    }
}

val LightLogLevelColors = LogLevelColors(
    verbose = Color(0xFF5F6368),
    debug = Color(0xFF0B57D0),
    info = Color(0xFF137333),
    warn = Color(0xFF92400E),
    error = Color(0xFFBA1A1A),
    fatal = Color(0xFF6B21A8),
)

val DarkLogLevelColors = LogLevelColors(
    verbose = Color(0xFF9AA0A6),
    debug = Color(0xFF8AB4F8),
    info = Color(0xFF81C995),
    warn = Color(0xFFFDD663),
    error = Color(0xFFFFB4AB),
    fatal = Color(0xFFD8B4FE),
)

val LocalLogLevelColors = staticCompositionLocalOf { LightLogLevelColors }

val logColors: LogLevelColors
    @Composable
    @ReadOnlyComposable
    get() = LocalLogLevelColors.current
