package com.fernandocorreia.khepri.feature.crews.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.domain.model.Challenge
import com.fernandocorreia.khepri.feature.crews.domain.model.ChallengeKind

@Composable
internal fun people(count: Int): String =
    if (count == 1) stringResource(R.string.text_1_person) else stringResource(R.string.x_people, count)

@Composable
internal fun checkInStreak(days: Int): String =
    if (days == 1) stringResource(R.string.text_1_day_check_in_streak)
    else stringResource(R.string.x_day_check_in_streak, days)

/** What the week asks of everybody. */
@Composable
internal fun challengeText(challenge: Challenge?): String =
    when {
        challenge == null -> stringResource(R.string.no_challenge_this_week)
        challenge.target == 1 ->
            when (challenge.kind) {
                ChallengeKind.CheckIns -> stringResource(R.string.text_1_check_in_each)
                ChallengeKind.Workouts -> stringResource(R.string.text_1_workout_each)
            }
        else ->
            when (challenge.kind) {
                ChallengeKind.CheckIns -> stringResource(R.string.x_check_ins_each_monday_to_sunday, challenge.target)
                ChallengeKind.Workouts -> stringResource(R.string.x_workouts_each_monday_to_sunday, challenge.target)
            }
    }

/** Why the server refused is in a field's own message (a full crew, a name); the general one only says that it did. */
internal fun AppError.named(): AppError =
    (this as? AppError.FieldValidation)?.fields?.values?.firstOrNull(String::isNotBlank)?.let { copy(message = it) }
        ?: this
