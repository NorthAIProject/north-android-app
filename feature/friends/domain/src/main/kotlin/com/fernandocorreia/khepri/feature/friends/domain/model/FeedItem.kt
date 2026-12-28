package com.fernandocorreia.khepri.feature.friends.domain.model

import java.time.Instant

/** One moment somebody shared: a workout finished, a streak kept, a goal met, a recap posted. */
data class FeedItem(
    val id: String,
    val author: Person,
    /** The reader's own: kudos are for others to give. */
    val mine: Boolean,
    val title: String,
    /** What it took, in a line; may be empty. */
    val detail: String,
    val at: Instant,
    val isRecap: Boolean,
    val kudos: Int,
    val kudoed: Boolean,
    val workout: WorkoutCard?,
    /** The badges earned in this moment, or the medal of a month's challenge. */
    val awards: List<Award>,
) {
    fun withKudos(given: Boolean): FeedItem =
        when {
            given == kudoed -> this
            given -> copy(kudos = kudos + 1, kudoed = true)
            else -> copy(kudos = (kudos - 1).coerceAtLeast(0), kudoed = false)
        }
}
