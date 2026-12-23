package com.fernandocorreia.khepri.feature.training.data.remote

import com.fernandocorreia.khepri.core.api.model.DayExerciseDto
import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.PlanSummaryDto
import com.fernandocorreia.khepri.core.api.model.TrainingDayDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.api.model.WeekAssignmentDto
import com.fernandocorreia.khepri.core.api.model.WeekRequestDto
import com.fernandocorreia.khepri.core.api.model.WeekSessionDto
import com.fernandocorreia.khepri.core.api.model.WeekSuggestionDto
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummaryDay
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekRequest
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSuggestion
import java.time.DateTimeException
import java.time.LocalTime

internal fun PlanDetailDto.toPlan() =
    Plan(
        id = id,
        name = name,
        rationale = rationale.trim(),
        weeksTotal = weeksTotal,
        days = days.map { it.toDay() },
        problems = problems,
    )

private fun TrainingDayDto.toDay() =
    PlanDay(
        weekday = weekday,
        focus = focus,
        exercises = exercises.map { it.toExercise() },
        completedThisWeek = completedThisWeek,
        isNext = isNext,
        startTime = clockTimeOrNull(startTime),
    )

private fun DayExerciseDto.toExercise() =
    PlanExercise(
        name = name,
        sets = sets,
        reps = reps.trim(),
        restSeconds = restSeconds,
        setsThisWeek = thisWeekSets ?: sets,
        load = load?.takeIf { it.isNotBlank() },
        formCues = formCues?.takeIf { it.isNotBlank() },
        catalogSlug = catalogSlug?.takeIf { it.isNotBlank() },
        hasArt = hasArt,
    )

internal fun PlanSummaryDto.toSummary() =
    PlanSummary(id, name, days.map { PlanSummaryDay(weekday = it.weekday, focus = it.focus) })

internal fun TrainingWeekDto.toWeek() = Week(custom, days.map { it.toSession() }, next?.toSession())

private fun WeekSessionDto.toSession() =
    WeekSession(
        weekday = weekday,
        date = date,
        planId = planId,
        planName = planName,
        dayIndex = dayIndex,
        focus = focus,
        exerciseCount = exerciseCount,
        completed = completed,
        isNext = isNext,
        startTime = clockTimeOrNull(startTime),
    )

internal fun WeekSuggestionDto.toSuggestion() = WeekSuggestion(week.toWeek(), matchingPlans.map { it.toSummary() })

internal fun WeekRequest.toDto() =
    WeekRequestDto(
        weekdays = weekdays,
        days = days,
        planId = planId,
        assignments =
            weekdays
                .mapNotNull { day -> pinned[day]?.let { WeekAssignmentDto(day, it.planId, it.dayIndex) } }
                .ifEmpty { null },
    )

/** A time this build cannot read is no time, as on iOS. */
private fun clockTimeOrNull(text: String?): LocalTime? =
    try {
        text?.let(LocalTime::parse)
    } catch (expected: DateTimeException) {
        null
    }
