package com.fernandocorreia.khepri.feature.training.domain.usecase

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.model.MuscleHeat
import com.fernandocorreia.khepri.feature.training.domain.repository.ExerciseFinder
import com.fernandocorreia.khepri.feature.training.domain.repository.LibraryRepository
import com.fernandocorreia.khepri.feature.training.domain.repository.MuscleRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** What fits a day, or, given the [index] of one of its exercises, what could take its place. */
class SuggestExercises @Inject constructor(private val finder: ExerciseFinder) {
    suspend operator fun invoke(planId: String, day: Int, index: Int?): Outcome<List<ExerciseListing>> =
        if (index == null) finder.suggestions(planId, day) else finder.replacements(planId, day, index)
}

class SearchExercises @Inject constructor(private val finder: ExerciseFinder) {
    suspend operator fun invoke(query: String, muscle: String? = null): Outcome<List<ExerciseListing>> =
        finder.search(query, muscle)
}

/** The library as it opens, kept for the next time. */
class ObserveLibrary @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke(): Flow<Cached<List<ExerciseListing>>?> = repository.observe()
}

class RefreshLibrary @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}

class ObserveMuscles @Inject constructor(private val repository: MuscleRepository) {
    operator fun invoke(): Flow<Cached<MuscleHeat>?> = repository.observe()
}

class RefreshMuscles @Inject constructor(private val repository: MuscleRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refresh()
}
