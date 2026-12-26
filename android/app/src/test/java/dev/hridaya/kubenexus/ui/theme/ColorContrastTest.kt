package dev.hridaya.kubenexus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorContrastTest {

    @Test
    fun `default light colours are readable`() = assertReadable(BlueLightColorScheme, LightStatusColors)

    @Test
    fun `default dark colours are readable`() = assertReadable(BlueDarkColorScheme, DarkStatusColors)

    @Test
    fun `dark containers no lighter than the page are lifted off it`() {
        val holes = darkColorScheme(
            primary = Color(0xFF9FD0D8),
            background = Color(0xFF0A100F),
            surfaceContainer = Color.Black,
        )

        val lifted = holes.withLegibleContainers()

        val steps = listOf(
            lifted.background,
            lifted.surfaceContainerLow,
            lifted.surfaceContainer,
            lifted.surfaceContainerHigh,
            lifted.surfaceContainerHighest,
        ).map { it.luminance() }
        assertEquals(steps.sorted().distinct(), steps)
        assertTrue(contrast(lifted.onSurfaceVariant, lifted.surfaceContainerHighest) >= TEXT)
        assertEquals(BlueDarkColorScheme, BlueDarkColorScheme.withLegibleContainers())
    }

    private fun assertReadable(scheme: ColorScheme, status: StatusColors) {
        val surfaces = with(scheme) {
            listOf(background, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest)
        }
        val onSurfaces = with(scheme) {
            listOf(
                onSurface,
                onSurfaceVariant,
                primary,
                error,
                status.connected,
                status.connecting,
                status.disconnected,
                status.offline,
            )
        }
        val text = surfaces.flatMap { surface -> onSurfaces.map { it to surface } } + with(scheme) {
            listOf(
                onPrimary to primary,
                onPrimaryContainer to primaryContainer,
                onSecondary to secondary,
                onSecondaryContainer to secondaryContainer,
                onTertiary to tertiary,
                onTertiaryContainer to tertiaryContainer,
                onError to error,
                onErrorContainer to errorContainer,
                status.onSuccessContainer to status.successContainer,
                status.onWarningContainer to status.warningContainer,
            )
        }
        val badges = listOf(status.running, status.pending, status.failed)
            .map { it to scheme.primaryContainer }
        val failures = text.filter { (front, back) -> contrast(front, back) < TEXT } +
            badges.filter { (front, back) -> contrast(front, back) < GRAPHIC }
        assertTrue(
            failures.joinToString("\n") { (front, back) -> "$front on $back: ${contrast(front, back)}" },
            failures.isEmpty(),
        )
    }

    private fun contrast(front: Color, back: Color): Float {
        val (dark, light) = listOf(front.luminance(), back.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private companion object {
        /** WCAG AA for body text, and for icons and shapes. */
        const val TEXT = 4.5f
        const val GRAPHIC = 3f
    }
}
