package com.fernandocorreia.khepri.feature.widgets.ui.content

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.clock
import com.fernandocorreia.khepri.core.ui.language
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.ui.R as WidgetR
import java.time.Duration
import java.time.format.TextStyle

/** Today's session once it is done, otherwise the next one, or a quiet note when there is no plan. */
@Composable
internal fun SessionLabel(glance: Glance, words: Context, room: Dp, hasEyebrow: Boolean = true) {
    val session = glance.session
    Column {
        if (hasEyebrow) {
            Eyebrow(session.eyebrow(words), room)
            Spacer(GlanceModifier.height(2.dp))
        }
        val headline =
            if (glance.isSessionKnown) session.headline(words) else words.getString(R.string.training_did_not_load)
        val isDone = session is GlanceSession.Done
        Row(
            GlanceModifier.semantics {
                contentDescription = if (isDone) words.getString(R.string.done_today_x_2, headline) else headline
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isDone) {
                Symbol(R.drawable.ic_check, WidgetColors.done)
                Spacer(GlanceModifier.width(4.dp))
            }
            Line(
                headline,
                16.sp,
                weight = FontWeight.Medium,
                lines = if (isLargeText) 1 else 2,
                room = if (isDone) room - ICON_AND_GAP else room,
            )
        }
    }
}

internal fun GlanceSession?.eyebrow(words: Context): String =
    when (this) {
        null -> words.getString(R.string.training_2)
        is GlanceSession.Done -> words.getString(R.string.today_done)
        is GlanceSession.Planned -> {
            val name = weekday?.getDisplayName(TextStyle.FULL_STANDALONE, words.language)
            val day = if (isToday) words.getString(R.string.today_2) else name?.uppercase(words.language)
            listOfNotNull(day, time?.let(words::clock)).joinToString(" · ").ifEmpty {
                words.getString(R.string.training_2)
            }
        }
    }

/** "Upper A · 52m" once it is done; under a minute, or when nobody can say, the name alone. */
internal fun GlanceSession?.headline(words: Context): String =
    when (this) {
        null -> words.getString(R.string.no_plan_yet)
        is GlanceSession.Planned -> focus
        is GlanceSession.Done ->
            listOfNotNull(focus, length?.takeIf { it >= Duration.ofMinutes(1) }?.let { words.length(it) })
                .joinToString(" · ")
    }

private fun Context.length(length: Duration): String {
    val hours = length.toHours().toInt()
    val minutes = length.minusHours(length.toHours()).toMinutes().toInt()
    return when {
        hours == 0 -> getString(R.string.x_m, minutes)
        minutes == 0 -> getString(R.string.x_h_3, hours)
        else -> getString(R.string.x_h_x_m, hours, minutes)
    }
}

@Composable
internal fun StreakLine(day: DayNumbers, words: Context, room: Dp) {
    val spoken = if (day.isCheckedIn) R.string.check_in_streak_x_days_done_today else R.string.check_in_streak_x_days
    Row(
        GlanceModifier.semantics { contentDescription = words.getString(spoken, day.streak) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (day.isCheckedIn) Symbol(WidgetR.drawable.ic_widget_checked_in, WidgetColors.done)
        else Symbol(WidgetR.drawable.ic_widget_not_checked_in, WidgetColors.quiet)
        Spacer(GlanceModifier.width(6.dp))
        Line(
            if (day.streak == 1) words.getString(R.string.text_1_day) else words.getString(R.string.x_days, day.streak),
            14.sp,
            room = room - ICON_AND_GAP,
        )
    }
}

private val ICON_AND_GAP = 26.dp
