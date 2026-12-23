package com.fernandocorreia.khepri.core.charts

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.patrykandpatrick.vico.compose.cartesian.CartesianChart
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.CartesianDrawingContext
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.Zoom
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.layer.CartesianLayerDimensions
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.Insets
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.patrykandpatrick.vico.compose.common.component.TextComponent
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent

/** From this font scale a chart shows fewer axis labels, so the ones left do not run into each other. */
internal const val LARGE_TEXT_SCALE = 1.5f

@Composable internal fun isLargeText(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/** The small muted text of axis labels and marks; it scales with the font size setting. */
@Composable
internal fun rememberChartLabel(color: Color = KhepriTheme.colors.mutedForeground): TextComponent =
    rememberAxisLabelComponent(
        style = MaterialTheme.typography.labelSmall.copy(color = color),
        margins = Insets(horizontal = 4.dp, vertical = 2.dp),
        padding = Insets.Zero,
    )

/** A solid hairline: grid lines are never dashed, so they cannot pass for a rule that marks a day. */
@Composable
internal fun rememberChartHairline(): LineComponent = rememberLineComponent(Fill(KhepriTheme.colors.border), 1.dp)

/** Values up the start side every [ValueScale.step], as [valueLabel] writes them, with a hairline across at each. */
@Composable
internal fun rememberValueAxis(
    scale: ValueScale,
    valueLabel: (Double) -> String,
): VerticalAxis<Axis.Position.Vertical.Start> =
    VerticalAxis.rememberStart(
        line = null,
        label = rememberChartLabel(),
        valueFormatter = remember(valueLabel) { CartesianValueFormatter { _, value, _ -> valueLabel(value) } },
        tick = null,
        guideline = rememberChartHairline(),
        itemPlacer = remember(scale.step) { VerticalAxis.ItemPlacer.step({ scale.step }) },
    )

/**
 * Draws [chart] to fill its space with no scrolling, zooming or marker, as one element that accessibility services read
 * as [description]. The host is rebuilt when the density or font scale changes: Vico keeps measured text by its words
 * and style alone, so a label would otherwise stay at its old size.
 */
@Composable
internal fun StillChartHost(
    chart: CartesianChart,
    model: CartesianChartModel,
    description: String,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    key(density.density, density.fontScale) {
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
}

/** Keeps a label's height at each of [values] and no room at the edges: what is written there is drawn elsewhere. */
internal data class ListedLabels(private val values: List<Double>) : HorizontalAxis.ItemPlacer {
    override fun getLabelValues(
        context: CartesianDrawingContext,
        visibleXRange: ClosedFloatingPointRange<Double>,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = values

    override fun getWidthMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
    ): List<Double> = emptyList()

    override fun getHeightMeasurementLabelValues(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        fullXRange: ClosedFloatingPointRange<Double>,
        maxLabelWidth: Float,
    ): List<Double> = values

    override fun getStartLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float,
    ): Float = 0f

    override fun getEndLayerMargin(
        context: CartesianMeasuringContext,
        layerDimensions: CartesianLayerDimensions,
        tickThickness: Float,
        maxLabelWidth: Float,
    ): Float = 0f
}

/**
 * Which of [count] weeks keep their label so that at most [labels] show across the chart: counted back from the last
 * week, the running one, which always keeps its own. A chart is never narrower than [MIN_WEEK_SLOTS] weeks, so a short
 * one is thinned as if it had that many.
 */
internal fun labelledWeeks(count: Int, labels: Int): List<Int> {
    if (count <= 0) return emptyList()
    val every = ((maxOf(count, MIN_WEEK_SLOTS) + labels - 1) / labels.coerceAtLeast(1)).coerceAtLeast(1)
    return (0 until count).filter { (count - 1 - it) % every == 0 }
}

/** Fewer weeks than this keep the width this many would have, against the end. */
internal const val MIN_WEEK_SLOTS = 6
internal const val WEEK_LABELS = 4
internal const val LARGE_TEXT_WEEK_LABELS = 2
