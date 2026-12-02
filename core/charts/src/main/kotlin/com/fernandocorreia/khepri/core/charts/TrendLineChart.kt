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
import java.util.Locale

/**
 * A line through [points] by day, oldest on the left, filling the space it is given: no axes, no gestures, and a y
 * range from the lowest value to the highest rather than from zero, as iOS's trend charts draw. One point draws a dot;
 * none draws nothing. Accessibility services read the range with [unit] ("118–122 mmHg").
 */
@Composable
public fun TrendLineChart(
    points: List<TrendPoint>,
    modifier: Modifier = Modifier,
    unit: String? = null,
    color: Color = KhepriTheme.colors.signal,
) {
    val sorted = remember(points) { points.sortedBy { it.at } }
    if (sorted.isEmpty()) {
        Box(modifier)
        return
    }
    val description = rangeDescription(sorted, unit, LocalConfiguration.current.locales[0])
    val model =
        remember(sorted) {
            CartesianChartModel(
                LineCartesianLayerModel.build {
                    series(x = sorted.map { it.at.toEpochDay() }, y = sorted.map { it.value })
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
            interpolator = remember { LineCartesianLayer.Interpolator.cubic() },
        )
    val layer =
        rememberLineCartesianLayer(
            lineProvider = remember(line) { LineCartesianLayer.LineProvider.series(line) },
            rangeProvider = SpanRange,
        )
    val chart =
        rememberCartesianChart(
            layer,
            layerPadding = { CartesianLayerPadding(unscalableStart = EDGE, unscalableEnd = EDGE) },
        )
    CartesianChartHost(
        chart = chart,
        model = model,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(zoomEnabled = false, initialZoom = Zoom.Content),
    )
}

/** "118–122 mmHg", or "72.4 kg" when every value is the same. */
internal fun rangeDescription(points: List<TrendPoint>, unit: String?, locale: Locale): String {
    val format = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
    val low = format.format(points.minOf { it.value })
    val high = format.format(points.maxOf { it.value })
    val range = if (low == high) low else "$low–$high"
    return listOfNotNull(range, unit?.takeIf { it.isNotBlank() }).joinToString(" ")
}

private val EDGE = 3.dp

/**
 * The values' own span with a little room above and below, so the stroke is never cut; a flat line sits mid-height and
 * a single day sits mid-width.
 */
private object SpanRange : CartesianLayerRangeProvider {
    override fun getMinX(minX: Double, maxX: Double, extraStore: ExtraStore): Double =
        if (maxX > minX) minX else minX - 1

    override fun getMaxX(minX: Double, maxX: Double, extraStore: ExtraStore): Double =
        if (maxX > minX) maxX else maxX + 1

    override fun getMinY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = minY - margin(minY, maxY)

    override fun getMaxY(minY: Double, maxY: Double, extraStore: ExtraStore): Double = maxY + margin(minY, maxY)

    private fun margin(minY: Double, maxY: Double): Double = if (maxY > minY) (maxY - minY) * MARGIN else 1.0

    private const val MARGIN = 0.08
}
