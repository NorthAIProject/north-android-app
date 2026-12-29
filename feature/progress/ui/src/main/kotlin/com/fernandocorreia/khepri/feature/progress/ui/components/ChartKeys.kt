package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * What the marks on a chart stand for, side by side while they fit. Accessibility services skip them: a chart's
 * description names what it holds.
 */
@Composable
internal fun ChartKeys(
    keys: List<Pair<KeyMark, String>>,
    modifier: Modifier = Modifier,
    color: Color = KhepriTheme.colors.train,
) {
    val spacing = KhepriTheme.spacing
    FlowRow(
        modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { (mark, label) ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarkSample(mark, color)
                QuietText(label)
            }
        }
    }
}

@Composable
private fun MarkSample(mark: KeyMark, data: Color) {
    val quiet = KhepriTheme.colors.mutedForeground
    val ink = KhepriTheme.colors.foreground
    Canvas(Modifier.size(14.dp)) {
        when (mark) {
            KeyMark.Filled -> block(data)
            KeyMark.Band -> block(quiet.copy(alpha = BAND_ALPHA))
            KeyMark.Hollow -> outline(quiet, dashed = false)
            KeyMark.Dashed -> outline(data, dashed = true)
            KeyMark.Hatched -> hatched(data)
            KeyMark.Tick -> upright(ink, dashed = false)
            KeyMark.Rule -> upright(quiet, dashed = true)
            KeyMark.UsualLine -> level(ink)
            KeyMark.TrendLine -> level(data)
            KeyMark.Dot -> drawCircle(data, 4.dp.toPx())
            KeyMark.FaintDot -> drawCircle(data.copy(alpha = RAW_ALPHA), 2.5.dp.toPx())
        }
    }
}

private fun DrawScope.block(color: Color) {
    val inset = BLOCK_INSET.toPx()
    drawRoundRect(color, Offset(inset, inset), inner(inset), CornerRadius(2.dp.toPx()))
}

private fun DrawScope.level(color: Color) {
    val end = 1.dp.toPx()
    drawLine(color, Offset(end, center.y), Offset(size.width - end, center.y), 2.dp.toPx(), StrokeCap.Round)
}

private fun DrawScope.outline(color: Color, dashed: Boolean) {
    val stroke = 1.5.dp.toPx()
    val inset = BLOCK_INSET.toPx() + stroke / 2
    val dashes = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.dp.toPx()))
    drawRoundRect(
        color,
        Offset(inset, inset),
        inner(inset),
        CornerRadius(2.dp.toPx()),
        style = Stroke(stroke, pathEffect = dashes.takeIf { dashed }),
    )
}

private fun DrawScope.hatched(color: Color) {
    val inset = BLOCK_INSET.toPx()
    clipRect(inset, inset, size.width - inset, size.height - inset) {
        var x = -size.height
        while (x < size.width) {
            drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), 1.5.dp.toPx())
            x += 4.dp.toPx()
        }
    }
    drawRect(color, Offset(inset, inset), inner(inset), style = Stroke(1.dp.toPx()))
}

private fun DrawScope.upright(color: Color, dashed: Boolean) {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    drawLine(
        color,
        Offset(center.x, 0f),
        Offset(center.x, size.height),
        if (dashed) 1.5.dp.toPx() else 2.dp.toPx(),
        pathEffect = dashes.takeIf { dashed },
    )
}

private fun DrawScope.inner(inset: Float) = Size(size.width - 2 * inset, size.height - 2 * inset)

private const val BAND_ALPHA = 0.3f
private const val RAW_ALPHA = 0.35f
private val BLOCK_INSET = 2.dp
