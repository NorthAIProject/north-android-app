package com.fernandocorreia.khepri.feature.training.data.remote

import com.fernandocorreia.khepri.core.api.model.ExerciseArtDto
import com.fernandocorreia.khepri.core.api.model.ExerciseDetailDto
import com.fernandocorreia.khepri.core.api.model.ExerciseListDto
import com.fernandocorreia.khepri.core.api.model.ExerciseSummaryDto
import com.fernandocorreia.khepri.core.model.ExerciseArtwork
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing

internal fun ExerciseDetailDto.toExercise() =
    ExerciseDetail(
        slug = slug,
        name = name,
        primaryMuscles = primaryMuscles,
        secondaryMuscles = secondaryMuscles,
        category = category,
        equipment = equipment,
        difficulty = difficulty,
        instructions = instructions.trim(),
        videoUrl = videoUrl?.takeIf { it.isNotBlank() },
        art = art?.toArtwork(),
    )

private fun ExerciseArtDto.toArtwork() = ExerciseArtwork(size = propertySize, frames = frames, credit = credit)

internal fun ExerciseSummaryDto.toListing() = ExerciseListing(slug, name, primaryMuscles, equipment, hasArt)

internal fun ExerciseListDto.toListings(): List<ExerciseListing> = exercises.map { it.toListing() }
