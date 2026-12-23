package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.ApiJson
import com.fernandocorreia.khepri.core.api.endpoint.TrainingApi
import com.fernandocorreia.khepri.core.api.model.CatalogChoiceDto
import com.fernandocorreia.khepri.core.api.model.MoveRequestDto
import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.PrescriptionRequestDto
import com.fernandocorreia.khepri.core.api.model.StartTimeRequestDto
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.training.data.remote.toPlan
import com.fernandocorreia.khepri.feature.training.domain.model.PlanEdit
import retrofit2.Response

/** What an edit answered: the version it made, or the newest when the one edited had already been [superseded]. */
internal data class Edited(val plan: PlanDetailDto, val superseded: Boolean)

/** Sends [change] against [version]. A 409 whose body is a plan is an answer, not a failure. */
internal suspend fun TrainingApi.edit(version: String, change: PlanEdit): Outcome<Edited> =
    when (val answer = apiCall(map = { it.also(PlanDetailDto::toPlan) }) { send(version, change) }) {
        is Outcome.Ok -> Outcome.Ok(Edited(answer.value, superseded = false))
        is Outcome.Err ->
            (answer.error as? AppError.Conflict)?.newerVersionJson?.let(::planOrNull)?.let {
                Outcome.Ok(Edited(it, superseded = true))
            } ?: answer
    }

private suspend fun TrainingApi.send(version: String, change: PlanEdit): Response<PlanDetailDto> =
    when (change) {
        // An empty time takes it away.
        is PlanEdit.StartTime ->
            setDayStartTime(version, change.day, StartTimeRequestDto(change.time?.toString().orEmpty()))
        is PlanEdit.Add -> addExerciseToDay(version, change.day, CatalogChoiceDto(change.slug))
        is PlanEdit.Swap -> swapExercise(version, change.day, change.index, CatalogChoiceDto(change.slug))
        is PlanEdit.Remove -> removeExercise(version, change.day, change.index)
        is PlanEdit.Move -> {
            val direction = if (change.up) MoveRequestDto.Direction.UP else MoveRequestDto.Direction.DOWN
            moveExercise(version, change.day, change.index, MoveRequestDto(direction))
        }
        is PlanEdit.Prescribe ->
            setPrescription(
                version,
                change.day,
                change.index,
                PrescriptionRequestDto(change.sets, change.reps, change.restSeconds),
            )
    }

private fun planOrNull(json: String): PlanDetailDto? =
    try {
        ApiJson.default.decodeFromString(PlanDetailDto.serializer(), json).also(PlanDetailDto::toPlan)
    } catch (expected: IllegalArgumentException) {
        null
    }
