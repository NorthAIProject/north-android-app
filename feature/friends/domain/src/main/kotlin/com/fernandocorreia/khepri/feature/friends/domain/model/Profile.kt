package com.fernandocorreia.khepri.feature.friends.domain.model

/** Anybody's profile, your own too. What they do not share with you is null or `Hidden`. */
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
    val awards: SharedAwards,
    val challenge: MonthlyChallenge?,
) {
    /** Your own leads on even with none yet: that screen lists what is still to earn. */
    val awardsLink: AwardsLink?
        get() =
            when {
                awards == SharedAwards.Hidden -> null
                isSelf -> AwardsLink.Mine
                awards is SharedAwards.Held -> AwardsLink.Theirs
                else -> null
            }
}

/** Kept private and none yet read differently. */
sealed interface SharedWorkouts {
    data object Hidden : SharedWorkouts

    data object None : SharedWorkouts

    data class Recent(val cards: List<WorkoutCard>) : SharedWorkouts
}
