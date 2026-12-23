package com.fernandocorreia.khepri.feature.training.domain.model

import java.time.LocalTime

/** A plan read whole. [id] names one version of it: every edit makes a new one. */
data class Plan(
    val id: String,
    val name: String,
    val rationale: String,
    val weeksTotal: Int,
    val days: List<PlanDay>,
    /** Where the plan no longer matches what was asked for, in the server's words. */
    val problems: List<String>,
) {
    /** The day to train next: the first not yet done this week, or next week's first once everything is. */
    val nextDayIndex: Int?
        get() = days.indexOfFirst { it.isNext }.takeIf { it >= 0 }

    /** Where a new start time begins: the one the other days use most, so a plan's sessions line up. */
    val usualStart: LocalTime
        get() =
            days.mapNotNull { it.startTime }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: EARLY_START

    internal fun summary(): PlanSummary =
        PlanSummary(id, name, days.map { PlanSummaryDay(weekday = it.weekday, focus = it.focus) })

    private companion object {
        val EARLY_START: LocalTime = LocalTime.of(7, 0)
    }
}

/** [weekday] is the server's English name, sent back as it came. */
data class PlanDay(
    val weekday: String,
    val focus: String,
    val exercises: List<PlanExercise>,
    val completedThisWeek: Boolean = false,
    val isNext: Boolean = false,
    val startTime: LocalTime? = null,
) {
    val status: DayStatus?
        get() = dayStatus(completedThisWeek, isNext)
}

/** Where a day stands this week. The server decides, from the sessions it has recorded. */
enum class DayStatus {
    Completed,
    Next,
}

internal fun dayStatus(completed: Boolean, isNext: Boolean): DayStatus? =
    when {
        completed -> DayStatus.Completed
        isNext -> DayStatus.Next
        else -> null
    }

/** An imported plan can leave [sets] or [restSeconds] at 0 and [reps] blank: not stated, never "0 ×". */
data class PlanExercise(
    val name: String,
    /** As the plan is written, which is what an edit changes. */
    val sets: Int,
    val reps: String,
    val restSeconds: Int,
    /** This week's count: fewer in a lighter week, one more on some exercises in a build week. */
    val setsThisWeek: Int = sets,
    val load: String? = null,
    val formCues: String? = null,
    val catalogSlug: String? = null,
    val hasArt: Boolean = false,
)

/** A saved plan as the list gives it. */
data class PlanSummary(val id: String, val name: String, val days: List<PlanSummaryDay>)

data class PlanSummaryDay(val weekday: String, val focus: String)

/** One change to the followed plan, by the day's and the exercise's place in it. */
sealed interface PlanEdit {
    val day: Int

    /** No [time] takes the start time away. */
    data class StartTime(override val day: Int, val time: LocalTime?) : PlanEdit

    data class Add(override val day: Int, val slug: String) : PlanEdit

    data class Swap(override val day: Int, val index: Int, val slug: String) : PlanEdit

    data class Remove(override val day: Int, val index: Int) : PlanEdit

    data class Move(override val day: Int, val index: Int, val up: Boolean) : PlanEdit

    data class Prescribe(
        override val day: Int,
        val index: Int,
        val sets: Int,
        val reps: String,
        val restSeconds: Int,
    ) : PlanEdit
}
