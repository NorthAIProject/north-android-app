package com.fernandocorreia.khepri.feature.training.data.remote

import com.fernandocorreia.khepri.core.api.model.ActivityOverviewDto
import com.fernandocorreia.khepri.core.api.model.ActivitySessionDto
import com.fernandocorreia.khepri.core.api.model.BodyMapDto
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityHistory
import com.fernandocorreia.khepri.feature.training.domain.model.ActivityKind
import com.fernandocorreia.khepri.feature.training.domain.model.ActivitySession
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.model.TrainedMuscle

internal fun ActivityOverviewDto.toHistory(): ActivityHistory =
    ActivityHistory(recent.map { it.toSession() }, kinds.map { ActivityKind(it.code, it.name, it.category) })

private fun ActivitySessionDto.toSession() =
    ActivitySession(
        id,
        activityName,
        startedAt,
        (elapsedSeconds + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE,
        caloriesBurned,
    )

internal fun BodyMapDto.toHeat(): MuscleHeat =
    MuscleHeat(
        days,
        muscles.map { TrainedMuscle(it.id, it.intensity, it.lastTrainedOn) }.sortedByDescending { it.intensity },
    )

private const val SECONDS_PER_MINUTE = 60
