package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.catalogWords

/** iOS `BodyMapText.name`: a muscle in everyday words; one this build has none for shows as itself. */
@Composable
@ReadOnlyComposable
internal fun muscleName(id: String): String = MUSCLE_NAMES[id]?.let { stringResource(it) } ?: catalogWords(id)

private val MUSCLE_NAMES =
    mapOf(
        "abs" to R.string.abs,
        "adductors" to R.string.adductors,
        "biceps" to R.string.biceps,
        "calves" to R.string.calves,
        "chest" to R.string.chest,
        "delts" to R.string.shoulders,
        "erectors" to R.string.lower_back,
        "forearms" to R.string.forearms,
        "glutes" to R.string.glutes,
        "hamstrings" to R.string.hamstrings,
        "lats" to R.string.lats,
        "neck" to R.string.neck,
        "quads" to R.string.quads,
        "traps" to R.string.upper_back,
        "triceps" to R.string.triceps,
    )
