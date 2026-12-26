package com.fernandocorreia.khepri.feature.friends.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.friends.domain.model.Board
import com.fernandocorreia.khepri.feature.friends.domain.model.Leaderboard
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutPage
import com.fernandocorreia.khepri.feature.friends.domain.model.XpSummary
import com.fernandocorreia.khepri.feature.friends.domain.repository.LeaderboardRepository
import com.fernandocorreia.khepri.feature.friends.domain.repository.ProfileRepository
import java.time.Instant
import javax.inject.Inject

class LoadXp @Inject constructor(private val repository: LeaderboardRepository) {
    suspend operator fun invoke(): Outcome<XpSummary> = repository.summary()
}

class LoadBoard @Inject constructor(private val repository: LeaderboardRepository) {
    suspend operator fun invoke(board: Board): Outcome<Leaderboard> = repository.board(board)
}

class LoadProfile @Inject constructor(private val repository: ProfileRepository) {
    suspend operator fun invoke(handle: String): Outcome<Profile> = repository.profile(handle)
}

class LoadProfileWorkouts @Inject constructor(private val repository: ProfileRepository) {
    suspend operator fun invoke(handle: String, before: Instant? = null): Outcome<WorkoutPage> =
        repository.workouts(handle, before)
}

class LoadProfileWorkout @Inject constructor(private val repository: ProfileRepository) {
    /** What a list has already shown of it. */
    fun seen(id: String): WorkoutCard? = repository.seen(id)

    suspend operator fun invoke(handle: String, id: String): Outcome<WorkoutCard> = repository.workout(handle, id)
}
