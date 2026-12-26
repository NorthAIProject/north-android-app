package com.fernandocorreia.khepri.feature.friends.domain.model

/** Anybody's profile, your own too. What they do not share with you is null or [SharedWorkouts.Hidden]. */
data class Profile(
    val id: String,
    val name: String,
    val handle: String,
    val followers: Int,
    val following: Int,
    val isSelf: Boolean,
    val isFollowing: Boolean,
    val level: Level?,
    val workoutCount: Int?,
    val workouts: SharedWorkouts,
)

/** Kept private and none yet read differently. */
sealed interface SharedWorkouts {
    data object Hidden : SharedWorkouts

    data object None : SharedWorkouts

    data class Recent(val cards: List<WorkoutCard>) : SharedWorkouts
}
