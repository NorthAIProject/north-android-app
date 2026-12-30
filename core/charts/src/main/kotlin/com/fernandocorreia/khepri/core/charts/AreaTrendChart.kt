package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import java.time.Duration
import java.time.Instant

/**
 * Daily values as straight lines with a soft fill under them and a dot on the last one, spaced by time, oldest first
 * (iOS `TrendChart` of Fitness). From zero, or with [fromZero] false around the values with room above and below.
 * Nothing draws nothing. Accessibility services read [description].
 */
@Composable
public fun AreaTrendChart(
    points: List<TrendPoint>,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
    fromZero: Boolean = true,
) {
    val sorted = remember(points) { points.sortedBy { it.at } }
    if (sorted.isEmpty()) {
        Box(modifier)
        return
    }
    val span = remember(sorted, fromZero) { trendSpan(sorted.map { it.value }, fromZero) }
    Canvas(modifier.clearAndSetSemantics { contentDescription = description }) {
        val places = places(sorted, span)
        val line =
            Path().apply { places.forEachIndexed { i, at -> if (i == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) } }
        val area =
            Path().apply {
                addPath(line)
                lineTo(places.last().x, size.height)
                lineTo(places.first().x, size.height)
                close()
            }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = FILL_TOP), color.copy(alpha = FILL_BOTTOM))))
        drawPath(line, color, style = Stroke(LINE.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, DOT.toPx(), places.last())
    }
}

/** Where each value stands, clear of the edges by the dot. A single one is in the middle. */
private fun DrawScope.places(points: List<TrendPoint>, span: ClosedFloatingPointRange<Double>): List<Offset> {
    val edge = DOT.toPx()
    val first = points.first().at
    val whole = Duration.between(first, points.last().at).toMillis().toDouble()
    return points.map {
        val along = if (whole > 0) Duration.between(first, it.at).toMillis() / whole else HALF
        val up = (it.value - span.start) / (span.endInclusive - span.start)
        val x = edge + (size.width - 2 * edge) * along.toFloat()
        val y = size.height - edge - (size.height - 2 * edge) * up.toFloat()
        Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x else x, y)
    }
}

/** iOS's own range: zero to the highest, or half the spread, at least 2, beyond the lowest and the highest. */
internal fun trendSpan(values: List<Double>, fromZero: Boolean): ClosedFloatingPointRange<Double> {
    val high = values.max()
    if (fromZero) return 0.0..maxOf(high, 1.0)
    val low = values.min()
    val room = maxOf((high - low) * HALF, LEAST_ROOM)
    return (low - room)..(high + room)
}

private const val HALF = 0.5
private const val LEAST_ROOM = 2.0
private const val FILL_TOP = 0.35f
private const val FILL_BOTTOM = 0.02f
private val LINE = 2.5.dp
private val DOT = 4.5.dp

@Preview
@Composable
private fun AreaTrendChartPreview() {
    KhepriTheme { AreaTrendChart(sampleSteps(), "Steps", Modifier.fillMaxWidth().height(120.dp)) }
}

/** Two weeks of steps, for previews and screenshots. */
internal fun sampleSteps(): List<TrendPoint> {
    val start = Instant.parse("2026-11-10T00:00:00Z")
    val steps =
        listOf(9_410, 8_620, 13_150, 9_870, 6_480, 11_030, 7_920, 10_240, 8_050, 12_880, 7_310, 11_460, 9_120, 6_840)
    return steps.mapIndexed { day, count -> TrendPoint(start.plus(Duration.ofDays(day.toLong())), count.toDouble()) }
}
