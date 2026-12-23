package com.fernandocorreia.khepri.feature.training.domain.usecase

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.training.domain.model.ExerciseListing
import com.fernandocorreia.khepri.feature.training.domain.repository.ExerciseFinder
import javax.inject.Inject

/** What fits a day, or, given the [index] of one of its exercises, what could take its place. */
class SuggestExercises @Inject constructor(private val finder: ExerciseFinder) {
    suspend operator fun invoke(planId: String, day: Int, index: Int?): Outcome<List<ExerciseListing>> =
        if (index == null) finder.suggestions(planId, day) else finder.replacements(planId, day, index)
}

class SearchExercises @Inject constructor(private val finder: ExerciseFinder) {
    suspend operator fun invoke(query: String, muscle: String? = null): Outcome<List<ExerciseListing>> =
        finder.search(query, muscle)
}
