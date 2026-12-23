package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.ColumnCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.Decoration
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Position
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.component.TextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore

/**
 * A bar a week, oldest first, with the last one hatched: it is the running week and is not over. A line joins the weeks
 * that have a [WeekLoad.usual] and stops where they stop, so a caller that leaves the running week out gets a line that
 * ends at the last finished week; one such week alone is a dot. Values run up the start side from zero as [valueLabel]
 * writes them. At most four weeks keep their label (two from font scale 1.5), counted back from the running week, which
 * always keeps its own; a label with no room is left out. Fewer than six weeks keep the width of six, against the end.
 * No weeks draws nothing. Accessibility services read [description] and nothing else.
 */
@Composable
public fun LoadBars(
    weeks: List<WeekLoad>,
    description: String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
    usualColor: Color = KhepriTheme.colors.foreground,
) {
    if (weeks.isEmpty()) {
        Box(modifier)
        return
    }
    val large = isLargeText()
    val usual = remember(weeks) { weeks.mapIndexedNotNull { index, week -> week.usual?.let { index to it } } }
    val scale =
        remember(weeks, large) {
            zeroScale(weeks.maxOf { maxOf(it.value, it.usual ?: 0.0) }, if (large) LARGE_TEXT_TICKS else TICKS)
        }
    val range = remember(weeks.size, scale) { WeekRange(weeks.size, scale) }
    val model =
        remember(weeks, usual) {
            val columns = ColumnCartesianLayerModel.build { series(weeks.indices.toList(), weeks.map { it.value }) }
            if (usual.isEmpty()) {
                CartesianChartModel(columns)
            } else {
                CartesianChartModel(
                    columns,
                    LineCartesianLayerModel.build { series(usual.map { it.first }, usual.map { it.second }) },
                )
            }
        }
    val columns =
        rememberColumnCartesianLayer(
            columnProvider = rememberWeekColumns(weeks.lastIndex, color),
            groupSpacing = COLUMN_GAP,
            rangeProvider = range,
        )
    val layers =
        if (usual.isEmpty()) arrayOf(columns) else arrayOf(columns, rememberUsualLine(usual.size, usualColor, range))
    val text = rememberChartLabel()
    val labels =
        remember(weeks, large) {
            labelledWeeks(weeks.size, if (large) LARGE_TEXT_WEEK_LABELS else WEEK_LABELS)
                .filter { weeks[it].label.isNotBlank() }
                .associateWith { weeks[it].label }
        }
    val chart =
        rememberCartesianChart(
            *layers,
            startAxis = rememberValueAxis(scale, valueLabel),
            bottomAxis = rememberWeekAxis(labels, weeks.lastIndex),
            decorations = listOf(remember(labels, text) { WeekLabels(labels, text) }),
        )
    StillChartHost(chart, model, description, modifier)
}

/**
 * Solid bars, and the running week's hatched inside an outline. The gaps of the hatch are the same colour with no
 * alpha: a gradient's colours must share one colour space.
 */
@Composable
private fun rememberWeekColumns(running: Int, color: Color): ColumnCartesianLayer.ColumnProvider {
    val stripe = with(LocalDensity.current) { HATCH.toPx() }
    return remember(running, color, stripe) {
        val shape = RoundedCornerShape(topStart = COLUMN_CORNER, topEnd = COLUMN_CORNER)
        val clear = color.copy(alpha = 0f)
        val hatch =
            Brush.linearGradient(
                0f to color,
                HATCH_INK to color,
                HATCH_INK to clear,
                1f to clear,
                start = Offset.Zero,
                end = Offset(stripe, stripe),
                tileMode = TileMode.Repeated,
            )
        LoadColumns(
            running = running.toDouble(),
            finished = LineComponent(Fill(color), COLUMN_WIDTH, shape),
            unfinished =
                LineComponent(Fill(hatch), COLUMN_WIDTH, shape, strokeFill = Fill(color), strokeThickness = 1.dp),
        )
    }
}

private data class LoadColumns(val running: Double, val finished: LineComponent, val unfinished: LineComponent) :
    ColumnCartesianLayer.ColumnProvider {
    override fun getColumn(entry: ColumnCartesianLayerModel.Entry, extraStore: ExtraStore): LineComponent =
        if (entry.x == running) unfinished else finished

    override fun getWidestSeriesColumn(seriesKey: Any, seriesIndex: Int, extraStore: ExtraStore): LineComponent =
        finished
}

@Composable
private fun rememberUsualLine(points: Int, color: Color, range: WeekRange): LineCartesianLayer {
    val line =
        LineCartesianLayer.rememberLine(
            fill = remember(color) { LineCartesianLayer.LineFill.single(Fill(color)) },
            stroke = remember { LineCartesianLayer.LineStroke.Continuous(thickness = 2.dp, cap = StrokeCap.Round) },
            pointProvider =
                remember(color, points) {
                    val dot = LineCartesianLayer.Point(ShapeComponent(Fill(color), CircleShape), LONE_DOT)
                    if (points == 1) LineCartesianLayer.PointProvider.single(dot) else null
                },
        )
    return rememberLineCartesianLayer(
        lineProvider = remember(line) { LineCartesianLayer.LineProvider.series(line) },
        pointSpacing = 1.dp,
        rangeProvider = range,
    )
}

/** Week [count] - 1 is against the end; the bars never spread wider than [MIN_WEEK_SLOTS] weeks would. */
private data class WeekRange(val count: Int, val scale: ValueScale) : CartesianLayerRangeProvider {
    override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore): Double =
        (count - maxOf(count, MIN_WEEK_SLOTS)).toDouble()

    override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore): Double = (count - 1).toDouble()

    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = scale.min

    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = scale.max
}

/**
 * Keeps the height of a row of labels under the bars, written unseen, even when no week has one; [WeekLabels] writes
 * the ones that show.
 */
@Composable
private fun rememberWeekAxis(labels: Map<Int, String>, running: Int) =
    HorizontalAxis.rememberBottom(
        line = rememberChartHairline(),
        label = rememberChartLabel(Color.Transparent),
        valueFormatter =
            remember(labels) {
                CartesianValueFormatter { _, week, _ -> labels[week.toInt()] ?: UNSEEN }
            },
        tick = null,
        guideline = null,
        itemPlacer =
            remember(labels, running) { ListedLabels(labels.keys.ifEmpty { setOf(running) }.map { it.toDouble() }) },
    )

/**
 * Each label centred under its week and kept inside the chart, newest first; one that would touch another is left out.
 * Vico's own axis would cut the running week's label short instead.
 */
private data class WeekLabels(val labels: Map<Int, String>, val label: TextComponent) : Decoration {
    override fun drawOverLayers(context: CartesianDrawingContext) {
        with(context) {
            val start = if (isLtr) layerBounds.left else layerBounds.right
            val origin = start + layoutDirectionMultiplier * layerDimensions.startPadding - scroll
            val taken = mutableListOf<ClosedFloatingPointRange<Float>>()
            labels.entries
                .sortedByDescending { it.key }
                .forEach { (week, text) ->
                    val steps = ((week - ranges.minX) / ranges.xStep).toFloat()
                    val half = label.getWidth(context, text) / 2
                    val center =
                        (origin + layoutDirectionMultiplier * layerDimensions.xSpacing * steps).coerceIn(
                            layerBounds.left + half,
                            (layerBounds.right - half).coerceAtLeast(layerBounds.left + half),
                        )
                    val span = (center - half)..(center + half)
                    if (taken.none { it.start < span.endInclusive && span.start < it.endInclusive }) {
                        taken += span
                        label.draw(
                            context = context,
                            text = text,
                            x = center,
                            y = layerBounds.bottom + LABEL_DROP.pixels,
                            verticalPosition = Position.Vertical.Bottom,
                        )
                    }
                }
        }
    }
}

private const val UNSEEN = "0"
private const val TICKS = 3
private const val LARGE_TEXT_TICKS = 2
private const val HATCH_INK = 0.45f
private val HATCH = 4.dp
private val COLUMN_WIDTH = 16.dp
private val COLUMN_GAP = 8.dp
private val COLUMN_CORNER = 2.dp
private val LONE_DOT = 8.dp
private val LABEL_DROP = 1.dp
