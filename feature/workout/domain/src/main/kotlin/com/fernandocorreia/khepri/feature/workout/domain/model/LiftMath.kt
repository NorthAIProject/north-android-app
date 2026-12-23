package com.fernandocorreia.khepri.feature.workout.domain.model

import kotlin.math.roundToLong

/** The arithmetic the server does too, for what the workout shows before the server has answered. */
object LiftMath {
    /** Past this many reps a set says more about endurance than strength. */
    private const val MOST_REPS_FOR_ESTIMATE = 12

    /** The most reps in reserve credited: "five left" is a guess. */
    private const val MOST_RESERVE_CREDITED = 4
    private const val EPLEY = 30.0
    private const val POUNDS_PER_KG = 2.20462
    private const val TENTHS = 10.0

    /** The most the server takes for a set. */
    const val MOST_KG = 600.0
    private val NUMBER = Regex("[0-9]+")

    /** The server's key for a lift: the catalog slug, or the trimmed, lower-cased name. */
    fun key(slug: String?, name: String): String = slug?.takeIf { it.isNotEmpty() } ?: name.trim().lowercase()

    /** Epley's formula on the reps as given. A single is its own max. */
    fun oneRepMax(weightKg: Double, reps: Int): Double = if (reps <= 1) weightKg else weightKg * (1 + reps / EPLEY)

    /**
     * A set's estimated max by the server's one rule (`lift.AdjustedE1RM`), the only value two sets are compared in.
     * Reps in reserve count as done, so a deliberately easy day does not read as lost strength. Null for a set that
     * says nothing about it: a warm-up, a bodyweight set, or one past twelve reps.
     */
    fun estimatedMax(weightKg: Double, reps: Int, rir: Int?, kind: SetKind): Double? =
        if (!kind.counts || weightKg <= 0 || reps !in 1..MOST_REPS_FOR_ESTIMATE) null
        else oneRepMax(weightKg, reps + (rir ?: 0).coerceIn(0, MOST_RESERVE_CREDITED))

    /** [kg] in the person's unit, not rounded. */
    fun shown(kg: Double, imperial: Boolean): Double = if (imperial) kg * POUNDS_PER_KG else kg

    /** A weight in the person's unit as it is sent: kilograms, to a tenth. */
    fun kilograms(weight: Double, imperial: Boolean): Double =
        (if (imperial) weight / POUNDS_PER_KG else weight).times(TENTHS).roundToLong() / TENTHS

    /** The first number in a prescription like "8-12" or "10 each side". */
    fun reps(prescription: String): Int? = NUMBER.find(prescription)?.value?.toIntOrNull()
}
