package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.InsightsAreaDto
import com.fernandocorreia.khepri.core.api.model.InsightsAreasDto
import com.fernandocorreia.khepri.core.api.model.InsightsConsistencyDto
import com.fernandocorreia.khepri.core.api.model.InsightsTimelineDto
import com.fernandocorreia.khepri.feature.progress.domain.model.ActiveDay
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaWeeks
import com.fernandocorreia.khepri.feature.progress.domain.model.AreasByWeek
import com.fernandocorreia.khepri.feature.progress.domain.model.Consistency
import com.fernandocorreia.khepri.feature.progress.domain.model.Timeline
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineEntry
import com.fernandocorreia.khepri.feature.progress.domain.model.TimelineFilter

internal fun InsightsAreasDto.toAreasByWeek(): AreasByWeek = AreasByWeek(areas.map { it.toAreaWeeks() }, focus)

private fun InsightsAreaDto.toAreaWeeks(): AreaWeeks =
    AreaWeeks(
        key = key,
        label = label,
        points = points.takeIf { hasData },
        verdict = verdict,
        weeks = trend.map { week -> week.points.takeIf { week.hasData } },
    )

internal fun InsightsConsistencyDto.toConsistency(): Consistency =
    Consistency(
        days = days.map { ActiveDay(it.date, it.trained, it.checkedIn) },
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        longestGap = longestGap,
        bestWeek = bestWeek.days,
        thisWeek = thisWeek,
        usualPerWeek = usualPerWeek.takeIf { it > 0 },
        checkInStreak = checkInStreak,
    )

internal fun InsightsTimelineDto.toTimeline(): Timeline =
    Timeline(
        entries = propertyEntries.map { TimelineEntry(it.label, it.at, it.title, it.detail) },
        filters = filters.map { TimelineFilter(it.key.takeIf(String::isNotEmpty), it.label, it.count) },
        isCut = overflow,
    )
