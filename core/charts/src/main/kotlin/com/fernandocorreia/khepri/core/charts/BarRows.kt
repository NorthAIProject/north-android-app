package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** The range a row's bar is read against, in the row's own units. */
@Immutable public data class ValueBand(val low: Double, val high: Double)

/**
 * One row: [label] and the caller's [valueText] above a bar of [value]. [band] is drawn behind the bar and [previous]
 * as a tick across it; either is left out when null. Accessibility services read [description] for the whole row.
 */
@Immutable
public data class BandBarRow(
    val label: String,
    val value: Double,
    val valueText: String,
    val description: String,
    val band: ValueBand? = null,
    val previous: Double? = null,
)

/**
 * Horizontal bars, a row each, on one shared scale: the largest value, band top or previous value of any row, or
 * [scaleMax] when the caller keeps one scale across several charts (so stepping weeks moves the bars, not the axis).
 * Each row is its name and numbers at their own text size, which wrap under each other when they do not fit side by
 * side, then a thin bar over its [BandBarRow.band] with a tick at [BandBarRow.previous]. Each row is one element for
 * accessibility services.
 */
@Composable
public fun BandBarChart(
    rows: List<BandBarRow>,
    modifier: Modifier = Modifier,
    scaleMax: Double? = null,
    color: Color = KhepriTheme.colors.signal,
) {
    val most = scaleMax ?: rows.maxOfOrNull { maxOf(it.value, it.band?.high ?: 0.0, it.previous ?: 0.0) } ?: 0.0
    val band = KhepriTheme.colors.mutedForeground.copy(alpha = BAND_ALPHA)
    val tick = KhepriTheme.colors.foreground
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
        rows.forEach { row ->
            Column(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = row.description },
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
            ) {
                RowCaption(row.label, row.valueText)
                Canvas(Modifier.fillMaxWidth().height(TRACK_HEIGHT)) {
                    startToEnd {
                        val unit = if (most > 0) size.width / most.toFloat() else 0f
                        row.band?.let { drawBand(it, unit, band) }
                        drawBar(row.value.toFloat() * unit, BAR_HEIGHT, color)
                        row.previous?.let { drawTick(it.toFloat() * unit, tick) }
                    }
                }
            }
        }
    }
}

/** One side of a pair: its [label], the caller's [valueText], and the [value] its bar is as long as. */
@Immutable public data class PairedBar(val label: String, val value: Double, val valueText: String)

/**
 * Two labelled bars on one scale, the longer one full width. Both are drawn alike, so neither reads as the right one.
 * Accessibility services read [description] for the pair and nothing else.
 */
@Composable
public fun PairedBars(
    first: PairedBar,
    second: PairedBar,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
) {
    val most = maxOf(first.value, second.value)
    val track = KhepriTheme.colors.muted
    Column(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        listOf(first, second).forEach { side ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
                RowCaption(side.label, side.valueText)
                Canvas(Modifier.fillMaxWidth().height(BAR_HEIGHT)) {
                    startToEnd {
                        drawBar(size.width, BAR_HEIGHT, track)
                        if (most > 0) drawBar(size.width * (side.value / most).toFloat(), BAR_HEIGHT, color)
                    }
                }
            }
        }
    }
}

/** The name at the start and the numbers at the end; the numbers move under the name when both do not fit. */
@Composable
private fun RowCaption(label: String, valueText: String) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.foreground)
        Text(valueText, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
    }
}

/** Draws with x running from the start edge, so a bar grows from the right in a right-to-left layout. */
private inline fun DrawScope.startToEnd(draw: DrawScope.() -> Unit) {
    if (layoutDirection == LayoutDirection.Rtl) scale(scaleX = -1f, scaleY = 1f) { draw() } else draw()
}

private fun DrawScope.drawBand(band: ValueBand, unit: Float, color: Color) {
    val left = (band.low.toFloat() * unit).coerceIn(0f, size.width)
    val width = ((band.high - band.low).toFloat() * unit).coerceAtLeast(MIN_BAND.toPx()).coerceAtMost(size.width - left)
    drawRoundRect(color, Offset(left, 0f), Size(width, size.height), CornerRadius(BAND_CORNER.toPx()))
}

private fun DrawScope.drawBar(length: Float, height: Dp, color: Color) {
    val thickness = height.toPx()
    val width = length.coerceIn(0f, size.width)
    if (width <= 0f) return
    drawRoundRect(
        color,
        Offset(0f, (size.height - thickness) / 2),
        Size(width.coerceAtLeast(thickness), thickness),
        CornerRadius(thickness / 2),
    )
}

private fun DrawScope.drawTick(at: Float, color: Color) {
    val width = TICK_WIDTH.toPx()
    drawRect(color, Offset(at.coerceIn(0f, size.width - width), 0f), Size(width, size.height))
}

private const val BAND_ALPHA = 0.3f
private val TRACK_HEIGHT = 16.dp
private val BAR_HEIGHT = 6.dp
private val TICK_WIDTH = 2.dp
private val MIN_BAND = 2.dp
private val BAND_CORNER = 3.dp
private val ROW_GAP = 6.dp
