package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.DashedShape
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import java.time.LocalDate

/** The range a value is expected in on a day ahead. */
@Immutable public data class DatedRange(val date: LocalDate, val low: Double, val mid: Double, val high: Double)

/**
 * What was logged as a line, then what is [ahead] as a band that widens, on the true date axis of [MarkedLineChart].
 * The band is the point: its middle is a faint dotted line, so nobody reads it as a promise. [today] is ruled off with
 * its word. Values are drawn as given. No [logged] days draws nothing. Accessibility services read [description] and
 * nothing else.
 */
@Composable
public fun FanChart(
    logged: List<DatedValue>,
    ahead: List<DatedRange>,
    today: DateRule,
    description: String,
    dateLabel: (LocalDate) -> String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.foreground,
    surface: Color = KhepriTheme.colors.card,
) {
    if (logged.isEmpty()) {
        Box(modifier)
        return
    }
    val line = remember(logged) { logged.sortedBy { it.date }.map { MarkedPoint(it.date, it.value) } }
    val band = remember(ahead) { ahead.sortedBy { it.date } }
    val large = isLargeText()
    val days = remember(line, band, today) { DaySpan.of(line.map { it.date } + band.map { it.date } + today.date) }
    val scale =
        remember(line, band, large) {
            val values = line.map { it.value } + band.flatMap { listOf(it.low, it.high) }
            spanScale(values, if (large) LARGE_TEXT_FAN_TICKS else FAN_TICKS)
        }
    val model =
        remember(line) {
            CartesianChartModel(
                LineCartesianLayerModel.build { series(line.map { it.date.toEpochDay() }, line.map { it.value }) }
            )
        }
    val drawn = listOf(rememberMarkedLine(line, color, surface))
    val layer =
        rememberLineCartesianLayer(
            lineProvider = remember(drawn) { LineCartesianLayer.LineProvider.series(drawn) },
            rangeProvider = remember(scale, days) { DayRange(days, scale) },
        )
    val label = rememberChartLabel()
    val rule = rememberLineComponent(Fill(KhepriTheme.colors.mutedForeground), 1.dp, TodayDashes)
    val chart =
        rememberCartesianChart(
            layer,
            startAxis = rememberValueAxis(scale, valueLabel),
            bottomAxis = rememberDayAxis(days, if (large) LARGE_TEXT_FAN_DAYS else FAN_DAYS, dateLabel),
            layerPadding = { CartesianLayerPadding(unscalableStart = 4.dp, unscalableEnd = 4.dp) },
            decorations =
                remember(band, color, scale, today, rule, label) {
                    listOf(RangeBand(band, color, scale), DayRules(listOf(today), rule, label))
                },
            getXStep = { _, _, _ -> 1.0 },
        )
    StillChartHost(chart, model, description, modifier)
}

/** The band from each day's low to its high, with its middle dotted through it. */
private data class RangeBand(val days: List<DatedRange>, val color: Color, val scale: ValueScale) : Decoration {
    override fun drawUnderLayers(context: CartesianDrawingContext) {
        if (days.size < 2) return
        with(context) {
            val band = Path()
            days.forEachIndexed { at, day -> band.to(at, xOf(day.x), yOf(day.high)) }
            days.asReversed().forEach { band.lineTo(xOf(it.x), yOf(it.low)) }
            band.close()
            canvas.drawPath(band, Paint().apply { color = this@RangeBand.color.copy(alpha = BAND_ALPHA) })
            val middle = Path()
            days.forEachIndexed { at, day -> middle.to(at, xOf(day.x), yOf(day.mid)) }
            canvas.drawPath(
                middle,
                Paint().apply {
                    color = this@RangeBand.color.copy(alpha = MIDDLE_ALPHA)
                    style = PaintingStyle.Stroke
                    strokeWidth = 1.dp.pixels
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.pixels, 4.dp.pixels))
                },
            )
        }
    }

    private fun CartesianDrawingContext.yOf(value: Double): Float =
        layerBounds.bottom - layerBounds.height * ((value - scale.min) / (scale.max - scale.min)).toFloat()
}

private val DatedRange.x: Double
    get() = date.toEpochDay().toDouble()

private fun Path.to(at: Int, x: Float, y: Float) = if (at == 0) moveTo(x, y) else lineTo(x, y)

private const val FAN_TICKS = 4
private const val LARGE_TEXT_FAN_TICKS = 2
private const val FAN_DAYS = 3
private const val LARGE_TEXT_FAN_DAYS = 2
private const val BAND_ALPHA = 0.15f
private const val MIDDLE_ALPHA = 0.5f
private val TodayDashes = DashedShape(dashLength = 2.dp, gapLength = 3.dp)
