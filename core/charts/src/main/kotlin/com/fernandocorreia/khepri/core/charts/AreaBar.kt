package com.fernandocorreia.khepri.core.charts

/** A day of [AreaBars]: which of the three it had, and what is written under it. */
public data class AreaBar(
    val training: Boolean,
    val food: Boolean,
    val checkIn: Boolean,
    val label: String? = null,
)
