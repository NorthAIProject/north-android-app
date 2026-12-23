package com.fernandocorreia.khepri.feature.checkins.domain.model

/**
 * iOS `CheckInStreak`: the run of days with a check-in, the best run, the rest days held and used in the current one,
 * and this [week], Monday to Sunday. [perfectWeek] is every day of it so far checked in; a rest day breaks that, not
 * the run.
 */
data class CheckInStreak(
    val days: Int,
    val best: Int = 0,
    val restsHeld: Int = 0,
    val restsUsed: Int = 0,
    val week: List<CheckInDayState> = emptyList(),
    val perfectWeek: Boolean = false,
) {
    /** iOS draws the streak section only when its headline has words: never before the first check-in. */
    val hasHeadline: Boolean
        get() = days > 0 || best > 0

    companion object {
        val None = CheckInStreak(days = 0)
    }
}

/** How a day of the week stands. A past day without a check-in is [None], never missed. */
enum class CheckInDayState {
    Checked,
    Rest,
    None,
    Today,
    Upcoming;

    companion object {
        /** The server's open label; one this build does not know is [None]. */
        fun of(state: String): CheckInDayState = entries.firstOrNull { it.name.lowercase() == state } ?: None
    }
}

/**
 * What `GET /check-ins` answers: today's check-in, null before one is filed, the [earlier] days it lists, newest first,
 * and the streak.
 */
data class CheckIns(
    val today: SavedCheckIn?,
    val earlier: List<SavedCheckIn> = emptyList(),
    val streak: CheckInStreak = CheckInStreak.None,
)
