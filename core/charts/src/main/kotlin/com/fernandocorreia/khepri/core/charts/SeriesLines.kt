package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import kotlin.math.ceil

/**
 * A monotone line for each series over [labels], evenly spaced. A null value breaks the line, and a value with a gap on
 * both sides is a dot, so what was not logged never reads as a zero. [scale] fixes the axis (a mood from 1 to 5);
 * without it the axis leaves room around the values instead of starting at zero. [reversed] puts the smallest value on
 * top (a pace, where less is faster). [dots] marks every value. No values draws nothing. Accessibility services read
 * [description] and nothing else.
 */
@Composable
public fun SeriesLines(
    labels: List<String>,
    series: List<ChartSeries>,
    description: String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    scale: ClosedFloatingPointRange<Double>? = null,
    dots: Boolean = false,
    reversed: Boolean = false,
) {
    val known = series.flatMap { it.values }.filterNotNull()
    if (known.isEmpty()) {
        Box(modifier)
        return
    }
    val ticks = if (isLargeText()) LARGE_TEXT_LINE_TICKS else LINE_TICKS
    val axis = remember(known, scale, ticks) { scale?.inSteps(ticks) ?: spanScale(known, ticks) }
    val inks = series.mapIndexed { index, one -> one.inkAt(index) }
    SeriesPlot(labels, series, axis, description, valueLabel, modifier, reversed) { frame ->
        series.forEachIndexed { index, one ->
            drawRuns(one.values, inks[index], dots) { at, value -> Offset(frame.x(at), frame.y(value)) }
        }
    }
}

/**
 * [values] as a quiet line with no axes, evenly spaced and broken at a null, for beside the number it stands for. It
 * says nothing to accessibility services: the number does. [scale] fixes the height; without it the line fills it.
 */
@Composable
public fun Sparkline(
    values: List<Double?>,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
    scale: ClosedFloatingPointRange<Double>? = null,
    dots: Boolean = false,
) {
    val known = remember(values) { values.filterNotNull() }
    Canvas(modifier) {
        if (known.isEmpty()) return@Canvas
        val low = scale?.start ?: known.min()
        val high = scale?.endInclusive ?: known.max()
        val inset = SPARK_INSET.toPx()
        val area = Rect(inset, inset, size.width - inset, size.height - inset)
        val step = area.width / (values.size - 1).coerceAtLeast(1)
        drawRuns(values, color, dots) { index, value ->
            val along = if (values.size == 1) area.width / 2 else index * step
            val share = if (high > low) ((value - low) / (high - low)).toFloat().coerceIn(0f, 1f) else MIDDLE
            val x = if (layoutDirection == LayoutDirection.Rtl) area.right - along else area.left + along
            Offset(x, area.bottom - share * area.height)
        }
    }
}

/** Each unbroken run as one line; a run of one, or every value with [dots], as a dot. */
private fun DrawScope.drawRuns(values: List<Double?>, ink: Color, dots: Boolean, at: (Int, Double) -> Offset) {
    val stroke = Stroke(LINE_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    unbrokenRuns(values).forEach { run ->
        val points = run.map { at(it, values[it] ?: 0.0) }
        if (points.size > 1) drawPath(curveThrough(points), ink, style = stroke)
        if (dots || points.size == 1) points.forEach { drawCircle(ink, DOT_RADIUS.toPx(), it) }
    }
}

private fun curveThrough(points: List<Offset>): Path =
    Path().apply {
        moveTo(points.first().x, points.first().y)
        monotoneSegments(points).forEach {
            cubicTo(it.control1.x, it.control1.y, it.control2.x, it.control2.y, it.end.x, it.end.y)
        }
    }

/** The axis from the start of the range in whole steps, so the top line stands at the number beside it. */
internal fun ClosedFloatingPointRange<Double>.inSteps(ticks: Int): ValueScale {
    val step = roundStep((endInclusive - start) / ticks)
    val steps = ceil((endInclusive - start) / step - STEP_SLACK)
    return ValueScale(start, start + steps * step, step)
}

/** A division that misses a whole number by rounding alone adds no step. */
private const val STEP_SLACK = 1e-9

private const val LINE_TICKS = 4
private const val LARGE_TEXT_LINE_TICKS = 2
private val LINE_WIDTH = 2.dp
private val DOT_RADIUS = 3.dp
private val SPARK_INSET = 3.dp
