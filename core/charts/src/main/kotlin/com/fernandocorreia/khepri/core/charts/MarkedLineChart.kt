package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.DashedShape
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Position
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.TextComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import java.time.LocalDate

/** One day's value on the line; [marked] days carry the larger ringed dot (a record day). */
@Immutable public data class MarkedPoint(val date: LocalDate, val value: Double, val marked: Boolean = false)

/** One day's raw reading under the line. */
@Immutable public data class DatedValue(val date: LocalDate, val value: Double)

/** The range a value is expected in on a day ahead. */
@Immutable public data class DatedRange(val date: LocalDate, val low: Double, val mid: Double, val high: Double)

/** A day to rule off (a change of plan), with the short word drawn beside the rule. */
@Immutable public data class DateRule(val date: LocalDate, val label: String)

/**
 * A line through [points] on a true date axis: a day apart is the same distance anywhere on it, so a gap in the dates
 * is a gap in the line's pace, not a missing point. [MarkedPoint.marked] days carry a larger dot ringed in [surface];
 * other days have none, except a lone point, which is a dot. [rawPoints] are drawn under the line as faint dots with no
 * line (daily weigh-ins under their trend). [rules] are dashed vertical rules with their label at the top; one outside
 * the days drawn is left out. Dates run along the bottom as [dateLabel] writes them and values up the start side as
 * [valueLabel] writes them, on an axis that leaves room around the values instead of starting at zero; from font scale
 * 1.5 both carry fewer labels. Values are drawn as given: convert units before calling. No points draws nothing.
 * Accessibility services read [description] and nothing else.
 */
@Composable
public fun MarkedLineChart(
    points: List<MarkedPoint>,
    description: String,
    dateLabel: (LocalDate) -> String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    rawPoints: List<DatedValue> = emptyList(),
    rules: List<DateRule> = emptyList(),
    color: Color = KhepriTheme.colors.signal,
    surface: Color = KhepriTheme.colors.card,
) {
    val line = remember(points) { points.sortedBy { it.date } }
    val raw = remember(rawPoints) { rawPoints.sortedBy { it.date } }
    if (line.isEmpty() && raw.isEmpty()) {
        Box(modifier)
        return
    }
    val large = isLargeText()
    val days = remember(line, raw) { DaySpan.of(line.map { it.date } + raw.map { it.date }) }
    val scale =
        remember(line, raw, large) {
            spanScale(line.map { it.value } + raw.map { it.value }, if (large) LARGE_TEXT_TICKS else TICKS)
        }
    val model =
        remember(line, raw) {
            CartesianChartModel(
                LineCartesianLayerModel.build {
                    if (raw.isNotEmpty()) series(raw.map { it.date.toEpochDay() }, raw.map { it.value })
                    if (line.isNotEmpty()) series(line.map { it.date.toEpochDay() }, line.map { it.value })
                }
            )
        }
    val lines = buildList {
        if (raw.isNotEmpty()) add(rememberRawDots(color))
        if (line.isNotEmpty()) add(rememberMarkedLine(line, color, surface))
    }
    val layer =
        rememberLineCartesianLayer(
            lineProvider = remember(lines) { LineCartesianLayer.LineProvider.series(lines) },
            rangeProvider = remember(scale, days) { DayRange(days, scale) },
        )
    val label = rememberChartLabel()
    val rule = rememberLineComponent(Fill(KhepriTheme.colors.mutedForeground), RULE_WIDTH, RuleDashes)
    val chart =
        rememberCartesianChart(
            layer,
            startAxis = rememberValueAxis(scale, valueLabel),
            bottomAxis = rememberDayAxis(days, if (large) LARGE_TEXT_DAY_LABELS else DAY_LABELS, dateLabel),
            layerPadding = { CartesianLayerPadding(unscalableStart = EDGE, unscalableEnd = EDGE) },
            decorations = remember(rules, rule, label) { listOf(DayRules(rules, rule, label)) },
            getXStep = { _, _, _ -> 1.0 },
        )
    StillChartHost(chart, model, description, modifier)
}

@Composable
private fun rememberRawDots(color: Color): LineCartesianLayer.Line {
    val dot = remember(color) { ShapeComponent(Fill(color.copy(alpha = RAW_ALPHA)), CircleShape) }
    return LineCartesianLayer.rememberLine(
        fill = remember { LineCartesianLayer.LineFill.single(Fill.Transparent) },
        stroke = remember { LineCartesianLayer.LineStroke.Continuous(thickness = 0.dp) },
        pointProvider =
            remember(dot) { LineCartesianLayer.PointProvider.single(LineCartesianLayer.Point(dot, RAW_DOT)) },
    )
}

@Composable
internal fun rememberMarkedLine(line: List<MarkedPoint>, color: Color, surface: Color): LineCartesianLayer.Line =
    LineCartesianLayer.rememberLine(
        fill = remember(color) { LineCartesianLayer.LineFill.single(Fill(color)) },
        stroke = remember { LineCartesianLayer.LineStroke.Continuous(thickness = LINE_WIDTH, cap = StrokeCap.Round) },
        pointProvider = remember(line, color, surface) { MarkedDots(line, color, surface) },
    )

/** The larger ringed dot on marked days, and a plain dot for a point that has no line to sit on. */
private class MarkedDots(line: List<MarkedPoint>, color: Color, surface: Color) : LineCartesianLayer.PointProvider {
    private val markedDays = line.filter { it.marked }.map { it.date.toEpochDay().toDouble() }.toSet()
    private val alone = line.size == 1
    private val ringed =
        LineCartesianLayer.Point(
            ShapeComponent(Fill(color), CircleShape, strokeFill = Fill(surface), strokeThickness = RING_WIDTH),
            MARKED_DOT,
        )
    private val plain = LineCartesianLayer.Point(ShapeComponent(Fill(color), CircleShape), LONE_DOT)

    override fun getPoint(entry: LineCartesianLayerModel.Entry, extraStore: ExtraStore): LineCartesianLayer.Point? =
        when {
            entry.x in markedDays -> ringed
            alone -> plain
            else -> null
        }

    override fun getLargestPoint(extraStore: ExtraStore): LineCartesianLayer.Point = ringed

    override fun equals(other: Any?): Boolean =
        other is MarkedDots && markedDays == other.markedDays && alone == other.alone && ringed == other.ringed

    override fun hashCode(): Int = 31 * (31 * markedDays.hashCode() + alone.hashCode()) + ringed.hashCode()
}

/** The first and last day drawn, as epoch days. A single day gets a day either side, so it sits mid-width. */
internal data class DaySpan(val first: Double, val last: Double, val lone: Boolean) {
    val length: Double
        get() = last - first

    companion object {
        fun of(dates: List<LocalDate>): DaySpan {
            val first = dates.min().toEpochDay().toDouble()
            val last = dates.max().toEpochDay().toDouble()
            return if (last > first) DaySpan(first, last, lone = false) else DaySpan(first - 1, last + 1, lone = true)
        }
    }
}

internal data class DayRange(val days: DaySpan, val scale: ValueScale) : CartesianLayerRangeProvider {
    override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore): Double = days.first

    override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore): Double = days.last

    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = scale.min

    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = scale.max
}

/**
 * Dates along the bottom with ticks and no grid lines. About [labels] of them, evenly spaced from the first day, with
 * the first and last kept inside the chart; a single day is labelled alone.
 */
@Composable
internal fun rememberDayAxis(days: DaySpan, labels: Int, dateLabel: (LocalDate) -> String) =
    HorizontalAxis.rememberBottom(
        line = rememberChartHairline(),
        label = rememberChartLabel(),
        valueFormatter =
            remember(dateLabel) {
                CartesianValueFormatter { _, day, _ -> dateLabel(LocalDate.ofEpochDay(day.toLong())) }
            },
        tick = rememberChartHairline(),
        guideline = null,
        itemPlacer =
            remember(days, labels) {
                val every = if (days.lone) LONE_DAY_SPACING else dayLabelSpacing(days.length, labels)
                HorizontalAxis.ItemPlacer.aligned(
                    spacing = { every },
                    offset = { if (days.lone) 1 else 0 },
                    addExtremeLabelPadding = days.lone,
                    shiftExtremeLabels = !days.lone,
                )
            },
    )

/** How many days apart the date labels sit, so that about [labels] of them cover [length] days. */
internal fun dayLabelSpacing(length: Double, labels: Int): Int =
    (length / (labels - 1).coerceAtLeast(1)).toInt().coerceAtLeast(1)

/** Where [day] is across the chart. */
internal fun CartesianDrawingContext.xOf(day: Double): Float {
    val start = if (isLtr) layerBounds.left else layerBounds.right
    val steps = ((day - ranges.minX) / ranges.xStep).toFloat()
    return start + layoutDirectionMultiplier * (layerDimensions.startPadding + layerDimensions.xSpacing * steps) -
        scroll
}

/** Where [value] is up the chart. */
internal fun CartesianDrawingContext.yOf(value: Double, scale: ValueScale): Float =
    layerBounds.bottom - layerBounds.height * ((value - scale.min) / (scale.max - scale.min)).toFloat()

/** Dashed vertical rules on their days, each with its label at the top, on the side of the rule that has room. */
internal class DayRules(
    private val rules: List<DateRule>,
    private val line: LineComponent,
    private val label: TextComponent,
) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        with(context) {
            rules.forEach { rule ->
                val day = rule.date.toEpochDay().toDouble()
                if (day < ranges.minX || day > ranges.maxX) return@forEach
                val x = xOf(day)
                line.drawVertical(context, x, layerBounds.top, layerBounds.bottom)
                if (rule.label.isBlank()) return@forEach
                val width = label.getWidth(context, rule.label)
                val roomAfter = if (isLtr) layerBounds.right - x else x - layerBounds.left
                label.draw(
                    context = context,
                    text = rule.label,
                    x = x,
                    y = layerBounds.top,
                    horizontalPosition = if (roomAfter >= width) Position.Horizontal.End else Position.Horizontal.Start,
                    verticalPosition = Position.Vertical.Bottom,
                    maxWidth = layerBounds.width.toInt(),
                )
            }
        }
    }

    override fun equals(other: Any?): Boolean =
        other is DayRules && rules == other.rules && line == other.line && label == other.label

    override fun hashCode(): Int = 31 * (31 * rules.hashCode() + line.hashCode()) + label.hashCode()
}

private const val TICKS = 4
private const val LARGE_TEXT_TICKS = 2
private const val DAY_LABELS = 3
private const val LARGE_TEXT_DAY_LABELS = 2
private const val LONE_DAY_SPACING = 3
private const val RAW_ALPHA = 0.35f
private val LINE_WIDTH = 2.dp
private val RULE_WIDTH = 1.5.dp
private val RING_WIDTH = 2.dp
private val MARKED_DOT = 12.dp
private val LONE_DOT = 8.dp
private val RAW_DOT = 5.dp
private val EDGE = 4.dp
private val RuleDashes = DashedShape(dashLength = 4.dp, gapLength = 3.dp)
