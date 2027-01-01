package com.fernandocorreia.khepri.feature.progress.domain.model

import kotlin.math.log10
import kotlin.math.pow

/**
 * What the account knows about a person: the numbers on file stand in for the ones left empty. [profile] is the
 * equation that goes with the sex on file.
 */
data class CheckPerson(
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val profile: EquationProfile? = null,
    val ageGate: AgeGate? = null,
)

/** The line under the form while someone types. The saved result is always the server's. */
data class LiveFigures(val bmi: Double? = null, val waistToHeight: Double? = null, val tapePct: Double? = null) {
    val isEmpty: Boolean
        get() = bmi == null && waistToHeight == null && tapePct == null
}

/**
 * BMI, waist to height and the tape estimate, as the server's `bodycomp` works them out; both are held to the same file
 * of examples. [numbers] are metric. A weight or height left out is the one on file.
 */
fun liveFigures(numbers: Map<Measure, Double>, profile: EquationProfile?, person: CheckPerson): LiveFigures {
    val height = numbers[Measure.Height] ?: person.heightCm ?: return LiveFigures()
    val weight = numbers[Measure.Weight] ?: person.weightKg
    // The equations were made for adults.
    val density = if (person.ageGate == null) density(numbers, profile, height) else null
    return LiveFigures(
        bmi = weight?.let { it / (height / CM_PER_M).pow(2) },
        waistToHeight = numbers[Measure.Waist]?.let { it / height },
        tapePct = density?.let(::fatAt),
    )
}

/** The US Navy equations, by body density. Null when a place they measure is missing. */
@Suppress("MagicNumber")
private fun density(numbers: Map<Measure, Double>, profile: EquationProfile?, height: Double): Double? {
    val girth =
        when (profile) {
            EquationProfile.Male -> numbers.sum(Measure.Waist)
            EquationProfile.Female -> numbers.sum(Measure.NarrowWaist, Measure.Hips)
            EquationProfile.Skip,
            null -> null
        }
    val neck = numbers[Measure.Neck]
    val round = if (girth == null || neck == null) null else girth - neck
    return when {
        round == null || round <= 0 -> null
        profile == EquationProfile.Female -> 1.29579 - 0.35004 * log10(round) + 0.221 * log10(height)
        else -> 1.0324 - 0.19077 * log10(round) + 0.15456 * log10(height)
    }
}

/** Null when any of [measures] is missing. */
private fun Map<Measure, Double>.sum(vararg measures: Measure): Double? =
    measures.mapNotNull(::get).takeIf { it.size == measures.size }?.sum()

/** Siri's equation. Outside the bounds something was misread, so there is no answer rather than a clamped one. */
@Suppress("MagicNumber")
private fun fatAt(density: Double): Double? = (495 / density - 450).takeIf { density > 0 && it in LEAST_PCT..MOST_PCT }

/** A tape estimate as the range it stands for: the equation's published error each way. */
fun tapeRange(pct: Double, profile: EquationProfile?): Span {
    val error = if (profile == EquationProfile.Female) FEMALE_ERROR else MALE_ERROR
    return Span(maxOf(LEAST_PCT, pct - error), minOf(MOST_PCT, pct + error))
}

private const val CM_PER_M = 100.0
private const val LEAST_PCT = 3.0
private const val MOST_PCT = 65.0
private const val MALE_ERROR = 3.5
private const val FEMALE_ERROR = 4.0
