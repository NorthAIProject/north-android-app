package com.fernandocorreia.khepri.feature.workout.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.workout.domain.model.LiftMath

@Composable
@ReadOnlyComposable
internal fun weightUnit(imperial: Boolean): String =
    stringResource(if (imperial) R.string.unit_lb else R.string.unit_kg)

/** "62.5 kg", or the same in pounds. */
@Composable
@ReadOnlyComposable
internal fun weightText(kg: Double, imperial: Boolean): String =
    stringResource(R.string.x_x_4, upToOneDecimal(LiftMath.shown(kg, imperial), appLocale()), weightUnit(imperial))

/** A set in a line: "62.5 kg × 8", or "BW × 8" with no weight. The unit is left out when not [withUnit]. */
@Composable
@ReadOnlyComposable
internal fun setText(kg: Double, reps: Int, imperial: Boolean, withUnit: Boolean = true): String {
    if (kg <= 0) return stringResource(R.string.bw_x, reps)
    val weight = if (withUnit) weightText(kg, imperial) else upToOneDecimal(LiftMath.shown(kg, imperial), appLocale())
    return "$weight × $reps"
}

/** The most reps in reserve offered; past it is a guess, so it reads "5+". */
internal const val MOST_RESERVE = 5

internal fun reserveText(rir: Int): String = if (rir >= MOST_RESERVE) "$MOST_RESERVE+" else rir.toString()
