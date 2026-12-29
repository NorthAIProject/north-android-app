package com.fernandocorreia.khepri.feature.today.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay

/**
 * iOS `LighterDayCard`: on a low morning with a session still to do, today's sets cut to about 60% or the plan as it
 * is. Once lighter it says so, with Undo; on any other day it draws nothing.
 */
@Composable
internal fun LighterDayCard(
    day: LighterDay,
    sending: Boolean,
    error: AppError?,
    onChoose: (lighter: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!day.offered && !day.lighter) return
    SurfaceCard(modifier.testTag("lighter-day-card"), contentPadding = 16.dp) {
        if (day.offered) Offer(day, sending, error, onChoose) else Taken(day, sending, error) { onChoose(false) }
    }
}

@Composable
private fun Offer(day: LighterDay, sending: Boolean, error: AppError?, onChoose: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Eyebrow(stringResource(R.string.lighter_day))
        Text(
            day.session?.let { stringResource(R.string.your_body_hasnt_caught_up_this_morning_2, it) }
                ?: stringResource(R.string.your_body_hasnt_caught_up_this_morning),
            style = MaterialTheme.typography.bodyMedium,
        )
        day.reason?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
        }
        error?.let { ErrorLine(it, "lighter-error") }
        CardAnswers(
            listOf(
                CardAnswer(stringResource(R.string.take_it_lighter), "lighter-take") { onChoose(true) },
                CardAnswer(stringResource(R.string.keep_the_plan), "lighter-keep") { onChoose(false) },
            ),
            enabled = !sending,
        )
    }
}

/** Undo is keeping the plan: the same answer as declining. */
@Composable
private fun Taken(day: LighterDay, sending: Boolean, error: AppError?, onUndo: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val text =
            stringResource(
                if (day.byCoach) R.string.your_coach_made_today_lighter_your
                else R.string.lighter_day_todays_sets_are_cut_to_about
            )
        val undo = CardAnswer(stringResource(R.string.undo), "lighter-undo", onUndo)
        if (isLargeText()) {
            TakenText(text)
            QuietAnswer(undo, enabled = !sending)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TakenText(text, Modifier.weight(1f))
                QuietAnswer(undo, enabled = !sending)
            }
        }
        error?.let { ErrorLine(it, "lighter-error") }
    }
}

@Composable
private fun TakenText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = KhepriTheme.colors.mutedForeground,
    )
}

@Preview
@Composable
private fun LighterDayCardPreview() {
    KhepriTheme {
        LighterDayCard(
            LighterDay(offered = true, "Lower body", "HRV is below your usual.", lighter = false, byCoach = false),
            sending = false,
            error = null,
            onChoose = {},
        )
    }
}
