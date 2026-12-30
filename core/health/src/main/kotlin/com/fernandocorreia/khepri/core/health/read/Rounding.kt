package com.fernandocorreia.khepri.core.health.read

import kotlin.math.floor

private const val TENTHS = 10
private const val HALF = 0.5

/** One decimal, a half away from zero, as iOS sends its figures. No figure here is below zero. */
internal fun Double.toTenths(): Double = floor(this * TENTHS + HALF) / TENTHS
