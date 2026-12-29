package com.fernandocorreia.khepri.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.WASH_REACH
import com.fernandocorreia.khepri.core.designsystem.component.WashLights
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors
import com.fernandocorreia.khepri.core.designsystem.theme.Radii
import com.fernandocorreia.khepri.core.designsystem.theme.Spacing
import com.fernandocorreia.khepri.core.designsystem.theme.geistTypography
import com.fernandocorreia.khepri.core.designsystem.theme.scheme
import kotlin.math.hypot
import kotlin.math.roundToInt
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The same Display P3 components as the iOS colour sets, written as hex. */
class ThemeTokensTest {
    private fun Color.p3Hex(): String {
        assertEquals(ColorSpaces.DisplayP3, colorSpace)
        return "#%02X%02X%02X".format((red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt())
    }

    @Test
    fun `colours match the iOS colour sets`() {
        assertEquals("#FBFAFF", KhepriColors.Light.background.p3Hex())
        assertEquals("#0C111B", KhepriColors.Dark.background.p3Hex())
        assertEquals("#2D6594", KhepriColors.Light.signal.p3Hex())
        assertEquals("#77B9EF", KhepriColors.Dark.signal.p3Hex())
        assertEquals("#3F847A", KhepriColors.Light.train.p3Hex())
        assertEquals("#79DCC5", KhepriColors.Dark.train.p3Hex())
        assertEquals("#9E413D", KhepriColors.Light.destructive.p3Hex())
        assertEquals("#D27E7C", KhepriColors.Dark.destructive.p3Hex())
    }

    @Test
    fun `radii match iOS NorthRadius`() {
        val radii = Radii()
        assertEquals(listOf(6.dp, 10.dp, 12.dp, 16.dp), listOf(radii.small, radii.medium, radii.control, radii.large))
    }

    @Test
    fun `spacing scale`() {
        val s = Spacing()
        assertEquals(listOf(4.dp, 8.dp, 12.dp, 16.dp, 20.dp, 24.dp), listOf(s.xs, s.sm, s.md, s.lg, s.xl, s.xxl))
    }

    @Test
    fun `Material styles carry no letter spacing, as on iOS`() {
        val styles = with(geistTypography()) { listOf(displayLarge, titleMedium, bodyLarge, bodyMedium, labelLarge) }
        styles.forEach { assertEquals(0.sp, it.letterSpacing) }
    }

    private fun Color.contrastWith(other: Color, background: Color): Double {
        val l1 = compositeOver(background).convert(ColorSpaces.Srgb).luminance() + CONTRAST_OFFSET
        val l2 = other.compositeOver(background).convert(ColorSpaces.Srgb).luminance() + CONTRAST_OFFSET
        return maxOf(l1, l2).toDouble() / minOf(l1, l2)
    }

    @Test
    fun `the Material scheme meets WCAG AA in both modes`() {
        for (dark in listOf(false, true)) {
            val scheme = (if (dark) KhepriColors.Dark else KhepriColors.Light).scheme(dark)
            val bg = scheme.background
            val text =
                mapOf(
                    "onBackground" to (scheme.onBackground to scheme.background),
                    "onSurface" to (scheme.onSurface to scheme.surface),
                    "onSurfaceVariant" to (scheme.onSurfaceVariant to scheme.surfaceContainer),
                    "onPrimary" to (scheme.onPrimary to scheme.primary),
                    "onSecondary" to (scheme.onSecondary to scheme.secondary),
                    "onPrimaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
                    "onTertiary" to (scheme.onTertiary to scheme.tertiary),
                    "onError" to (scheme.onError to scheme.error),
                    "onErrorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
                    "inverseOnSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
                    "primary on surface" to (scheme.primary to scheme.surface),
                )
            text.forEach { (name, pair) ->
                val ratio = pair.first.contrastWith(pair.second, bg)
                assertTrue(ratio >= TEXT_CONTRAST, "$name in ${if (dark) "dark" else "light"} is $ratio")
            }
            val outline = scheme.outline.contrastWith(scheme.surface, bg)
            assertTrue(outline >= CONTROL_CONTRAST, "outline in ${if (dark) "dark" else "light"} is $outline")
        }
    }

    private fun KhepriColors.grounds() = mapOf("background" to background, "card" to card, "surface" to surface)

    private val themes = mapOf("light" to KhepriColors.Light, "dark" to KhepriColors.Dark)

    @Test
    fun `small text reads on every ground`() {
        themes.forEach { (mode, c) ->
            val text =
                mapOf(
                    "foreground" to c.foreground,
                    "mutedForeground" to c.mutedForeground,
                    "signal" to c.signal,
                    "signalText" to c.signalText,
                    "agent" to c.agent,
                    "agentText" to c.agentText,
                    "trainText" to c.trainText,
                    "ember" to c.ember,
                    "success" to c.success,
                    "warning" to c.warning,
                    "destructive" to c.destructive,
                    "dayWaterText" to c.dayWaterText,
                    "dayFoodText" to c.dayFoodText,
                    "dayFatText" to c.dayFatText,
                    "daySleepText" to c.daySleepText,
                    "dayMoveText" to c.dayMoveText,
                    "dayNowText" to c.dayNowText,
                )
            c.grounds().forEach { (ground, on) -> text.forEach { (n, ink) -> reads("$n on $ground, $mode", ink, on) } }
        }
    }

    @Test
    fun `marks stand out on every ground`() {
        themes.forEach { (mode, c) ->
            val marks =
                mapOf(
                    "train" to c.train,
                    "dayWater" to c.dayWater,
                    "dayFood" to c.dayFood,
                    "dayProtein" to c.dayProtein,
                    "dayCarb" to c.dayCarb,
                    "dayFat" to c.dayFat,
                    "dayMove" to c.dayMove,
                    "dayExercise" to c.dayExercise,
                    "dayStand" to c.dayStand,
                    "daySleep" to c.daySleep,
                    "dayCaffeine" to c.dayCaffeine,
                    "dayScreen" to c.dayScreen,
                    "dayNow" to c.dayNow,
                )
            c.grounds().forEach { (ground, on) ->
                marks.forEach { (n, ink) -> reads("$n on $ground, $mode", ink, on, CONTROL_CONTRAST) }
            }
        }
    }

    @Test
    fun `text reads on a tint of its own colour`() {
        themes.forEach { (mode, c) ->
            c.grounds().forEach { (ground, on) ->
                fun tint(fill: Color, alpha: Float) = fill.copy(alpha = alpha).compositeOver(on)
                reads("signalText chip on $ground, $mode", c.signalText, tint(c.signal, 0.15f))
                reads("foreground bubble on $ground, $mode", c.foreground, tint(c.signal, 0.18f))
                reads("trainText badge on $ground, $mode", c.trainText, tint(c.train, 0.12f))
            }
        }
    }

    /** Sampled across the wash without the fade at its foot, which only weakens it. */
    @Test
    fun `text reads over the wash`() {
        val steps = (0..WASH_STEPS).map { it / WASH_STEPS.toFloat() }
        themes.forEach { (mode, c) ->
            for (x in steps) for (y in steps) {
                val ground =
                    WashLights.fold(c.background) { below, light ->
                        val colour = light.color(c)
                        val falloff = (1f - hypot(x - light.x, y - light.y) / WASH_REACH).coerceAtLeast(0f)
                        colour.copy(alpha = colour.alpha * falloff).compositeOver(below)
                    }
                reads("foreground over the wash at $x, $y, $mode", c.foreground, ground)
                reads("mutedForeground over the wash at $x, $y, $mode", c.mutedForeground, ground)
                reads("signal over the wash at $x, $y, $mode", c.signal, ground)
            }
        }
    }

    private fun reads(what: String, ink: Color, ground: Color, least: Double = TEXT_CONTRAST) {
        val ratio = ink.contrastWith(ground, ground)
        assertTrue(ratio >= least, "$what is $ratio")
    }

    private companion object {
        const val WASH_STEPS = 20
        const val CONTRAST_OFFSET = 0.05f
        const val TEXT_CONTRAST = 4.5
        const val CONTROL_CONTRAST = 3.0
    }
}
