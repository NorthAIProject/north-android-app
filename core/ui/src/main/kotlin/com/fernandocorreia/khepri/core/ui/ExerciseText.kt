package com.fernandocorreia.khepri.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.model.ExerciseDetail

/** A slug as a name until the exercise is known (iOS): spaces for dashes, each word capitalized. */
public fun slugName(slug: String): String = slug.replace('-', ' ').capitalizedWords()

/** A catalog key as iOS shows it: "upper_back" reads "Upper Back". */
public fun catalogWords(key: String): String = key.replace('_', ' ').capitalizedWords()

/** iOS `Muscles.summary`: the primary muscles, then "· also" the secondary ones, else "Full body". */
@Composable
public fun muscleSummary(exercise: ExerciseDetail): String {
    val primary = exercise.primaryMuscles.joinToString(", ", transform = ::catalogWords)
    val secondary = exercise.secondaryMuscles.joinToString(", ", transform = ::catalogWords)
    return when {
        primary.isNotEmpty() && secondary.isNotEmpty() -> stringResource(R.string.x_also_x, primary, secondary)
        primary.isNotEmpty() -> primary
        secondary.isNotEmpty() -> secondary
        else -> stringResource(R.string.full_body)
    }
}

private fun String.capitalizedWords(): String =
    split(' ').joinToString(" ") { word -> word.lowercase().replaceFirstChar(Char::titlecaseChar) }
