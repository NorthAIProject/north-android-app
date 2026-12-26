package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.InsightsChartDto
import com.fernandocorreia.khepri.core.api.model.InsightsDeltaDto
import com.fernandocorreia.khepri.core.api.model.InsightsRangeDto
import com.fernandocorreia.khepri.core.api.model.InsightsSummaryDto
import com.fernandocorreia.khepri.core.api.model.InsightsSummaryPinnedInnerDto
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaScore
import com.fernandocorreia.khepri.feature.progress.domain.model.Change
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsRange
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsSummary
import com.fernandocorreia.khepri.feature.progress.domain.model.InsightsWindow
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledChart
import com.fernandocorreia.khepri.feature.progress.domain.model.LabelledSeries
import com.fernandocorreia.khepri.feature.progress.domain.model.PinnedNumber

internal fun InsightsSummaryDto.toInsightsSummary(): InsightsSummary =
    InsightsSummary(
        range = range.toInsightsRange(),
        scores = scores.map { AreaScore(it.key, it.label, it.points, it.verdict, it.reason, it.hasData) },
        pinned = pinned.map { it.toPinnedNumber() },
        highlights = highlights,
        onTrack = onTrack,
        judged = judged,
        isEmpty = empty,
    )

private fun InsightsRangeDto.toInsightsRange(): InsightsRange =
    InsightsRange(key, label, options.map { InsightsWindow(it.key, it.label) })

private fun InsightsSummaryPinnedInnerDto.toPinnedNumber(): PinnedNumber =
    PinnedNumber(
        label = label,
        value = value,
        note = note,
        change = if (delta.hasPrior) Change(delta.direction, delta.pct) else null,
        metricKey = metricKey?.takeIf { it.isNotEmpty() },
        recent = chart?.series?.firstOrNull()?.propertyValues.orEmpty(),
    )

internal fun InsightsDeltaDto.toChange(): Change? = if (hasPrior) Change(direction, pct) else null

internal fun InsightsChartDto.toChart(): LabelledChart =
    LabelledChart(labels, series.map { LabelledSeries(it.label, it.propertyValues) })

/** The chart, or null when the page says there is nothing in it. */
internal fun InsightsChartDto.onlyWhen(hasData: Boolean): LabelledChart? = if (hasData) toChart() else null
