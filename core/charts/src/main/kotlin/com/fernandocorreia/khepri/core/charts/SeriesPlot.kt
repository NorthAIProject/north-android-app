package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import kotlin.math.roundToInt

/** One run of values over a chart's labels; a null is a gap. The first series is drawn in the signal colour. */
@Immutable
public data class ChartSeries(
    val label: String,
    val values: List<Double?>,
    val color: Color = Color.Unspecified,
)

/** Where a chart's slots and values fall inside [area]. */
internal class SeriesFrame(
    private val area: Rect,
    private val slots: Int,
    private val scale: ValueScale,
    private val reversed: Boolean,
    private val isRtl: Boolean,
) {
    val slot: Float = area.width / slots
    val left: Float = area.left
    val right: Float = area.right
    val bottom: Float = area.bottom

    /** The middle of the slot at [index], counted from the start edge. */
    fun x(index: Int): Float {
        val along = (index + MIDDLE) * slot
        return if (isRtl) area.right - along else area.left + along
    }

    fun y(value: Double): Float = area.bottom - heightShare(value, scale, reversed) * area.height
}

/**
 * The frame [SeriesBars] and [SeriesLines] share: values up the start side with a hairline at each, [labels] along the
 * bottom (five at most, three from font scale 1.5), [draw] inside, and a legend under more than one series. One element
 * for accessibility services, read as [description].
 */
@Composable
internal fun SeriesPlot(
    labels: List<String>,
    series: List<ChartSeries>,
    scale: ValueScale,
    description: String,
    valueLabel: (Double) -> String,
    modifier: Modifier = Modifier,
    reversed: Boolean = false,
    draw: DrawScope.(SeriesFrame) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = KhepriTheme.colors.mutedForeground)
    val shown = if (isLargeText()) LARGE_TEXT_SLOT_LABELS else SLOT_LABELS
    val slots = maxOf(labels.size, series.maxOf { it.values.size })
    val under =
        remember(labels, shown, style, measurer) {
            labelledSlots(labels.size, shown).associateWith { measurer.measure(labels[it], style, maxLines = 1) }
        }
    val beside =
        remember(scale, valueLabel, style, measurer) {
            scale.marks().associateWith { measurer.measure(valueLabel(it), style, maxLines = 1) }
        }
    val hairline = KhepriTheme.colors.border
    Column(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
    ) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val isRtl = layoutDirection == LayoutDirection.Rtl
            val aside = beside.values.maxOf { it.size.width } + LABEL_GAP.toPx()
            val area =
                Rect(
                    left = if (isRtl) 0f else aside,
                    top = beside.values.maxOf { it.size.height } / 2f,
                    right = if (isRtl) size.width - aside else size.width,
                    bottom = size.height - (under.values.maxOfOrNull { it.size.height } ?: 0) - LABEL_GAP.toPx(),
                )
            val frame = SeriesFrame(area, slots, scale, reversed, isRtl)
            beside.forEach { (value, text) ->
                val y = frame.y(value)
                drawLine(hairline, Offset(area.left, y), Offset(area.right, y), HAIRLINE.toPx())
                val x = if (isRtl) size.width - text.size.width else aside - LABEL_GAP.toPx() - text.size.width
                drawText(text, topLeft = Offset(x, y - text.size.height / 2f))
            }
            draw(frame)
            drawSlotLabels(under, frame)
        }
        if (series.size > 1) SeriesLegend(series)
    }
}

/** Each label under its slot and kept inside the chart, from the first on; one that would touch another is left out. */
private fun DrawScope.drawSlotLabels(labels: Map<Int, TextLayoutResult>, frame: SeriesFrame) {
    val taken = mutableListOf<ClosedFloatingPointRange<Float>>()
    val room = LABEL_ROOM.toPx()
    labels.forEach { (index, text) ->
        val width = text.size.width.toFloat()
        val left = (frame.x(index) - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
        val span = (left - room)..(left + width + room)
        if (taken.none { it.start < span.endInclusive && span.start < it.endInclusive }) {
            taken += span
            drawText(text, topLeft = Offset(left, frame.bottom + LABEL_GAP.toPx()))
        }
    }
}

@Composable
private fun SeriesLegend(series: List<ChartSeries>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        series.forEachIndexed { index, one ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(KEY_SIZE).background(one.inkAt(index), CircleShape))
                Text(
                    one.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

/** The series' own colour, or the signal colour for the first and a muted one for any after it. */
@Composable
internal fun ChartSeries.inkAt(index: Int): Color =
    when {
        color != Color.Unspecified -> color
        index == 0 -> KhepriTheme.colors.signal
        else -> KhepriTheme.colors.mutedForeground
    }

/** The places in [values] with no gap between them, run by run. */
internal fun unbrokenRuns(values: List<Double?>): List<List<Int>> {
    val runs = mutableListOf<MutableList<Int>>()
    values.forEachIndexed { index, value ->
        if (value == null) return@forEachIndexed
        if (index > 0 && values[index - 1] != null) runs.last() += index else runs += mutableListOf(index)
    }
    return runs
}

/** Which of [count] slots keep their label so that at most [labels] show: evenly apart, counted from the first. */
internal fun labelledSlots(count: Int, labels: Int): List<Int> {
    val every = ((count + labels - 1) / labels).coerceAtLeast(1)
    return (0 until count step every).toList()
}

/** How far up the plot [value] sits, from 0 to 1. */
internal fun heightShare(value: Double, scale: ValueScale, reversed: Boolean): Float {
    val share = ((value - scale.min) / (scale.max - scale.min)).toFloat().coerceIn(0f, 1f)
    return if (reversed) 1f - share else share
}

/** Every labelled value of the axis, the lowest first. */
private fun ValueScale.marks(): List<Double> = (0..((max - min) / step).roundToInt()).map { min + it * step }

internal const val MIDDLE = 0.5f
private const val SLOT_LABELS = 5
private const val LARGE_TEXT_SLOT_LABELS = 3
private val HAIRLINE = 1.dp
private val LABEL_GAP = 6.dp
private val LABEL_ROOM = 4.dp
private val KEY_SIZE = 8.dp
