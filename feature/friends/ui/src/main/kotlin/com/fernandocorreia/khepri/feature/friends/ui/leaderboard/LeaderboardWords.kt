package com.fernandocorreia.khepri.feature.friends.ui.leaderboard

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Level

/** Short enough for four side by side on a phone. */
internal val Board.segment: Int
    @StringRes
    get() =
        when (this) {
            Board.XpWeek -> R.string.week
            Board.XpAll -> R.string.all_time
            Board.Streak -> R.string.streak
            Board.Workouts -> R.string.workouts
        }

internal val Board.label: Int
    @StringRes
    get() =
        when (this) {
            Board.XpWeek -> R.string.xp_this_week
            Board.XpAll -> R.string.xp_all_time
            Board.Streak -> R.string.streak
            Board.Workouts -> R.string.workouts_this_week
        }

/** What the button that puts you on the board says. */
internal val Board.joinLabel: Int
    @StringRes
    get() =
        when (this) {
            Board.XpWeek,
            Board.XpAll -> R.string.share_your_xp_and_level
            Board.Streak -> R.string.share_check_in_streaks
            Board.Workouts -> R.string.share_workouts_you_finish
        }

/** "210 XP", "12 days", "3 workouts". */
@Composable
@ReadOnlyComposable
internal fun Board.valueText(value: Int): String =
    when (this) {
        Board.XpWeek,
        Board.XpAll -> groupedText(R.string.x_xp, value)
        Board.Streak -> if (value == 1) stringResource(R.string.text_1_day) else groupedText(R.string.x_days, value)
        Board.Workouts ->
            if (value == 1) stringResource(R.string.text_1_workout) else groupedText(R.string.x_workouts, value)
    }

/** "340 XP · 460 to the next level", or "6,200 XP · the top level". */
@Composable
@ReadOnlyComposable
internal fun levelCaption(total: Int, level: Level): String =
    level.missing(total)?.let { groupedText(R.string.x_xp_x_to_the_next_level, total, it) }
        ?: groupedText(R.string.x_xp_the_top_level, total)

/** What each kind pays for, rules included. One this build does not know reads as its own name. */
@Composable
@ReadOnlyComposable
internal fun kindLabel(kind: String): String = KINDS[kind]?.let { stringResource(it) } ?: sentence(kind)

/** "form_check" is "Form check". */
internal fun sentence(kind: String): String = kind.replace('_', ' ').replaceFirstChar { it.uppercase() }

private val KINDS =
    mapOf(
        "workout" to R.string.workouts_of_10_min_or_more_up_to_2_a_day,
        "habit_kept" to R.string.habits_kept_on_their_days,
        "streak_day" to R.string.check_in_streak_days_from_day_3,
        "streak_mark" to R.string.check_in_streaks_reaching_7_30_100_or,
        "week_reviewed" to R.string.weekly_reviews_done,
        "challenge_met" to R.string.crew_challenges_met,
        "milestone" to R.string.milestones_reached,
        "goal" to R.string.goals_achieved,
    )
