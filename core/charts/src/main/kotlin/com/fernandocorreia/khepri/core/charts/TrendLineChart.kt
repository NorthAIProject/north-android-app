package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.LineCartesianLayerModel
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerPadding
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.ShapeComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.util.Locale

/**
 * A line through [points] at their own moments, oldest on the left and spaced by time, filling the space it is given:
 * no axes, no gestures, a monotone curve (iOS `.monotone`), and a y range from the lowest value to the highest rather
 * than from zero, as iOS's trend charts draw. One point draws a dot; none draws nothing. Accessibility services read
 * the range through [rangeLabel], given the lowest value and the highest with [unit] ("Range 118 to 122 mmHg"); a
 * single value reads alone ("72.4 kg"). [keepsLevel] leaves the room [MarkedLineChart] leaves around the values, so a
 * small change does not climb the whole height; for a small line beside a number it stands for.
 */
@Composable
public fun TrendLineChart(
    points: List<TrendPoint>,
    rangeLabel: (low: String, high: String) -> String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    color: Color = KhepriTheme.colors.signal,
    keepsLevel: Boolean = false,
) {
    val sorted = remember(points) { points.sortedBy { it.at } }
    if (sorted.isEmpty()) {
        Box(modifier)
        return
    }
    val description = rangeDescription(sorted, unit, LocalConfiguration.current.locales[0], rangeLabel)
    val model =
        remember(sorted) {
            val first = sorted.first().at
            CartesianChartModel(
                LineCartesianLayerModel.build {
                    series(x = sorted.map { hoursBetween(first, it.at) }, y = sorted.map { it.value })
                }
            )
        }
    val line =
        LineCartesianLayer.rememberLine(
            fill = remember(color) { LineCartesianLayer.LineFill.single(Fill(color)) },
            stroke = remember { LineCartesianLayer.LineStroke.Continuous(thickness = 2.dp, cap = StrokeCap.Round) },
            pointProvider =
                remember(color, sorted.size) {
                    if (sorted.size == 1) {
                        LineCartesianLayer.PointProvider.single(
                            LineCartesianLayer.Point(ShapeComponent(Fill(color), CircleShape), size = 6.dp)
                        )
                    } else {
                        null
                    }
                },
            interpolator = MonotoneInterpolator,
        )
    val layer =
        rememberLineCartesianLayer(
            lineProvider = remember(line) { LineCartesianLayer.LineProvider.series(line) },
            rangeProvider = remember(keepsLevel) { SpanRange(keepsLevel) },
        )
    val chart =
        rememberCartesianChart(
            layer,
            layerPadding = { CartesianLayerPadding(unscalableStart = EDGE, unscalableEnd = EDGE) },
            getXStep = { _, _, _ -> HOURS_PER_DAY },
        )
    CartesianChartHost(
        chart = chart,
        model = model,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState =
            rememberVicoZoomState(
                zoomEnabled = false,
                initialZoom = Zoom.Content,
                minZoom = Zoom.Content,
                maxZoom = Zoom.Content,
            ),
    )
}

/** [rangeLabel] of the lowest value and the highest with [unit], or the one value with [unit] when they match. */
internal fun rangeDescription(
    points: List<TrendPoint>,
    unit: String?,
    locale: Locale,
    rangeLabel: (low: String, high: String) -> String,
): String {
    val format = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    val low = format.format(points.minOf { it.value })
    val high = format.format(points.maxOf { it.value })
    val suffix = unit?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    return if (low == high) "$low$suffix" else rangeLabel(low, "$high$suffix")
}

private fun hoursBetween(from: Instant, to: Instant): Double =
    Duration.between(from, to).toMillis().toDouble() / Duration.ofHours(1).toMillis()

private const val HOURS_PER_DAY = 24.0
private const val SPAN_MARGIN = 0.08
private val EDGE = 3.dp

/**
 * The values' own span with a little room above and below, so the stroke is never cut; a flat line sits mid-height and
 * a single point sits mid-width.
 */
private data class SpanRange(val keepsLevel: Boolean) : CartesianLayerRangeProvider {
    override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore): Double =
        if (maxX > minX) minX else minX - 1

    override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore): Double =
        if (maxX > minX) maxX else maxX + 1

    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = minY - margin(minY, maxY)

    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = maxY + margin(minY, maxY)

    private fun margin(minY: Double, maxY: Double): Double =
        when {
            keepsLevel -> levelRoom(minY, maxY)
            maxY > minY -> (maxY - minY) * SPAN_MARGIN
            else -> 1.0
        }
}
