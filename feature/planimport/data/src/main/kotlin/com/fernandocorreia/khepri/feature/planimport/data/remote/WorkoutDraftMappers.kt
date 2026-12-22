package com.fernandocorreia.khepri.feature.planimport.data.remote

import com.fernandocorreia.khepri.core.api.model.WorkoutImportDayDto
import com.fernandocorreia.khepri.core.api.model.WorkoutImportDraftDto
import com.fernandocorreia.khepri.core.api.model.WorkoutImportExerciseDto
import com.fernandocorreia.khepri.feature.planimport.domain.model.WorkoutDraft

internal fun WorkoutImportDraftDto.toDraft() =
    WorkoutDraft(
        name = name,
        days = days.map { day -> WorkoutDraft.Day(day.label, day.weekday, day.exercises.map { it.toExercise() }) },
        unparsed = unparsed,
    )

private fun WorkoutImportExerciseDto.toExercise() =
    WorkoutDraft.Exercise(
        name = name,
        reps = reps,
        load = load,
        notes = notes,
        sets = sets,
        restSeconds = restSeconds,
        flags = flags,
        catalogSlug = catalogSlug,
    )

internal fun WorkoutDraft.toDto() =
    WorkoutImportDraftDto(
        name = name,
        days = days.map { day -> WorkoutImportDayDto(day.label, day.weekday, day.exercises.map { it.toDto() }) },
        unparsed = unparsed,
    )

private fun WorkoutDraft.Exercise.toDto() =
    WorkoutImportExerciseDto(
        name = name,
        reps = reps,
        load = load,
        notes = notes,
        sets = sets,
        restSeconds = restSeconds,
        flags = flags,
        catalogSlug = catalogSlug,
    )
