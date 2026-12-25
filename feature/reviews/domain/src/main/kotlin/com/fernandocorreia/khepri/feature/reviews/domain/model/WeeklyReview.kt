package com.fernandocorreia.khepri.feature.reviews.domain.model

/** How hard the planned week trains against the plan as written. */
enum class WeekVolume {
    Hold,
    Build,
    Deload,
}

/** What a week is for, as chosen in its review. */
data class WeekFocus(val priorities: List<String>, val volume: WeekVolume)

data class RankedGoal(val id: String, val title: String)

/**
 * The week that happened and what is known of the one being planned. [report] is null while it is being written, and
 * [last] what was chosen for the week that happened. [current] is set once the planned week has a focus. [goals] are
 * the active ones, in their order. [lighterWeekReason] is the forecast's, shown and never chosen for the person.
 */
data class WeeklyReview(
    val report: String?,
    val last: WeekFocus?,
    val current: WeekFocus?,
    val goals: List<RankedGoal>,
    val lighterWeekReason: String?,
)

/** What the person is choosing in the review (iOS `WeeklyDraft`). [priorities] has [MAX_PRIORITIES] places. */
data class WeekDraft(val priorities: List<String>, val goalOrder: List<String>, val volume: WeekVolume) {
    /** The priorities that say something. */
    val submitted: List<String>
        get() = priorities.map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * This draft over [goals] read again: the order chosen stays, a goal no longer active leaves it and a new one goes
     * last. The server refuses an order that names a goal it does not hold active.
     */
    fun over(goals: List<RankedGoal>): WeekDraft {
        val active = goals.map { it.id }
        val kept = goalOrder.filter { it in active }
        return copy(goalOrder = kept + (active - kept.toSet()))
    }

    companion object {
        const val MAX_PRIORITIES = 3

        /** What the server takes for one, in characters. */
        const val MAX_LENGTH = 120

        /** Starts from a focus the planned week already has, and the goals in their order. */
        fun of(review: WeeklyReview): WeekDraft {
            val chosen = review.current?.priorities.orEmpty()
            return WeekDraft(
                priorities = List(MAX_PRIORITIES) { chosen.getOrElse(it) { "" } },
                goalOrder = review.goals.map { it.id },
                volume = review.current?.volume ?: WeekVolume.Hold,
            )
        }
    }
}
