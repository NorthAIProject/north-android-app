package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * Planned against done, a column a week, oldest first: a block for each session, filled when done and hollow when not.
 * The last week is the running one, whose open sessions are dashed, still to come, instead of hollow. A week with
 * nothing planned and nothing done keeps only a dashed floor, so it reads as empty and never as missed. Fill, outline
 * and dash carry the meaning; colour never does alone. [rules] are dashed vertical rules at positions counted in weeks
 * from the first week's start edge (2.5 is the middle of the third week). At most four weeks keep their label (two from
 * font scale 1.5), counted back from the running week, which always keeps its own; a label with no room is left out.
 * Fewer than six weeks keep the width of six, against the end. No weeks draws nothing. Accessibility services read
 * [description] and nothing else.
 */
@Composable
public fun WeekColumns(
    weeks: List<WeekColumn>,
    description: String,
    modifier: Modifier = Modifier,
    rules: List<Float> = emptyList(),
    color: Color = KhepriTheme.colors.signal,
) {
    if (weeks.isEmpty()) {
        Box(modifier)
        return
    }
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.copy(color = KhepriTheme.colors.mutedForeground)
    val shown = if (isLargeText()) LARGE_TEXT_WEEK_LABELS else WEEK_LABELS
    val labels =
        remember(weeks, shown, style, measurer) {
            labelledWeeks(weeks.size, shown)
                .filter { weeks[it].label.isNotBlank() }
                .associateWith { measurer.measure(weeks[it].label, style, maxLines = 1) }
        }
    val ink = WeekInk(done = color, open = KhepriTheme.colors.mutedForeground)
    Canvas(modifier.clearAndSetSemantics { contentDescription = description }) {
        val labelHeight = labels.values.maxOfOrNull { it.size.height } ?: 0
        val plot = Size(size.width, (size.height - labelHeight - LABEL_GAP.toPx()).coerceAtLeast(0f))
        val slots = maxOf(weeks.size, MIN_WEEK_SLOTS)
        val slot = size.width / slots
        val lead = slots - weeks.size
        val rows = weeks.maxOf { maxOf(it.planned, it.done) }.coerceAtLeast(1)
        weeks.forEachIndexed { index, week ->
            drawWeek(
                week,
                running = index == weeks.lastIndex,
                center = slotCenter(lead + index, slot),
                slot,
                plot,
                rows,
                ink,
            )
        }
        rules
            .filter { it in 0f..weeks.size.toFloat() }
            .forEach { drawRule(fromStart((lead + it) * slot), plot.height, ink.open) }
        drawLabels(labels.mapKeys { lead + it.key }, slot, top = size.height - labelHeight)
    }
}

private data class WeekInk(val done: Color, val open: Color)

/** A distance from the start edge as an x: from the right in a right-to-left layout. */
private fun DrawScope.fromStart(distance: Float): Float =
    if (layoutDirection == LayoutDirection.Rtl) size.width - distance else distance

private fun DrawScope.slotCenter(index: Int, slot: Float): Float = fromStart((index + HALF) * slot)

private fun DrawScope.drawWeek(
    week: WeekColumn,
    running: Boolean,
    center: Float,
    slot: Float,
    plot: Size,
    rows: Int,
    ink: WeekInk,
) {
    val width = (slot - minOf(COLUMN_GAP.toPx(), slot * GAP_SHARE)).coerceAtMost(MAX_BLOCK_WIDTH.toPx())
    val left = center - width / 2
    val gap = BLOCK_GAP.toPx()
    val height = ((plot.height - gap * (rows - 1)) / rows).coerceIn(0f, MAX_BLOCK_HEIGHT.toPx())
    val stroke = OUTLINE.toPx()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH_GAP.toPx()))
    if (week.planned <= 0 && week.done <= 0) {
        val y = plot.height - stroke / 2
        drawLine(ink.open, Offset(left, y), Offset(left + width, y), stroke, pathEffect = dashes)
        return
    }
    val corner = CornerRadius(BLOCK_CORNER.toPx())
    repeat(maxOf(week.planned, week.done)) { row ->
        val top = plot.height - (row + 1) * height - row * gap
        if (row < week.done) {
            drawRoundRect(ink.done, Offset(left, top), Size(width, height), corner)
        } else {
            drawRoundRect(
                color = if (running) ink.done else ink.open,
                topLeft = Offset(left + stroke / 2, top + stroke / 2),
                size = Size((width - stroke).coerceAtLeast(0f), (height - stroke).coerceAtLeast(0f)),
                cornerRadius = corner,
                style = Stroke(stroke, pathEffect = dashes.takeIf { running }),
            )
        }
    }
}

private fun DrawScope.drawRule(x: Float, height: Float, color: Color) {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(RULE_DASH.toPx(), RULE_DASH_GAP.toPx()))
    drawLine(color, Offset(x, 0f), Offset(x, height), RULE_WIDTH.toPx(), pathEffect = dashes)
}

/**
 * Each label centred under its week and kept inside the chart, newest first; one that would touch another is left out.
 */
private fun DrawScope.drawLabels(labels: Map<Int, TextLayoutResult>, slot: Float, top: Float) {
    val taken = mutableListOf<ClosedFloatingPointRange<Float>>()
    val room = LABEL_ROOM.toPx()
    labels.entries
        .sortedByDescending { it.key }
        .forEach { (index, text) ->
            val width = text.size.width.toFloat()
            val left = (slotCenter(index, slot) - width / 2).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
            val span = (left - room)..(left + width + room)
            if (taken.none { it.start < span.endInclusive && span.start < it.endInclusive }) {
                taken += span
                drawText(text, topLeft = Offset(left, top))
            }
        }
}

private const val HALF = 0.5f
private const val GAP_SHARE = 0.25f
private val COLUMN_GAP = 6.dp
private val BLOCK_GAP = 3.dp
private val BLOCK_CORNER = 2.dp
private val MAX_BLOCK_WIDTH = 28.dp
private val MAX_BLOCK_HEIGHT = 28.dp
private val OUTLINE = 1.5.dp
private val DASH = 3.dp
private val DASH_GAP = 2.dp
private val RULE_WIDTH = 1.5.dp
private val RULE_DASH = 4.dp
private val RULE_DASH_GAP = 3.dp
private val LABEL_GAP = 6.dp
private val LABEL_ROOM = 4.dp
