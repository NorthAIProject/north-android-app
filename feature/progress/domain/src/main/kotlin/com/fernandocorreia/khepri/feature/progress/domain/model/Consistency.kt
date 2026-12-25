package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/** How steadily somebody shows up: twelve weeks of days from a Monday, ending today. */
data class Consistency(
    val days: List<ActiveDay>,
    val currentStreak: Int,
    val longestStreak: Int,
    val longestGap: Int,
    /** Active days in the best week. */
    val bestWeek: Int,
    val thisWeek: Int,
    /** Null until there is a usual. */
    val usualPerWeek: Double?,
    val checkInStreak: Int,
) {
    /** Seven days a week, the first week first; the running week holds the days so far. */
    val weeks: List<List<ActiveDay>>
        get() = days.chunked(DAYS_PER_WEEK)

    val activeDays: Int
        get() = days.count { it.trained || it.checkedIn }

    private companion object {
        const val DAYS_PER_WEEK = 7
    }
}

data class ActiveDay(val date: LocalDate, val trained: Boolean, val checkedIn: Boolean)
