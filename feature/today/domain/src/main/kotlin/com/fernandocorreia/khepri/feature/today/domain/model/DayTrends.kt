package com.fernandocorreia.khepri.feature.today.domain.model

import java.time.Instant

/**
 * `GET /day/trends`: the series the server has data for, in its order (weight, systolic, energy, sleep, caffeine), and
 * the recent finished fasts against their targets. Fetched live, never stored.
 */
data class DayTrends(val series: List<DayTrend>, val fasts: List<FastBar>)

/** One trend card: its readings oldest first, the [headline] number, and [count] readings or days in [windowDays]. */
data class DayTrend(
    val key: TrendKey,
    val unit: String,
    val points: List<TrendSample>,
    val headline: Double,
    val count: Int,
    val windowDays: Int,
)

enum class TrendKey {
    Weight,
    Systolic,
    ActiveEnergy,
    Sleep,
    Caffeine,
}

data class TrendSample(val at: Instant, val value: Double)

data class FastBar(val startedAt: Instant, val hours: Double, val targetHours: Int, val met: Boolean)
