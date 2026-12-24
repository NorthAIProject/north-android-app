package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import kotlin.math.ceil

/**
 * A bar a day, oldest first, each with its own number over it instead of an axis. A day with nothing has no bar and no
 * number. Where the labels do not fit side by side, every second or third day keeps its own, counted back from the
 * last; the tallest bar keeps its number always. No days draws nothing. Accessibility services read [description] and
 * nothing else.
 */
@Composable
public fun DayBars(
    days: List<DayBar>,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.signal,
) {
    if (days.isEmpty()) {
        Box(modifier)
        return
    }
    val measurer = rememberTextMeasurer()
    val quiet = MaterialTheme.typography.labelSmall.copy(color = KhepriTheme.colors.mutedForeground)
    val loud = quiet.copy(color = KhepriTheme.colors.foreground)
    val words = remember(days, quiet, loud, measurer) { days.map { it.words(measurer, quiet, loud) } }
    val floor = KhepriTheme.colors.border
    Canvas(modifier.clearAndSetSemantics { contentDescription = description }) {
        val slot = size.width / days.size
        val every = labelStep(words.maxOf { it.width } + LABEL_ROOM.toPx(), slot)
        val over = words.maxOf { it.value.size.height } + LABEL_GAP.toPx()
        val bottom = size.height - words.maxOf { it.label.size.height } - LABEL_GAP.toPx()
        val bars = bars(days, slot, over, bottom)
        drawLine(floor, Offset(0f, bottom), Offset(size.width, bottom), FLOOR.toPx())
        bars.forEach { drawRoundRect(color, it.topLeft, it.size, CornerRadius(CORNER.toPx())) }
        val named = bars.indices.filter { (days.lastIndex - it) % every == 0 }
        named.forEach { drawCentered(words[it].label, bars[it].center.x, top = bottom + LABEL_GAP.toPx()) }
        val most = days.indices.maxWith(compareBy({ days[it].value }, { it in named }))
        val mostSpan = spanOf(words[most].value, bars[most].center.x)
        val numbered = named.filter { it == most || !spanOf(words[it].value, bars[it].center.x).meets(mostSpan) }
        (numbered + most)
            .distinct()
            .filter { days[it].value > 0 }
            .forEach {
                drawOver(bars, words[it].value, bars[it].center.x, over)
            }
    }
}

/** Where each day's bar stands, under room for a number [over] the tallest. */
private fun DrawScope.bars(days: List<DayBar>, slot: Float, over: Float, bottom: Float): List<Rect> {
    val most = days.maxOf { it.value }
    val width = (slot * BAR_SHARE).coerceAtMost(MAX_BAR_WIDTH.toPx())
    return days.mapIndexed { index, day ->
        val center = fromStart((index + HALF) * slot)
        val height = if (most > 0) (day.value / most).toFloat() * (bottom - over).coerceAtLeast(0f) else 0f
        Rect(center - width / 2, bottom - height, center + width / 2, bottom)
    }
}

/** Where [text] stands from side to side when it is drawn about [center]. */
private fun DrawScope.spanOf(text: TextLayoutResult, center: Float): ClosedFloatingPointRange<Float> =
    leftOf(text, center).let { it..it + text.size.width }

private fun ClosedFloatingPointRange<Float>.meets(other: ClosedFloatingPointRange<Float>): Boolean =
    start < other.endInclusive && other.start < endInclusive

/** A number over its bar, and clear of any taller one beside it that it reaches over. */
private fun DrawScope.drawOver(bars: List<Rect>, text: TextLayoutResult, center: Float, over: Float) {
    val left = leftOf(text, center)
    val under = bars.filter { it.left < left + text.size.width && it.right > left }
    drawText(text, topLeft = Offset(left, under.minOf { it.top } - over))
}

private class DayWords(val label: TextLayoutResult, val value: TextLayoutResult) {
    val width = maxOf(label.size.width, value.size.width)
}

private fun DayBar.words(measurer: TextMeasurer, quiet: TextStyle, loud: TextStyle) =
    DayWords(measurer.measure(label, quiet, maxLines = 1), measurer.measure(valueText, loud, maxLines = 1))

/** How many days share one label when the widest needs [width] and each day has [slot]. */
internal fun labelStep(width: Float, slot: Float): Int =
    if (slot <= 0f) 1 else ceil(width / slot).toInt().coerceAtLeast(1)

/** A distance from the start edge as an x: from the right in a right-to-left layout. */
private fun DrawScope.fromStart(distance: Float): Float =
    if (layoutDirection == LayoutDirection.Rtl) size.width - distance else distance

private fun DrawScope.drawCentered(text: TextLayoutResult, center: Float, top: Float) {
    drawText(text, topLeft = Offset(leftOf(text, center), top))
}

/** Centred on [center], and kept inside the chart. */
private fun DrawScope.leftOf(text: TextLayoutResult, center: Float): Float =
    (center - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))

private const val HALF = 0.5f
private const val BAR_SHARE = 0.6f
private val MAX_BAR_WIDTH = 28.dp
private val CORNER = 2.dp
private val FLOOR = 1.dp
private val LABEL_GAP = 4.dp
private val LABEL_ROOM = 6.dp
