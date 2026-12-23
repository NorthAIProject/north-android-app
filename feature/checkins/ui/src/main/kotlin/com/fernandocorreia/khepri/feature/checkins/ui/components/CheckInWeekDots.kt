package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInDayState

/**
 * iOS `CheckInWeekDots`: Monday to Sunday, a dot a day. A rest day is a ring; a [perfect] week so far turns the checked
 * days ember. A past day without a check-in looks like any empty day, never missed. TalkBack hears one line.
 */
@Composable
internal fun CheckInWeekDots(week: List<CheckInDayState>, perfect: Boolean, modifier: Modifier = Modifier) {
    val checked = week.count { it == CheckInDayState.Checked }
    val count = stringResource(R.string.x_of_7_days_checked_in_this_week, checked)
    val praise = stringResource(R.string.perfect_week_so_far)
    val spoken = if (perfect) "$count. $praise" else count
    val colors = KhepriTheme.colors
    val lit = if (perfect) colors.ember else colors.signal
    FlowRow(
        modifier.testTag("check-in-week").clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            week.forEach { day ->
                Canvas(Modifier.size(10.dp)) { dot(day, lit, colors.signal, colors.mutedForeground) }
            }
        }
        if (perfect) {
            Text(
                praise,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.ember,
            )
        }
    }
}

private fun DrawScope.dot(day: CheckInDayState, lit: Color, rest: Color, empty: Color) {
    when (day) {
        CheckInDayState.Checked -> drawCircle(lit)
        CheckInDayState.Rest -> ring(rest, Stroke(2.dp.toPx()))
        CheckInDayState.Today -> {
            val dash = 2.dp.toPx()
            ring(empty, Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))))
        }
        CheckInDayState.Upcoming -> drawCircle(empty, alpha = UPCOMING_ALPHA)
        CheckInDayState.None -> drawCircle(empty, alpha = NONE_ALPHA)
    }
}

/** A circle's line, kept inside the dot. */
private fun DrawScope.ring(color: Color, stroke: Stroke) =
    drawCircle(color, radius = (size.minDimension - stroke.width) / 2, style = stroke)

private const val UPCOMING_ALPHA = 0.15f
private const val NONE_ALPHA = 0.3f

@Preview
@Composable
private fun CheckInWeekDotsPreview() {
    KhepriTheme { CheckInWeekDots(previewWeek, perfect = false) }
}

/** A Friday: a rest day on Tuesday, nothing on Wednesday, today still open. */
internal val previewWeek =
    listOf(
        CheckInDayState.Checked,
        CheckInDayState.Rest,
        CheckInDayState.None,
        CheckInDayState.Checked,
        CheckInDayState.Today,
        CheckInDayState.Upcoming,
        CheckInDayState.Upcoming,
    )
