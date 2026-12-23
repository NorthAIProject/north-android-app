package com.fernandocorreia.khepri.feature.checkins.ui.components

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInMoment
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.ui.R as CheckInsR

/**
 * iOS's streak section over today's check-in: the moment a new check-in earned, when there is one, then the flame (lit
 * while a run is on), the headline, the rest days in hand and the week's dots. Draw it only when
 * [CheckInStreak.hasHeadline].
 */
@Composable
fun CheckInStreakSection(streak: CheckInStreak, moment: CheckInMoment?, modifier: Modifier = Modifier) {
    SurfaceCard(modifier.testTag("check-in-streak"), contentPadding = KhepriTheme.spacing.lg) {
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            moment?.let {
                CheckInCelebration(it)
                HorizontalDivider(thickness = 0.5.dp, color = KhepriTheme.colors.border)
            }
            StreakLine(streak)
        }
    }
}

@Composable
private fun StreakLine(streak: CheckInStreak) {
    val resources = LocalResources.current
    val headline = MaterialTheme.typography.headlineSmall
    val iconSize = with(LocalDensity.current) { headline.fontSize.toDp() }
    val iconTop = with(LocalDensity.current) { ((headline.lineHeight.value - headline.fontSize.value) / 2).sp.toDp() }
    Row(
        Modifier.padding(vertical = KhepriTheme.spacing.xs).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painterResource(
                if (streak.days > 0) CheckInsR.drawable.ic_moment_streak else CheckInsR.drawable.ic_flame_outline
            ),
            contentDescription = null,
            tint = KhepriTheme.colors.ember,
            modifier = Modifier.padding(top = iconTop).size(iconSize),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                streak.headline(resources),
                style = headline,
                fontWeight = FontWeight.Light,
                modifier = Modifier.testTag("check-in-streak-headline"),
            )
            streak.restsLabel(resources)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
            }
            if (streak.week.size == DAYS_IN_WEEK) CheckInWeekDots(streak.week, streak.perfectWeek)
        }
    }
}

/**
 * iOS `CheckInStreak.headline`: rest days said plainly; with no run, the best one rather than the gap; empty before the
 * first check-in.
 */
internal fun CheckInStreak.headline(resources: Resources): String {
    if (days == 0) return if (best > 0) resources.getString(R.string.new_run_starts_today_best_x, best) else ""
    val run =
        if (days == 1) resources.getString(R.string.text_1_day_in_a_row)
        else resources.getString(R.string.x_days_in_a_row, days)
    return when (restsUsed) {
        0 -> run
        1 -> run + " · " + resources.getString(R.string.text_1_rest_day)
        else -> run + " · " + resources.getString(R.string.x_rest_days, restsUsed)
    }
}

/** iOS `CheckInStreak.restsLabel`: rest days in hand, or null with none. */
internal fun CheckInStreak.restsLabel(resources: Resources): String? =
    when (restsHeld) {
        0 -> null
        1 -> resources.getString(R.string.text_1_rest_day_in_hand)
        else -> resources.getString(R.string.x_rest_days_in_hand, restsHeld)
    }

private const val DAYS_IN_WEEK = 7

@Preview
@Composable
private fun CheckInStreakSectionPreview() {
    KhepriTheme {
        CheckInStreakSection(
            CheckInStreak(days = 7, best = 7, restsHeld = 1, restsUsed = 1),
            CheckInMoment("streak", "A full week", "Seven days in a row."),
        )
    }
}
