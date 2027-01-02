package com.fernandocorreia.khepri.feature.progress.domain.model

import kotlin.math.ceil
import kotlin.math.floor

/**
 * What a progress check measures, in the order it is shown. Weight is in kilograms, the rest in centimetres. [field] is
 * the server's name for it in a refusal, [least] and [most] what the server takes. [Waist] is at the navel,
 * [NarrowWaist] where it is narrowest: the men's tape equation uses the first, the women's the second.
 */
@Suppress("MagicNumber")
enum class Measure(val field: String, val least: Double, val most: Double) {
    Height("height_cm", 50.0, 250.0),
    Weight("weight_kg", 20.0, 400.0),
    Waist("waist_cm", 40.0, 250.0),
    NarrowWaist("waist_narrow_cm", 40.0, 250.0),
    Neck("neck_cm", 20.0, 80.0),
    Hips("hips_cm", 50.0, 250.0),
    Chest("chest_cm", 50.0, 250.0),
    Thigh("thigh_cm", 25.0, 120.0),
    Arm("arm_cm", 15.0, 80.0);

    /** A metric [value] of this as [units] write it. */
    fun shown(value: Double, units: StatsUnits): Double =
        if (this == Weight) units.weight(value) else units.length(value)

    /** What was typed in [units], in metric. */
    fun metric(typed: Double, units: StatsUnits): Double =
        if (this == Weight) units.kilograms(typed) else units.centimetres(typed)

    /** The bounds as whole numbers in [units], just inside what the server takes. */
    fun bounds(units: StatsUnits): IntRange = ceil(shown(least, units)).toInt()..floor(shown(most, units)).toInt()
}
