package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.LiftDayValueDto
import com.fernandocorreia.khepri.core.api.model.LiftExerciseStatsDto
import com.fernandocorreia.khepri.core.api.model.LiftRecordDto
import com.fernandocorreia.khepri.core.api.model.LiftStatsDto
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftedExercise
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.model.MuscleSets

internal fun LiftStatsDto.toLifting(): Lifting =
    Lifting(
        volumeKg = volumeKg,
        priorVolumeKg = priorVolumeKg,
        sets = sets,
        workouts = workouts,
        reps = reps,
        records = records.map { it.toLiftRecord() },
        weekly = weekly.map { it.toAmount() },
        exercises = exercises.map { it.toLiftedExercise() },
        muscles = muscles.map { MuscleSets(it.muscle, it.sets) },
    )

private fun LiftRecordDto.toLiftRecord(): LiftRecord =
    LiftRecord(exerciseName, date, weightKg, reps, gainKg = e1rmKg - previousE1rmKg)

private fun LiftExerciseStatsDto.toLiftedExercise(): LiftedExercise =
    LiftedExercise(
        key = key,
        name = name,
        sets = sets,
        reps = reps,
        volumeKg = volumeKg,
        bestWeightKg = bestWeightKg,
        bestE1rmKg = bestE1rmKg,
        lastOn = lastOn,
        trend = trend.map { it.toAmount() },
    )

private fun LiftDayValueDto.toAmount(): DatedAmount = DatedAmount(date, value)
