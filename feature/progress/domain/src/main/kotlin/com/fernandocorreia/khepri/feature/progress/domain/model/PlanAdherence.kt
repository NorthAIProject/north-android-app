package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/**
 * `GET /training-stats/plan`: planned and finished sessions for each week, oldest first. The last week is always the
 * running one. Without a plan [hasPlan] is false and there are no weeks. The percentages are null when no week was
 * counted. Fetched live, never stored.
 */
data class PlanAdherence(
    val hasPlan: Boolean,
    val state: StatsState,
    val needs: List<StatsNeed>,
    val weeks: List<PlanWeek>,
    val sessionsPct: Int?,
    val setsPct: Int?,
    val weeksOnTarget: Int,
    val weeksCounted: Int,
    val revisions: List<PlanRevision>,
    val read: String,
) {
    /** Each week with how it reads; the last one is running whatever it holds. */
    val judgedWeeks: List<JudgedPlanWeek>
        get() = weeks.mapIndexed { index, week -> JudgedPlanWeek(week, week.verdict(index == weeks.lastIndex)) }
}

data class PlanWeek(
    val weekStart: LocalDate,
    val planned: Int,
    val done: Int,
    val setsPrescribed: Int,
    val setsDone: Int,
    val onTarget: Boolean,
) {
    internal fun verdict(running: Boolean): WeekVerdict =
        when {
            running -> WeekVerdict.Running
            planned <= 0 -> WeekVerdict.Empty
            done >= planned -> WeekVerdict.OnTarget
            else -> WeekVerdict.Short
        }
}

data class JudgedPlanWeek(val week: PlanWeek, val verdict: WeekVerdict)

/**
 * How a week reads. [Running]: in progress, never judged. [Empty]: the plan asked for nothing, or there was no plan
 * yet; never a miss. [OnTarget]: every planned session done. [Short]: a planned session was not done.
 */
enum class WeekVerdict {
    Running,
    Empty,
    OnTarget,
    Short,
}
