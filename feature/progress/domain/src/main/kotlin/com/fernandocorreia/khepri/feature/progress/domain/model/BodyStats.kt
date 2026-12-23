package com.fernandocorreia.khepri.feature.progress.domain.model

import java.time.LocalDate

/**
 * `GET /training-stats/body`: weight with the trend under its noise, and the girths measured inside the window in the
 * server's order. Fetched live, never stored.
 */
data class BodyStats(
    val range: StatsRange?,
    val units: StatsUnits,
    val weight: WeightTrend,
    val measurements: List<Girth>,
)

/**
 * One point per day weighed in [raw], and the trend on each of those days in [trend]; both are sent whatever the
 * [state]. [ratePerWeekKg] is negative when falling and null when the state is short of data.
 */
data class WeightTrend(
    val state: StatsState,
    val needs: List<StatsNeed>,
    val raw: List<WeightPoint>,
    val trend: List<WeightPoint>,
    val ratePerWeekKg: Double?,
    val read: String,
)

data class WeightPoint(val date: LocalDate, val kg: Double)

/** One girth over time, oldest first and never empty. [key] is an open string; [label] is the server's name for it. */
data class Girth(val key: String, val label: String, val points: List<GirthPoint>)

data class GirthPoint(val date: LocalDate, val cm: Double)
