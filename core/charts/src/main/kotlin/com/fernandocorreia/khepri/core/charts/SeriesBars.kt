package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * A bar for each of [labels], side by side for more than one series, on an axis from zero. [band] is a shaded stretch
 * across the whole plot (the usual range) and [target] a dashed line across it; the axis makes room for both. The slots
 * in [faded] are drawn lighter (nights under the target). No values draws nothing. Accessibility services read
 * [description] and nothing else.
 */
@Composable
public fun SeriesBars(
    labels: List<String>,
    series: List<ChartSeries>,
    description: String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    band: ValueBand? = null,
    target: Double? = null,
    faded: Set<Int> = emptySet(),
) {
    if (series.all { it.values.isEmpty() }) {
        Box(modifier)
        return
    }
    val ticks = if (isLargeText()) LARGE_TEXT_BAR_TICKS else BAR_TICKS
    val scale = remember(series, band, target, ticks) { barScale(series, band, target, ticks) }
    val inks = series.mapIndexed { index, one -> one.inkAt(index) }
    val bandInk = KhepriTheme.colors.signal.copy(alpha = BAND_ALPHA)
    val targetInk = KhepriTheme.colors.mutedForeground
    SeriesPlot(labels, series, scale, description, valueLabel, modifier) { frame ->
        band?.let {
            val top = frame.y(it.high)
            drawRect(bandInk, Offset(frame.left, top), Size(frame.right - frame.left, frame.y(it.low) - top))
        }
        series.forEachIndexed { place, one ->
            drawBars(one.values, place, series.size, frame, inks[place], faded)
        }
        target?.let {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH_GAP.toPx()))
            val y = frame.y(it)
            drawLine(
                targetInk,
                Offset(frame.left, y),
                Offset(frame.right, y),
                TARGET_WIDTH.toPx(),
                pathEffect = dashes,
            )
        }
    }
}

private fun DrawScope.drawBars(
    values: List<Double?>,
    place: Int,
    places: Int,
    frame: SeriesFrame,
    ink: Color,
    faded: Set<Int>,
) {
    val group = (frame.slot * BAR_SHARE).coerceAtMost(MAX_BAR_WIDTH.toPx() * places)
    val width = group / places
    val along = if (layoutDirection == LayoutDirection.Rtl) places - 1 - place else place
    val between = if (places > 1) PAIR_GAP.toPx().coerceAtMost(width / 2) else 0f
    val corner = CornerRadius(BAR_CORNER.toPx().coerceAtMost(width / 2))
    values.forEachIndexed { index, value ->
        if (value == null || value <= 0) return@forEachIndexed
        val top = frame.y(value)
        drawRoundRect(
            color = if (index in faded) ink.copy(alpha = ink.alpha * FADED_ALPHA) else ink,
            topLeft = Offset(frame.x(index) - group / 2 + along * width + between / 2, top),
            size = Size(width - between, frame.bottom - top),
            cornerRadius = corner,
        )
    }
}

/** From zero to the tallest of the bars, the band and the target. */
internal fun barScale(series: List<ChartSeries>, band: ValueBand?, target: Double?, ticks: Int): ValueScale =
    zeroScale(
        maxOf(series.maxOf { one -> one.values.maxOfOrNull { it ?: 0.0 } ?: 0.0 }, band?.high ?: 0.0, target ?: 0.0),
        ticks,
    )

private const val BAR_TICKS = 3
private const val LARGE_TEXT_BAR_TICKS = 2
private const val BAR_SHARE = 0.7f
private const val BAND_ALPHA = 0.16f
private const val FADED_ALPHA = 0.55f
private val MAX_BAR_WIDTH = 28.dp
private val BAR_CORNER = 2.dp
private val PAIR_GAP = 1.dp
private val TARGET_WIDTH = 1.dp
private val DASH = 4.dp
private val DASH_GAP = 3.dp
