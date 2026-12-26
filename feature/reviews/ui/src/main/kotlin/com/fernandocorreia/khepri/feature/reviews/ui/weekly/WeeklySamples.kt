package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.RankedGoal
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekDraft
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekFocus
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import java.time.LocalDate

internal val previewWeeklyReview =
    WeeklyReview(
        planning = LocalDate.of(2026, 11, 23),
        report =
            """
            ## What moved

            - Squat top set went from 80 to **85 kg**.
            - Four check-ins, one more than the week before.

            ## Next week

            Lights out by 23:00 on the nights before training.
            """
                .trimIndent(),
        last = WeekFocus(listOf("Sleep by 23:00", "Three runs"), WeekVolume.Hold),
        current = null,
        goals =
            listOf(
                RankedGoal("run", "Run a half marathon"),
                RankedGoal("deck", "Ship the portfolio"),
                RankedGoal("read", "Read twelve books this year"),
            ),
        lighterWeekReason = "Two lifts have stalled for three weeks.",
    )

internal val previewWeek =
    WeeklyReviewUiState(
        PageState(Loadable.Content(previewWeeklyReview)),
        draft = WeekDraft.of(previewWeeklyReview),
        start = WeekDraft.of(previewWeeklyReview),
    )
