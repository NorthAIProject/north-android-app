package com.fernandocorreia.khepri.feature.workout.data.remote

import com.fernandocorreia.khepri.core.api.endpoint.LiftsApi
import com.fernandocorreia.khepri.core.api.model.LiftRecapDto
import com.fernandocorreia.khepri.core.api.model.LiftRecapExerciseDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.workout.domain.model.BestSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecapExercise
import com.fernandocorreia.khepri.feature.workout.domain.model.WorkoutRecap
import com.fernandocorreia.khepri.feature.workout.domain.repository.WorkoutRecaps
import javax.inject.Inject

internal class RemoteWorkoutRecaps @Inject constructor(private val api: LiftsApi) : WorkoutRecaps {
    override suspend fun recap(sessionId: String): Outcome<WorkoutRecap> =
        apiCall(map = { it.toRecap() }) { api.getWorkoutRecap(sessionId) }
}

private fun LiftRecapDto.toRecap() = WorkoutRecap(sentence, exercises.map { it.toExercise() })

private fun LiftRecapExerciseDto.toExercise() =
    RecapExercise(
        name = name,
        sets = sets,
        volumeKg = volumeKg,
        best = best?.toBestSet(),
        estimatedMaxKg = e1rmKg.takeIf { it > 0 },
        changeKg = changeE1rmKg,
        previousVolumeKg = previousVolumeKg,
    )

/** The server's best set is text, "105 kg × 5"; the screen writes it in the person's units. */
internal fun String.toBestSet(): BestSet? =
    BEST.matchEntire(this)?.destructured?.let { (kg, reps) ->
        BestSet(kg.toDouble(), reps.toInt()).takeIf { it.reps > 0 }
    }

private val BEST = Regex("""(\d{1,6}(?:\.\d+)?) kg × (\d{1,4})""")
