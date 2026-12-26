package com.fernandocorreia.khepri.feature.reviews.ui.recap

import com.fernandocorreia.khepri.core.model.AreaDay
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapHighlight
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapTotals
import java.time.Instant
import java.time.LocalDate

private val today: LocalDate = LocalDate.of(2026, 10, 15)

private fun days(count: Int) =
    List(count) { index ->
        val back = count - 1 - index
        AreaDay(today.minusDays(back.toLong()), trained = back % 2 == 0, ate = back % 5 != 3, checkedIn = back % 3 != 1)
    }

internal val previewRecap =
    Recap(
        since = today.minusDays(6),
        until = today,
        totals = RecapTotals(activeDays = 6, workouts = 4, sets = 62, foodLogs = 18, checkIns = 5),
        before = RecapTotals(activeDays = 5, workouts = 4, sets = 71, foodLogs = 12, checkIns = 3),
        checkInStreak = 3,
        days = days(count = 7),
        highlights =
            listOf(
                RecapHighlight("Bench press: 82.5 kg, a new best", Instant.parse("2026-10-14T18:20:00Z")),
                RecapHighlight("Goal reached: Three runs a week", Instant.parse("2026-10-11T09:00:00Z")),
            ),
    )

internal val previewMonth =
    previewRecap.copy(
        since = today.minusDays(29),
        totals = RecapTotals(activeDays = 27, workouts = 16, sets = 1_248, foodLogs = 73, checkIns = 21),
        before = RecapTotals(activeDays = 27, workouts = 12, sets = 980, foodLogs = 80, checkIns = 19),
        days = days(count = 30),
    )

internal val previewRecapState = RecapUiState(page = PageState(Loadable.Content(previewRecap)))
