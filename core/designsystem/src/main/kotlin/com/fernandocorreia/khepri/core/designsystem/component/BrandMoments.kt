package com.fernandocorreia.khepri.core.designsystem.component

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriColors
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** One light of the wash: its colour, and its centre in the wash's own unit square. */
internal class WashLight(val color: (KhepriColors) -> Color, val x: Float, val y: Float)

/** `ThemeTokensTest` samples text contrast from the same values. */
internal val WashLights =
    listOf(
        WashLight({ it.washTeal }, x = 0.1f, y = 0.05f),
        WashLight({ it.washOrange }, x = 0.95f, y = 0.1f),
        WashLight({ it.washViolet }, x = 0.6f, y = 0.55f),
    )
internal const val WASH_REACH = 0.75f

/**
 * The logo's soft colour field (iOS `NorthWash`): teal, orange and violet light behind the top [height] of a screen
 * that fades out downwards. For brand moments only (sign-in, onboarding, the top of Today, celebrations), over the
 * theme's plain `background`, never behind a card, list or chart. Draws nothing when the phone asks for more contrast.
 * [reachesUp] starts it above the element, for a screen the shell keeps below the status bar.
 */
@Composable
public fun Modifier.khepriWash(height: Dp, reachesUp: Dp = 0.dp): Modifier {
    val colors = KhepriTheme.colors
    if (wantsMoreContrast()) return this
    return drawBehind {
        val field = Size(size.width, height.toPx())
        translate(top = -reachesUp.toPx()) {
            clipRect(bottom = field.height) {
                WashLights.forEach { drawLight(it.color(colors), Offset(it.x, it.y), field) }
                drawRect(
                    Brush.verticalGradient(
                        FADE_FROM to colors.background.copy(alpha = 0f),
                        1f to colors.background,
                        endY = field.height,
                    ),
                    size = field,
                )
            }
        }
    }
}

/** A round light on a square as wide as the screen, squeezed to the field's height. */
private fun DrawScope.drawLight(color: Color, centre: Offset, field: Size) {
    val side = field.width
    scale(1f, field.height / side, pivot = Offset.Zero) {
        drawRect(
            Brush.radialGradient(
                listOf(color, color.copy(alpha = 0f)),
                center = Offset(centre.x * side, centre.y * side),
                radius = WASH_REACH * side,
            ),
            size = Size(side, side),
        )
    }
}

/**
 * The logo's ribbon as a thin ring on the edge of a round brand moment: the coach's mark, a celebration. Never round a
 * control that means something by its colour.
 */
@Composable
public fun Modifier.ribbonRing(width: Dp = 2.dp): Modifier {
    val ribbon = KhepriTheme.colors.ribbon()
    return drawWithContent {
        drawContent()
        val stroke = width.toPx()
        rotate(RING_START) {
            drawCircle(
                Brush.sweepGradient(ribbon + ribbon.first()),
                radius = (size.minDimension - stroke) / 2,
                style = Stroke(stroke),
            )
        }
    }
}

/** The ribbon as a line along the top edge, in [colors] because a shared picture does not follow the theme. */
public fun Modifier.ribbonLine(colors: KhepriColors, width: Dp = 5.dp): Modifier = drawWithContent {
    drawContent()
    drawRect(Brush.horizontalGradient(colors.ribbon()), size = Size(size.width, width.toPx()))
}

private fun KhepriColors.ribbon(): List<Color> = listOf(brandTeal, brandBlue, brandViolet, brandCoral, brandOrange)

/** The system's contrast setting (Android 14) or high contrast text (Android 16), followed as they change. */
@Composable
private fun wantsMoreContrast(): Boolean {
    val context = LocalContext.current
    var wants by remember(context) { mutableStateOf(context.wantsMoreContrast()) }
    DisposableEffect(context) {
        val stops = context.onContrastChange { wants = context.wantsMoreContrast() }
        onDispose { stops.forEach { it() } }
    }
    return wants
}

private fun Context.wantsMoreContrast(): Boolean {
    val raised =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            (getSystemService(UiModeManager::class.java)?.contrast ?: 0f) > 0f
    val outlined =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA &&
            getSystemService(AccessibilityManager::class.java)?.isHighContrastTextEnabled == true
    return raised || outlined
}

/** Calls [onChange] on either setting's change; the answer stops listening. */
private fun Context.onContrastChange(onChange: () -> Unit): List<() -> Unit> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        getSystemService(UiModeManager::class.java)?.let { manager ->
            val listener = UiModeManager.ContrastChangeListener { onChange() }
            manager.addContrastChangeListener(mainExecutor, listener)
            add { manager.removeContrastChangeListener(listener) }
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        getSystemService(AccessibilityManager::class.java)?.let { manager ->
            val listener = AccessibilityManager.HighContrastTextStateChangeListener { onChange() }
            manager.addHighContrastTextStateChangeListener(mainExecutor, listener)
            add { manager.removeHighContrastTextStateChangeListener(listener) }
        }
    }
}

private const val FADE_FROM = 0.45f

/** Where the ring's teal begins, clockwise from three o'clock. */
private const val RING_START = 160f

@Preview
@Composable
private fun KhepriWashPreview() {
    KhepriTheme { Box(Modifier.size(320.dp).background(KhepriTheme.colors.background).khepriWash(260.dp)) }
}

@Preview
@Composable
private fun RibbonRingPreview() {
    KhepriTheme { Box(Modifier.size(80.dp).ribbonRing()) }
}
