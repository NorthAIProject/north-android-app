package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.TrainingStatsBodyDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsWeightDto
import com.fernandocorreia.khepri.core.api.model.TrainingStatsWeightPointDto
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyStats
import com.fernandocorreia.khepri.feature.progress.domain.model.Girth
import com.fernandocorreia.khepri.feature.progress.domain.model.GirthPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.WeightTrend

internal fun TrainingStatsBodyDto.toBodyStats(): BodyStats =
    BodyStats(
        range = range.toStatsRange(),
        units = units.toStatsUnits(),
        weight = weight.toWeightTrend(),
        measurements =
            measurements.map { girth ->
                Girth(girth.key, girth.label, girth.points.map { GirthPoint(it.date, it.cm) })
            },
    )

private fun TrainingStatsWeightDto.toWeightTrend(): WeightTrend =
    WeightTrend(
        state = state.toStatsState(),
        needs = needs.toNeeds(),
        raw = raw.toWeightPoints(),
        trend = trend.toWeightPoints(),
        ratePerWeekKg = ratePerWeekKg,
        read = read,
    )

private fun List<TrainingStatsWeightPointDto>.toWeightPoints(): List<WeightPoint> = map { WeightPoint(it.date, it.kg) }
