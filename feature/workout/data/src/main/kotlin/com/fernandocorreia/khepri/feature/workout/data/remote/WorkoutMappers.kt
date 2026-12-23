package com.fernandocorreia.khepri.feature.workout.data.remote

import com.fernandocorreia.khepri.core.api.model.ActivitySessionDto
import com.fernandocorreia.khepri.core.api.model.HorizonNextSetsDto
import com.fernandocorreia.khepri.core.api.model.LiftLastDto
import com.fernandocorreia.khepri.core.api.model.LiftSetDto
import com.fernandocorreia.khepri.core.api.model.LiftSetInputDto
import com.fernandocorreia.khepri.feature.workout.domain.model.LoggedSet
import com.fernandocorreia.khepri.feature.workout.domain.model.NextSet
import com.fernandocorreia.khepri.feature.workout.domain.model.PastSet
import com.fernandocorreia.khepri.feature.workout.domain.model.RecordedSession
import com.fernandocorreia.khepri.feature.workout.domain.model.SetKind

internal fun ActivitySessionDto.toRecorded(): RecordedSession =
    RecordedSession(
        id,
        activityName,
        when (status) {
            ActivitySessionDto.Status.ACTIVE -> RecordedSession.Status.Active
            ActivitySessionDto.Status.PAUSED -> RecordedSession.Status.Paused
            ActivitySessionDto.Status.CANCELLED -> RecordedSession.Status.Cancelled
            // One this build does not know is not a session to go on in.
            ActivitySessionDto.Status.COMPLETED,
            ActivitySessionDto.Status.UNKNOWN -> RecordedSession.Status.Completed
        },
        caloriesBurned,
        startedAt,
    )

internal fun LiftLastDto.toPastSets(): Map<String, List<PastSet>> = exercises.associate { exercise ->
    exercise.key to exercise.sets.map { it.toPastSet() }
}

private fun LiftSetDto.toPastSet() =
    PastSet(
        setNumber,
        weightKg,
        reps,
        when (kind) {
            LiftSetDto.Kind.WARMUP -> SetKind.WarmUp
            LiftSetDto.Kind.DROP -> SetKind.Drop
            else -> SetKind.Work
        },
        rir,
    )

internal fun HorizonNextSetsDto.toNextSets(): Map<String, NextSet> = sets.associate {
    it.key to NextSet(it.weightKg, it.reps, it.reasonText)
}

/** A work set leaves its kind out, which is what the server takes it for. */
internal fun LoggedSet.toInput(sessionId: String?): LiftSetInputDto =
    LiftSetInputDto(
        exerciseName = exerciseName,
        setNumber = setNumber,
        weightKg = weightKg,
        reps = reps,
        exerciseSlug = exerciseSlug,
        performedAt = performedAt,
        activitySessionId = sessionId,
        kind =
            when (kind) {
                SetKind.Work -> null
                SetKind.WarmUp -> LiftSetInputDto.Kind.WARMUP
                SetKind.Drop -> LiftSetInputDto.Kind.DROP
            },
        rir = rir,
        clientId = id,
    )
