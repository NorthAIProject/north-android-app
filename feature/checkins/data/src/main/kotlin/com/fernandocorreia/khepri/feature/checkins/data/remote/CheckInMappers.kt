package com.fernandocorreia.khepri.feature.checkins.data.remote

import com.fernandocorreia.khepri.core.api.model.CheckInDto
import com.fernandocorreia.khepri.core.api.model.CheckInListDto
import com.fernandocorreia.khepri.core.api.model.CheckInReplyDto
import com.fernandocorreia.khepri.core.api.model.CheckInRequestDto
import com.fernandocorreia.khepri.core.api.model.GoalListDto
import com.fernandocorreia.khepri.core.api.model.GoalSummaryDto
import com.fernandocorreia.khepri.core.api.model.SavedCheckInDto
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInCelebration
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInDayState
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInForm
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInMoment
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInReply
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckInStreak
import com.fernandocorreia.khepri.feature.checkins.domain.model.CheckIns
import com.fernandocorreia.khepri.feature.checkins.domain.model.GoalOption
import com.fernandocorreia.khepri.feature.checkins.domain.model.SavedCheckIn
import java.time.LocalDate

/**
 * What this app sends as `source`. The pinned server records any value it does not list as `ios`; once the backend
 * learns `android` (B4) it is stored as sent.
 */
internal const val ANDROID_SOURCE = "android"

/** The iOS body: every content field, empty text included; a null optional is left out, which clears it. */
internal fun CheckInForm.toRequest(): CheckInRequestDto =
    CheckInRequestDto(
        mood = mood,
        energy = energy,
        wins = wins,
        challenges = challenges,
        notes = notes,
        relatedGoalId = relatedGoalId,
        stress = stress,
        sleepQuality = sleepQuality,
        tags = tags,
        source = ANDROID_SOURCE,
    )

internal fun CheckInDto.toSavedCheckIn(): SavedCheckIn =
    SavedCheckIn(
        id = id,
        date = LocalDate.parse(localDate),
        mood = mood,
        energy = energy,
        stress = stress,
        sleepQuality = sleepQuality,
        wins = wins,
        challenges = challenges,
        notes = notes,
        tags = tags,
        relatedGoalId = relatedGoalId,
        relatedGoalTitle = relatedGoalTitle,
        source = source,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

/** As iOS `CheckInStreak(list)` and its Earlier: the recent days without today's. */
internal fun CheckInListDto.toCheckIns(): CheckIns =
    CheckIns(
        today = today?.toSavedCheckIn(),
        earlier = recent.filter { it.id != today?.id }.map { it.toSavedCheckIn() },
        streak =
            CheckInStreak(
                days = streak,
                best = bestStreak,
                restsHeld = restDaysHeld,
                restsUsed = restDaysUsed,
                week = week.map { CheckInDayState.of(it.state) },
                perfectWeek = perfectWeek,
            ),
    )

/** As iOS `CheckInCelebration(saved:)`: only the save that created the day's check-in celebrates. */
internal fun SavedCheckInDto.toSavedCheckIn(): SavedCheckIn =
    SavedCheckIn(
        id = id,
        date = LocalDate.parse(localDate),
        mood = mood,
        energy = energy,
        stress = stress,
        sleepQuality = sleepQuality,
        wins = wins,
        challenges = challenges,
        notes = notes,
        tags = tags,
        relatedGoalId = relatedGoalId,
        relatedGoalTitle = relatedGoalTitle,
        source = source,
        createdAt = createdAt,
        updatedAt = updatedAt,
        celebration =
            if (created) CheckInCelebration(moment?.let { CheckInMoment(it.kind, it.title, it.body) }) else null,
    )

/** As iOS `CheckInReplyNote`: a blank note is none; a kind this build does not know is a daily note. */
internal fun CheckInReplyDto.toReply(): CheckInReply? =
    text.takeIf { it.isNotBlank() }?.let { CheckInReply(it, isPattern = kind == "pattern") }

internal fun GoalListDto.toGoalOptions(): List<GoalOption> =
    goals.filter { it.status == GoalSummaryDto.Status.ACTIVE }.map { GoalOption(it.id, it.title) }
