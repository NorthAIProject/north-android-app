package com.fernandocorreia.khepri.feature.checkins.domain.model

/**
 * iOS `CheckInStreak` without the week: the run of days with a check-in, the best run, and the rest days held and used
 * in the current one.
 */
data class CheckInStreak(val days: Int, val best: Int = 0, val restsHeld: Int = 0, val restsUsed: Int = 0) {
    /** iOS draws the streak section only when its headline has words: never before the first check-in. */
    val hasHeadline: Boolean
        get() = days > 0 || best > 0

    companion object {
        val None = CheckInStreak(days = 0)
    }
}

/** Today's part of `GET /check-ins`: today's check-in, null before one is filed, and the streak. */
data class TodayCheckIns(val today: SavedCheckIn?, val streak: CheckInStreak)
