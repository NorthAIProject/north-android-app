package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.InsightsPlanWeekDto
import com.fernandocorreia.khepri.core.api.model.InsightsTrainingDto
import com.fernandocorreia.khepri.core.api.model.LiftRecapDto
import com.fernandocorreia.khepri.feature.progress.domain.model.ExerciseVolume
import com.fernandocorreia.khepri.feature.progress.domain.model.LastWorkout
import com.fernandocorreia.khepri.feature.progress.domain.model.PlanProgress
import com.fernandocorreia.khepri.feature.progress.domain.model.PlannedDay
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainedSession
import com.fernandocorreia.khepri.feature.progress.domain.model.TrainingPage

internal fun InsightsTrainingDto.toTrainingPage(): TrainingPage =
    TrainingPage(
        sessionCount = sessionCount,
        totalTime = totalTime,
        calories = calories,
        change = delta.toChange(),
        plan = plan?.toPlanProgress(),
        lastWorkout = recap?.toLastWorkout(),
        burn = burn.onlyWhen(hasSessions),
        kinds = kinds.toSegments(),
        sessions = if (hasSessions) sessions.map { TrainedSession(it.name, it.at, it.duration) } else emptyList(),
    )

private fun InsightsPlanWeekDto.toPlanProgress(): PlanProgress =
    PlanProgress(
        sentence = sentence,
        done = done,
        planned = planned,
        days = days.map { PlannedDay(it.weekday, it.focus, it.done, it.today) },
        windowSentence = rangeSentence.takeIf { rangePlanned > 0 },
    )

private fun LiftRecapDto.toLastWorkout(): LastWorkout =
    LastWorkout(
        weekday = planWeekday?.takeIf { it.isNotEmpty() },
        focus = focus?.takeIf { it.isNotEmpty() },
        sentence = sentence,
        exercises = exercises.map { ExerciseVolume(it.name, it.volumeKg, it.previousVolumeKg) },
    )
