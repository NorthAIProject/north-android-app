package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.InsightMetricComparisonDto
import com.fernandocorreia.khepri.core.api.model.InsightMetricDto
import com.fernandocorreia.khepri.core.api.model.InsightsUsualRangeDto
import com.fernandocorreia.khepri.feature.progress.domain.model.ComparedWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.Comparison
import com.fernandocorreia.khepri.feature.progress.domain.model.MetricDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.UsualBand

internal fun InsightMetricDto.toMetricDetail(): MetricDetail =
    MetricDetail(
        label = label,
        rangeLabel = range.label,
        headline = headline,
        trend = trend.word.takeIf { trend.hasPrior },
        note = note,
        chart = chart.onlyWhen(hasData),
        usual = usual?.toUsualBand(),
        comparison = comparison.toComparison(),
        highlights = highlights,
        isFromHealth = health == true,
    )

private fun InsightsUsualRangeDto.toUsualBand(): UsualBand =
    UsualBand(low = (mean - sd).coerceAtLeast(0.0), high = mean + sd, text = text)

private fun InsightMetricComparisonDto.toComparison(): Comparison? =
    if (!hasPrior) null
    else
        Comparison(
            ComparedWindow(currentLabel, currentValue, currentPct),
            ComparedWindow(priorLabel, priorValue, priorPct),
        )
