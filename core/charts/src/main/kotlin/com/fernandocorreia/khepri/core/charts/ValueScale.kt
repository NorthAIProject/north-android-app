package com.fernandocorreia.khepri.core.charts

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/** A value axis from [min] to [max], labelled every [step]. */
internal data class ValueScale(val min: Double, val max: Double, val step: Double)

/**
 * An axis around [values] that leaves room above and below instead of starting at zero and does not blow a flat line up
 * to full height (iOS `trainingStatsDomain`), widened to whole steps of 1, 2 or 5 times a power of ten so about [ticks]
 * labels read as round numbers. Values that are never negative keep an axis that is never negative.
 */
internal fun spanScale(values: List<Double>, ticks: Int): ValueScale {
    val low = values.minOrNull() ?: 0.0
    val high = values.maxOrNull() ?: 1.0
    val room = levelRoom(low, high)
    val step = roundStep((high - low + 2 * room) / ticks.coerceAtLeast(1))
    val min = floor((low - room) / step) * step
    return ValueScale(if (low >= 0) max(min, 0.0) else min, ceil((high + room) / step) * step, step)
}

/** The room above and below values from [low] to [high] that keeps a nearly flat line looking nearly flat. */
internal fun levelRoom(low: Double, high: Double): Double =
    max(max((high - low) * SPAN_ROOM, high * LEVEL_ROOM), MIN_ROOM)

/**
 * An axis from zero to at least [most], in whole steps so about [ticks] labels read as round numbers. Nothing to show
 * still has an axis: zero to one.
 */
internal fun zeroScale(most: Double, ticks: Int): ValueScale {
    val top = max(most, 1.0)
    val step = max(roundStep(top / ticks.coerceAtLeast(1)), 1.0)
    return ValueScale(0.0, ceil(top / step) * step, step)
}

/** The smallest of 1, 2 or 5 times a power of ten that is at least [raw]. */
internal fun roundStep(raw: Double): Double {
    if (raw <= 0.0) return 1.0
    val magnitude = TEN.pow(floor(log10(raw)))
    val fraction = raw / magnitude
    return magnitude * ROUND_FRACTIONS.first { fraction <= it + EPSILON }
}

private const val SPAN_ROOM = 0.15
private const val LEVEL_ROOM = 0.02
private const val MIN_ROOM = 0.5
private const val TEN = 10.0
private const val EPSILON = 1e-9
private val ROUND_FRACTIONS = listOf(1.0, 2.0, 5.0, 10.0)
