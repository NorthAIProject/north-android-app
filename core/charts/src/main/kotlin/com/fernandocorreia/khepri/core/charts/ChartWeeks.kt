package com.fernandocorreia.khepri.core.charts

import androidx.compose.runtime.Immutable

/** One week: [planned] sessions, [done] of them, and the [label] under its column. */
@Immutable public data class WeekColumn(val label: String, val planned: Int, val done: Int)

/**
 * One week's bar. [usual] is the week's baseline, or null where the line has nothing to say: the caller leaves it out
 * of the running week and of weeks before the first set.
 */
@Immutable public data class WeekLoad(val label: String, val value: Double, val usual: Double? = null)

/** One day's bar: its [label] under it, and the caller's [valueText] over it. */
@Immutable public data class DayBar(val label: String, val value: Double, val valueText: String)
