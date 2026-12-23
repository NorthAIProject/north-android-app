package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.common.WorkoutDays
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.WorkoutDay
import com.fernandocorreia.khepri.core.model.WorkoutExercise
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanExercise
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.repository.TrainingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** A day of the plan on screen or of the one kept; another saved plan's is read when it is not held. */
internal class PlannedWorkoutDays @Inject constructor(private val training: TrainingRepository) : WorkoutDays {
    override suspend fun day(planId: String, dayIndex: Int, weekday: String): Outcome<WorkoutDay> {
        val refreshed = if (held() == null) training.refresh() else null
        val version = held()?.planOf(planId, dayIndex, weekday) ?: planId
        val read = if (held()?.detail(version) == null) training.loadPlan(version) else null
        val day = held()?.detail(version)?.workoutDay(dayIndex, weekday)
        val failure = listOfNotNull(refreshed, read).filterIsInstance<Outcome.Err>().firstOrNull()
        return day?.let { Outcome.Ok(it) } ?: failure ?: Outcome.Err(AppError.NotFound(null))
    }

    private suspend fun held(): Training? = training.observe().first()?.value
}

private fun Plan.workoutDay(dayIndex: Int, weekday: String): WorkoutDay? =
    days.getOrNull(dayIndex)?.let { day ->
        WorkoutDay(weekday, day.focus, day.exercises.mapNotNull { it.forWorkout() })
    }

/**
 * With this week's sets; null for one this week leaves out. An exercise whose plan states no sets is done once: left
 * out, an imported plan would have nothing to train.
 */
private fun PlanExercise.forWorkout(): WorkoutExercise? =
    (if (sets == 0) 1 else setsThisWeek)
        .takeIf { it > 0 }
        ?.let { WorkoutExercise(name, it, reps, restSeconds, formCues, catalogSlug, hasArt) }
