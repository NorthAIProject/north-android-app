package com.fernandocorreia.khepri.feature.today.data.remote

import com.fernandocorreia.khepri.core.api.model.DayTrendDto
import com.fernandocorreia.khepri.core.api.model.DayTrendsDto
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrend
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.model.FastBar
import com.fernandocorreia.khepri.feature.today.domain.model.TrendKey
import com.fernandocorreia.khepri.feature.today.domain.model.TrendSample

/** A series under a key this build does not know is left out, so the cards it does know still show. */
internal fun DayTrendsDto.toTrends(): DayTrends =
    DayTrends(
        series = series.mapNotNull { it.toTrend() },
        fasts = fasts.map { FastBar(it.startedAt, it.hours, it.targetHours, it.met) },
    )

private fun DayTrendDto.toTrend(): DayTrend? =
    key.toKey()?.let { key ->
        DayTrend(key, unit, points.map { TrendSample(it.at, it.value) }, headline, count, windowDays)
    }

private fun DayTrendDto.Key.toKey(): TrendKey? =
    when (this) {
        DayTrendDto.Key.WEIGHT -> TrendKey.Weight
        DayTrendDto.Key.SYSTOLIC -> TrendKey.Systolic
        DayTrendDto.Key.ACTIVE_ENERGY -> TrendKey.ActiveEnergy
        DayTrendDto.Key.SLEEP -> TrendKey.Sleep
        DayTrendDto.Key.CAFFEINE -> TrendKey.Caffeine
        DayTrendDto.Key.UNKNOWN -> null
    }
