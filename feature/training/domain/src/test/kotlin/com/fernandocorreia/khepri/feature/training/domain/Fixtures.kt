package com.fernandocorreia.khepri.feature.training.domain

import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession
import java.time.LocalDate
import java.time.LocalTime

fun plan(
    vararg days: Pair<String, String?>,
    id: String = "plan-1",
    completed: Set<String> = emptySet(),
    next: String? = null,
) =
    Plan(
        id = id,
        name = "Base",
        rationale = "",
        weeksTotal = 4,
        days =
            days.map { (weekday, start) ->
                PlanDay(
                    weekday = weekday,
                    focus = "Full body",
                    exercises = listOf(PlanExercise("Goblet squat", sets = 3, reps = "8", restSeconds = 90)),
                    completedThisWeek = weekday in completed,
                    isNext = weekday == next,
                    startTime = start?.let(LocalTime::parse),
                )
            },
        problems = emptyList(),
    )

fun session(
    date: String,
    weekday: String,
    start: String? = null,
    completed: Boolean = false,
    plan: String = "plan-1",
    dayIndex: Int = 1,
) =
    WeekSession(
        weekday = weekday,
        date = LocalDate.parse(date),
        planId = plan,
        planName = "Base",
        dayIndex = dayIndex,
        focus = "Lower A",
        exerciseCount = 4,
        completed = completed,
        startTime = start?.let(LocalTime::parse),
    )
