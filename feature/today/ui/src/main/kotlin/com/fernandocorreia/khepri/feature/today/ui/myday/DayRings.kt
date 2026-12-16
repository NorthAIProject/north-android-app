package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** iOS `RingView`: one ring filled to [fraction] over a faint track, with [content] in the middle. */
@Composable
internal fun Ring(
    fraction: Double,
    color: Color,
    lineWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            arc(fraction, color, lineWidth.toPx(), inset = 0f, sweep = FULL_TURN, start = TOP)
        }
        content()
    }
}

/** iOS `MultiRingView`: concentric rings, outermost first. */
@Composable
internal fun MultiRing(rings: List<Pair<Double, Color>>, lineWidth: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.clearAndSetSemantics {}) {
        val width = lineWidth.toPx()
        rings.forEachIndexed { index, (fraction, color) ->
            arc(fraction, color, width, inset = index * (width + RING_GAP.toPx()), sweep = FULL_TURN, start = TOP)
        }
    }
}

/** iOS `ArcGauge`: an open arc, gap at the bottom. */
@Composable
internal fun ArcGauge(fraction: Double, color: Color, lineWidth: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.clearAndSetSemantics {}) {
        arc(fraction, color, lineWidth.toPx(), inset = 0f, sweep = GAUGE_SWEEP, start = GAUGE_START)
    }
}

/** iOS `WaterGlass`: a glass filled from the bottom to [fraction]. */
@Composable
internal fun WaterGlass(fraction: Double, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)
    Box(
        modifier.clearAndSetSemantics {}.background(color.copy(alpha = TRACK_ALPHA), shape),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(fraction.toFloat().coerceIn(0f, 1f)).background(color, shape))
    }
}

private fun DrawScope.arc(fraction: Double, color: Color, width: Float, inset: Float, sweep: Float, start: Float) {
    val edge = inset + width / 2
    val side = size.minDimension - edge * 2
    if (side <= 0f) return
    val topLeft = Offset((size.width - side) / 2, (size.height - side) / 2)
    val arcSize = Size(side, side)
    val stroke = Stroke(width, cap = StrokeCap.Round)
    drawArc(color.copy(alpha = TRACK_ALPHA), start, sweep, false, topLeft, arcSize, style = stroke)
    val filled = sweep * fraction.toFloat().coerceIn(0f, 1f)
    if (filled > 0f) drawArc(color, start, filled, false, topLeft, arcSize, style = stroke)
}

private const val FULL_TURN = 360f
private const val TOP = -90f
private const val GAUGE_SWEEP = 270f
private const val GAUGE_START = 135f
private const val TRACK_ALPHA = 0.18f
private val RING_GAP = 2.dp
