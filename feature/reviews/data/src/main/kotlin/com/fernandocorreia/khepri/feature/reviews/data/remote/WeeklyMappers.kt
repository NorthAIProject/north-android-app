package com.fernandocorreia.khepri.feature.reviews.data.remote

import com.fernandocorreia.khepri.core.api.model.SetWeeklyFocusRequestDto
import com.fernandocorreia.khepri.core.api.model.WeeklyFocusDto
import com.fernandocorreia.khepri.core.api.model.WeeklyReviewDto
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekFocus
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview

/** The one volume a review suggests. Another a later server might suggest is not this build's to show. */
private const val LIGHTER = "deload"

internal fun WeeklyReviewDto.toReview() =
    WeeklyReview(
        planning = planning,
        report = report?.takeIf { it.ready }?.body,
        last = last?.toFocus(),
        current = current?.toFocus(),
        goals = goals.map { RankedGoal(it.id, it.title) },
        lighterWeekReason = suggestedReason?.takeIf { suggestedVolume == LIGHTER && it.isNotEmpty() },
    )

private fun WeeklyFocusDto.toFocus() =
    WeekFocus(
        priorities,
        when (volume) {
            WeeklyFocusDto.Volume.BUILD -> WeekVolume.Build
            WeeklyFocusDto.Volume.DELOAD -> WeekVolume.Deload
            WeeklyFocusDto.Volume.HOLD,
            WeeklyFocusDto.Volume.UNKNOWN -> WeekVolume.Hold
        },
    )

internal fun WeekDraft.toRequest() =
    SetWeeklyFocusRequestDto(
        priorities = submitted,
        goalOrder = goalOrder,
        volume =
            when (volume) {
                WeekVolume.Hold -> SetWeeklyFocusRequestDto.Volume.HOLD
                WeekVolume.Build -> SetWeeklyFocusRequestDto.Volume.BUILD
                WeekVolume.Deload -> SetWeeklyFocusRequestDto.Volume.DELOAD
            },
    )
