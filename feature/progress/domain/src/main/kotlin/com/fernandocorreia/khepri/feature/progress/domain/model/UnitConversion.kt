package com.fernandocorreia.khepri.feature.progress.domain.model

/** iOS `LiftMath.poundsPerKg`, so both apps read a weight alike. */
private const val POUNDS_PER_KG = 2.20462
private const val CM_PER_INCH = 2.54

/** [kg] in these units, not rounded: a slow trend drawn from tenths would climb in steps. */
fun StatsUnits.weight(kg: Double): Double = if (this == StatsUnits.Imperial) kg * POUNDS_PER_KG else kg

/** [cm] in these units, not rounded. A difference converts the same way, before it is rounded. */
fun StatsUnits.length(cm: Double): Double = if (this == StatsUnits.Imperial) cm / CM_PER_INCH else cm

internal fun StatsUnits.kilograms(typed: Double): Double =
    if (this == StatsUnits.Imperial) typed / POUNDS_PER_KG else typed

internal fun StatsUnits.centimetres(typed: Double): Double =
    if (this == StatsUnits.Imperial) typed * CM_PER_INCH else typed
