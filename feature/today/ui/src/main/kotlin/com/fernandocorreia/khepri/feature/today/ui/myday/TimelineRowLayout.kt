package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The timeline's times: small, with figures of one width so they line up. */
@Composable
internal fun timelineTimeStyle(): TextStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")

/**
 * One timeline row: the [time] in a column [timeWidth] wide beside the band gutter and [content], or, when [stacked]
 * (large text, where a side column would squeeze the titles), the time above the content with the gutter beside both.
 */
@Composable
internal fun TimelineRowLayout(
    time: String,
    timeColor: Color,
    timeWidth: Dp,
    stacked: Boolean,
    bands: List<Band>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val style = timelineTimeStyle()
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!stacked) {
            Text(
                time,
                style = style,
                color = timeColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(timeWidth),
            )
        }
        BandGutter(bands, Modifier.fillMaxHeight())
        Column(Modifier.weight(1f).padding(top = if (stacked) 4.dp else 0.dp)) {
            if (stacked) Text(time, style = style, color = timeColor, maxLines = 1)
            content()
        }
    }
}

/** The bands running at a row's time: a dashed stripe each, so a fast or the night reads as one line down the rows. */
@Composable
private fun BandGutter(bands: List<Band>, modifier: Modifier = Modifier) {
    val colors = bands.map { bandColor(it.kind) }
    Row(modifier.width(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        colors.forEach { color ->
            Canvas(Modifier.width(2.dp).fillMaxHeight()) {
                drawLine(
                    color,
                    Offset(size.width / 2, 0f),
                    Offset(size.width / 2, size.height),
                    strokeWidth = size.width,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            }
        }
    }
}
