package com.fernandocorreia.khepri.feature.friends.data.remote

import com.fernandocorreia.khepri.core.api.model.LeaderboardDto
import com.fernandocorreia.khepri.core.api.model.LeaderboardEntryDto
import com.fernandocorreia.khepri.core.api.model.LevelViewDto
import com.fernandocorreia.khepri.core.api.model.ProfileViewDto
import com.fernandocorreia.khepri.core.api.model.ProfileWorkoutsDto
import com.fernandocorreia.khepri.core.api.model.WorkoutCardDto
import com.fernandocorreia.khepri.core.api.model.WorkoutExerciseDto
import com.fernandocorreia.khepri.core.api.model.XPSummaryDto
import com.fernandocorreia.khepri.feature.friends.domain.model.BoardEntry
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.Level
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedWorkouts
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.domain.model.XpEarned
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary

internal fun WorkoutCardDto.toCard() =
    WorkoutCard(
        id = sessionId,
        name = name,
        endedAt = endedAt,
        seconds = durationSeconds,
        sets = sets,
        volumeKg = volumeKg,
        meters = distanceM,
        records = prs,
        exercises = exercises.map { it.toExercise() },
    )

private fun WorkoutExerciseDto.toExercise() = CardExercise(name, sets, volumeKg, best?.ifEmpty { null }, isRecord = pr)

internal fun ProfileWorkoutsDto.toPage() = WorkoutPage(items.map { it.toCard() }, before, shared)

private fun LevelViewDto.toLevel() = Level(number, title, floor, next)

internal fun XPSummaryDto.toSummary() =
    XpSummary(total, level.toLevel(), weekTotal, earned.map { XpEarned(it.kind, it.count, it.points) })

internal fun LeaderboardDto.toLeaderboard() = Leaderboard(propertyEntries.map { it.toEntry() }, sharing)

private fun LeaderboardEntryDto.toEntry() =
    BoardEntry(rank, person(userId, displayName, handle), me, value, level?.title)

/** No `shares` at all means nothing is shared. */
internal fun ProfileViewDto.toProfile() =
    Profile(
        id = id,
        name = displayName,
        handle = handle,
        followers = followers,
        following = following,
        isSelf = relationship.self,
        isFollowing = relationship.following.isNotEmpty(),
        level = level?.toLevel(),
        workoutCount = workouts,
        workouts =
            when {
                shares?.training != true -> SharedWorkouts.Hidden
                recentWorkouts.isNullOrEmpty() -> SharedWorkouts.None
                else -> SharedWorkouts.Recent(recentWorkouts.orEmpty().map { it.toCard() })
            },
        awards = sharedAwards(),
        challenge = sharedChallenge(),
    )
