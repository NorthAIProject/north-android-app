package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits

/** iOS `LiftMath.poundsPerKg`, so both apps read a weight alike. */
private const val POUNDS_PER_KG = 2.20462
private const val CM_PER_INCH = 2.54

/** [kg] in the response's units, not rounded: a slow trend drawn from tenths would climb in steps. */
internal fun StatsUnits.weight(kg: Double): Double = if (this == StatsUnits.Imperial) kg * POUNDS_PER_KG else kg

/** [cm] in the response's units, not rounded. A difference converts the same way, before it is rounded. */
internal fun StatsUnits.length(cm: Double): Double = if (this == StatsUnits.Imperial) cm / CM_PER_INCH else cm

@Composable
internal fun StatsUnits.weightUnit(): String =
    stringResource(if (this == StatsUnits.Imperial) R.string.unit_lb else R.string.unit_kg)

@Composable
internal fun StatsUnits.lengthUnit(): String =
    stringResource(if (this == StatsUnits.Imperial) R.string.unit_in else R.string.unit_cm)

/** "82.5 kg". */
@Composable
internal fun StatsUnits.weightText(kg: Double): String =
    stringResource(R.string.x_x_4, upToOneDecimal(weight(kg), appLocale()), weightUnit())

/** "84.5 cm". */
@Composable
internal fun StatsUnits.lengthText(cm: Double): String =
    stringResource(R.string.x_x_4, upToOneDecimal(length(cm), appLocale()), lengthUnit())

/** "8,420 kg": a volume is counted in whole ones. */
@Composable
internal fun StatsUnits.volumeText(kg: Double): String =
    stringResource(R.string.x_x_4, wholeNumber(weight(kg)), weightUnit())
