package com.fernandocorreia.khepri.feature.training.domain.model

import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** The server's weekday names, in week order. They travel as they are and are only translated to be shown. */
val WEEKDAYS: List<String> = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** A week as the server schedules it: which days train, and which session each has. */
data class Week(
    /** Changed from the plan's usual week. */
    val custom: Boolean,
    val sessions: List<WeekSession>,
    val next: WeekSession? = null,
)

/** A day of any saved plan, trained on [weekday]. A week has one per date. */
data class WeekSession(
    val weekday: String,
    val date: LocalDate,
    val planId: String,
    val planName: String,
    val dayIndex: Int,
    val focus: String,
    val exerciseCount: Int,
    val completed: Boolean = false,
    val isNext: Boolean = false,
    val startTime: LocalTime? = null,
) {
    val status: DayStatus?
        get() = dayStatus(completed, isNext)

    /** Whether the day has come and is still open. */
    fun canMarkDone(clock: Clock): Boolean = !completed && !date.isAfter(LocalDate.now(clock))

    /**
     * The day as a finished strength session, which is what completes it: the server counts one for the weekday it
     * started on. A past day starts at its planned time, or noon; today's has just ended.
     */
    fun asDone(minutes: Int, clock: Clock): ActivityLog? =
        when {
            !canMarkDone(clock) -> null
            date == LocalDate.now(clock) -> justEnded(minutes, clock)
            else -> {
                val start = date.atTime(startTime ?: LocalTime.NOON).atZone(clock.zone).toInstant()
                ActivityLog(ActivityLog.STRENGTH, start, minutes)
            }
        }

    /** Just after midnight a full session would have begun yesterday, so it begins with the day. */
    private fun justEnded(minutes: Int, clock: Clock): ActivityLog {
        val now = clock.instant()
        val start = maxOf(date.atStartOfDay(clock.zone).toInstant(), now.minus(Duration.ofMinutes(minutes.toLong())))
        val trained = Duration.between(start, now).toMinutes().toInt().coerceIn(1, minutes)
        return ActivityLog(ActivityLog.STRENGTH, start, trained)
    }
}

/** One session of one saved plan. */
data class SessionChoice(val planId: String, val dayIndex: Int)

/** What a week should train: a number of [days] the server spreads out, or the [weekdays] themselves. */
data class WeekRequest(
    val planId: String?,
    val weekdays: List<String>,
    val days: Int? = null,
    /** The days given a session of their own; the others take the plan's next ones. */
    val pinned: Map<String, SessionChoice> = emptyMap(),
) {
    companion object {
        fun forCount(planId: String?, days: Int): WeekRequest = WeekRequest(planId, emptyList(), days)

        /** In week order; a pin on a day that is not trained is left out. */
        fun forWeekdays(planId: String?, weekdays: Set<String>, pinned: Map<String, SessionChoice>): WeekRequest =
            WeekRequest(planId, WEEKDAYS.filter { it in weekdays }, pinned = pinned.filterKeys { it in weekdays })
    }
}

/** The week a [WeekRequest] would make, and the saved plans built for that many days. */
data class WeekSuggestion(val week: Week, val matchingPlans: List<PlanSummary>)
