package com.fernandocorreia.khepri.core.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * A bar a day, oldest first, with a piece each for training, food and a check-in (iOS `RecapBars`): which of them the
 * day had, not how much. A day with none keeps a thin track. Without labels there is no row for them. Accessibility
 * services read [description] and nothing else.
 */
@Composable
public fun AreaBars(
    days: List<AreaBar>,
    description: String,
    height: Dp,
    modifier: Modifier = Modifier,
    colors: AreaColors = AreaColors.app(),
    labelStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
    Column(
        modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            days.forEachIndexed { index, day -> drawDay(day, index, days.size, colors) }
        }
        if (days.any { it.label != null }) {
            Row(Modifier.fillMaxWidth()) {
                days.forEach {
                    Text(
                        it.label.orEmpty(),
                        Modifier.weight(1f),
                        colors.label,
                        style = labelStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDay(day: AreaBar, index: Int, count: Int, colors: AreaColors) {
    val slot = size.width / count
    val width = (slot * BAR_SHARE).coerceAtMost(MAX_WIDTH.toPx())
    val fromStart = (index + HALF) * slot
    val left = (if (layoutDirection == LayoutDirection.Rtl) size.width - fromStart else fromStart) - width / 2
    val unit = size.height / AREAS
    val gap = GAP.toPx()
    val pieces =
        listOfNotNull(
            colors.training.takeIf { day.training },
            colors.food.takeIf { day.food },
            colors.checkIn.takeIf { day.checkIn },
        )
    pieces.forEachIndexed { place, color ->
        drawPiece(color, Offset(left, size.height - (place + 1) * unit + gap), Size(width, unit - gap))
    }
    if (pieces.isEmpty()) {
        val track = maxOf(unit * TRACK, MIN_TRACK.toPx())
        drawPiece(colors.track, Offset(left, size.height - track), Size(width, track))
    }
}

private fun DrawScope.drawPiece(color: Color, topLeft: Offset, size: Size) {
    val corner = minOf(CORNER.toPx(), minOf(size.width, size.height) * CORNER_SHARE)
    drawRoundRect(color, topLeft, size, CornerRadius(corner))
}

/** The three colours of [AreaBars] by name. The bars say in words what they show, so TalkBack skips it. */
@Composable
public fun AreaLegend(
    training: String,
    food: String,
    checkIn: String,
    modifier: Modifier = Modifier,
    colors: AreaColors = AreaColors.app(),
    style: TextStyle = MaterialTheme.typography.bodySmall,
) {
    FlowRow(
        modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(training to colors.training, food to colors.food, checkIn to colors.checkIn).forEach { (name, color) ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(name, color = colors.label, style = style)
            }
        }
    }
}

private const val AREAS = 3
private const val HALF = 0.5f
private const val BAR_SHARE = 0.72f
private const val TRACK = 0.08f
private const val CORNER_SHARE = 0.25f
private val MIN_TRACK = 2.dp
private val MAX_WIDTH = 40.dp
private val GAP = 1.5.dp
private val CORNER = 3.dp
