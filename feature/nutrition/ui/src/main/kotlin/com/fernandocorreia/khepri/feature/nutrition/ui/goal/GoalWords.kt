package com.fernandocorreia.khepri.feature.nutrition.ui.goal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.catalogWords

/** The name of one of the calculator's options. One this build does not know shows as itself, tidied. */
@Composable
@ReadOnlyComposable
internal fun goalWord(key: String): String = WORDS[key]?.let { stringResource(it) } ?: catalogWords(key)

private val WORDS =
    mapOf(
        "sedentary" to R.string.sedentary,
        "light" to R.string.light_2,
        "moderate" to R.string.moderate,
        "heavy" to R.string.heavy,
        "extra_heavy" to R.string.extra_heavy,
        "cutting" to R.string.cutting,
        "maintenance" to R.string.maintenance,
        "bulking" to R.string.bulking,
        "high_carb" to R.string.high_carb_2,
        "moderate_carb" to R.string.moderate_carb,
        "low_carb" to R.string.low_carb_2,
    )
