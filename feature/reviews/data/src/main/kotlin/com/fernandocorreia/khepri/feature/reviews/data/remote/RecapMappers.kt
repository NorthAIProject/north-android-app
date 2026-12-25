package com.fernandocorreia.khepri.feature.reviews.data.remote

import com.fernandocorreia.khepri.core.api.endpoint.RecapApi
import com.fernandocorreia.khepri.core.api.model.RecapDayDto
import com.fernandocorreia.khepri.core.api.model.RecapDto
import com.fernandocorreia.khepri.core.api.model.RecapSharedDto
import com.fernandocorreia.khepri.core.api.model.RecapTotalsDto
import com.fernandocorreia.khepri.core.api.model.ShareRecapRequestDto
import com.fernandocorreia.khepri.core.model.AreaDay
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapHighlight
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapTotals

internal fun RecapRange.toQuery() =
    when (this) {
        RecapRange.Week -> RecapApi.RangeGetRecap.WEEK
        RecapRange.Month -> RecapApi.RangeGetRecap.MONTH
    }

internal fun RecapRange.toRequest(shareTraining: Boolean) =
    ShareRecapRequestDto(
        range =
            when (this) {
                RecapRange.Week -> ShareRecapRequestDto.Range.WEEK
                RecapRange.Month -> ShareRecapRequestDto.Range.MONTH
            },
        shareTraining = shareTraining,
    )

internal fun RecapDto.toRecap() =
    Recap(
        since = since,
        until = until,
        totals = totals.toTotals(),
        before = prior.toTotals(),
        checkInStreak = checkInStreak,
        days = days.map { it.toAreaDay() },
        highlights = highlights.map { RecapHighlight(it.title, it.occurredAt) },
    )

private fun RecapTotalsDto.toTotals() = RecapTotals(activeDays, workouts, sets, foodLogs, checkIns)

private fun RecapDayDto.toAreaDay() =
    AreaDay(date, trained = workouts + sets > 0, ate = foodLogs > 0, checkedIn = checkIns > 0)

internal fun RecapSharedDto.toAudience() = if (trainingShared) RecapAudience.Friends else RecapAudience.OnlyYou
