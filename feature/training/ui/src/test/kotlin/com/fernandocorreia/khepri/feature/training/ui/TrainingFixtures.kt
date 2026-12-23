package com.fernandocorreia.khepri.feature.training.ui

import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanDay
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.model.PlanSummary
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.domain.model.WeekSession
import java.time.LocalDate
import java.time.LocalTime

val strength =
    Plan(
        id = "plan-1",
        name = "Strength, 3 days",
        rationale = "Three full-body days leave a day between each, which suits a return to lifting.",
        weeksTotal = 8,
        days =
            listOf(
                planDay("Monday", "Lower body", 5, completed = true, start = LocalTime.of(7, 30)),
                planDay("Wednesday", "Upper body, push and pull", 6, next = true, start = LocalTime.of(18, 0)),
                planDay("Friday", "Full body", 1),
            ),
        problems = listOf("Friday has one exercise, fewer than the 45 minutes you asked for."),
    )

val thisWeek =
    Week(
        custom = true,
        sessions =
            listOf(
                weekSession("Monday", 21, 0, "Lower body", completed = true),
                weekSession("Thursday", 24, 1, "Upper body, push and pull", next = true),
                weekSession("Saturday", 26, 0, "Easy run and core", plan = "plan-2", planName = "Running base"),
            ),
        next = weekSession("Thursday", 24, 1, "Upper body, push and pull", next = true),
    )

val training =
    Training(plan = strength, week = thisWeek, otherPlans = listOf(PlanSummary("plan-2", "Running base", emptyList())))

fun planDay(
    weekday: String,
    focus: String,
    exercises: Int,
    completed: Boolean = false,
    next: Boolean = false,
    start: LocalTime? = null,
) =
    PlanDay(
        weekday = weekday,
        focus = focus,
        exercises = List(exercises) { PlanExercise("Goblet squat", sets = 3, reps = "8", restSeconds = 90) },
        completedThisWeek = completed,
        isNext = next,
        startTime = start,
    )

fun weekSession(
    weekday: String,
    day: Int,
    dayIndex: Int,
    focus: String,
    completed: Boolean = false,
    next: Boolean = false,
    plan: String = "plan-1",
    planName: String = "Strength, 3 days",
) =
    WeekSession(
        weekday = weekday,
        date = LocalDate.of(2026, 12, day),
        planId = plan,
        planName = planName,
        dayIndex = dayIndex,
        focus = focus,
        exerciseCount = 5,
        completed = completed,
        isNext = next,
        startTime = LocalTime.of(18, 0),
    )
