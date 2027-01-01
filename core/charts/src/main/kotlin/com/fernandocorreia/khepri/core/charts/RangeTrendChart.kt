package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import java.time.LocalDate

/**
 * A number that is a range, or a plain one whose range has no width, over the true date axis of [MarkedLineChart]. Each
 * of the [stretches] is a band with a line through its middle and a mark on every day; between two of them nothing is
 * joined and a dashed rule says why not, as the number was worked out another way from there. [readings] from elsewhere
 * are diamonds in [readingColor]. Values are drawn as given. Nothing to draw draws nothing. Accessibility services read
 * [description] and nothing else.
 */
@Composable
public fun RangeTrendChart(
    stretches: List<List<DatedRange>>,
    readings: List<DatedValue>,
    description: String,
    dateLabel: (LocalDate) -> String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
    readingColor: Color = KhepriTheme.colors.foreground,
    surface: Color = KhepriTheme.colors.card,
) {
    val ranges = remember(stretches) { stretches.flatten() }
    if (ranges.isEmpty() && readings.isEmpty()) {
        Box(modifier)
        return
    }
    val large = isLargeText()
    val days = remember(ranges, readings) { DaySpan.of(ranges.map { it.date } + readings.map { it.date }) }
    val scale =
        remember(ranges, readings, large) {
            val values = ranges.flatMap { listOf(it.low, it.high) } + readings.map { it.value }
            spanScale(values, if (large) LARGE_TEXT_TREND_TICKS else TREND_TICKS)
        }
    // Two checks on one day are two points of one place, which a series cannot hold: it only carries the days.
    val model =
        remember(ranges, readings) {
            val drawn = (ranges.map { it.date } + readings.map { it.date }).distinct().sorted()
            CartesianChartModel(
                LineCartesianLayerModel.build { series(drawn.map { it.toEpochDay() }, drawn.map { scale.min }) }
            )
        }
    val unseen =
        LineCartesianLayer.rememberLine(
            fill = remember { LineCartesianLayer.LineFill.single(Fill.Transparent) },
            stroke = remember { LineCartesianLayer.LineStroke.Continuous(thickness = 0.dp) },
        )
    val layer =
        rememberLineCartesianLayer(
            lineProvider = remember(unseen) { LineCartesianLayer.LineProvider.series(listOf(unseen)) },
            rangeProvider = remember(scale, days) { DayRange(days, scale) },
        )
    val marks =
        TrendMarks(
            stretches,
            readings,
            scale,
            TrendInk(color, readingColor, surface, KhepriTheme.colors.mutedForeground),
        )
    val chart =
        rememberCartesianChart(
            layer,
            startAxis = rememberValueAxis(scale, valueLabel),
            bottomAxis = rememberDayAxis(days, if (large) LARGE_TEXT_TREND_DAYS else TREND_DAYS, dateLabel),
            layerPadding = { CartesianLayerPadding(unscalableStart = EDGE, unscalableEnd = EDGE) },
            decorations = remember(marks) { listOf(marks) },
            getXStep = { _, _, _ -> 1.0 },
        )
    StillChartHost(chart, model, description, modifier)
}

private data class TrendInk(val range: Color, val reading: Color, val surface: Color, val rule: Color)

private data class TrendMarks(
    val stretches: List<List<DatedRange>>,
    val readings: List<DatedValue>,
    val scale: ValueScale,
    val ink: TrendInk,
) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        with(context) {
            stretches.zipWithNext { before, after -> drawBreak((before.last().day + after.first().day) / 2) }
            stretches.filter { it.size > 1 }.forEach { drawStretch(it) }
            stretches.forEach { stretch -> stretch.forEach { drawDay(it) } }
            readings.forEach { drawReading(it) }
        }
    }

    private fun CartesianDrawingContext.drawStretch(days: List<DatedRange>) {
        val band = Path()
        days.forEachIndexed { at, day -> band.to(at, xOf(day.day), yOf(day.high, scale)) }
        days.asReversed().forEach { band.lineTo(xOf(it.day), yOf(it.low, scale)) }
        band.close()
        canvas.drawPath(band, Paint().apply { color = ink.range.copy(alpha = TREND_BAND_ALPHA) })
        val middle = Path()
        days.forEachIndexed { at, day -> middle.to(at, xOf(day.day), yOf(day.mid, scale)) }
        canvas.drawPath(middle, stroke(ink.range, 2.dp.pixels))
    }

    /** A bar as tall as the range; where it has no height, a dot. */
    private fun CartesianDrawingContext.drawDay(day: DatedRange) {
        val x = xOf(day.day)
        val low = Offset(x, yOf(day.low, scale))
        val high = Offset(x, yOf(day.high, scale))
        canvas.drawLine(low, high, stroke(ink.surface, MARK.pixels + 2 * RING.pixels))
        canvas.drawLine(low, high, stroke(ink.range, MARK.pixels))
    }

    private fun CartesianDrawingContext.drawReading(reading: DatedValue) {
        val x = xOf(reading.date.toEpochDay().toDouble())
        val y = yOf(reading.value, scale)
        canvas.drawPath(diamond(x, y, (DIAMOND + RING).pixels), Paint().apply { color = ink.surface })
        canvas.drawPath(diamond(x, y, DIAMOND.pixels), Paint().apply { color = ink.reading })
    }

    private fun diamond(x: Float, y: Float, reach: Float) =
        Path().apply {
            moveTo(x, y - reach)
            lineTo(x + reach, y)
            lineTo(x, y + reach)
            lineTo(x - reach, y)
            close()
        }

    private fun CartesianDrawingContext.drawBreak(day: Double) {
        val x = xOf(day)
        val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.pixels, 3.dp.pixels))
        canvas.drawLine(
            Offset(x, layerBounds.top),
            Offset(x, layerBounds.bottom),
            stroke(ink.rule, 1.dp.pixels).apply { pathEffect = dashes },
        )
    }

    private fun stroke(ink: Color, width: Float) =
        Paint().apply {
            color = ink
            style = PaintingStyle.Stroke
            strokeWidth = width
            strokeCap = StrokeCap.Round
        }
}

private val DatedRange.day: Double
    get() = date.toEpochDay().toDouble()

private const val TREND_TICKS = 4
private const val LARGE_TEXT_TREND_TICKS = 2
private const val TREND_DAYS = 3
private const val LARGE_TEXT_TREND_DAYS = 2
private const val TREND_BAND_ALPHA = 0.25f
private val MARK = 6.dp
private val RING = 2.dp
private val DIAMOND = 6.dp
private val EDGE = 8.dp

@Preview
@Composable
private fun RangeTrendChartPreview() {
    KhepriTheme {
        RangeTrendChart(
            sampleStretches,
            sampleReadings,
            "Body fat",
            dateLabel = sampleDateLabel,
            valueLabel = sampleValueLabel,
        )
    }
}
