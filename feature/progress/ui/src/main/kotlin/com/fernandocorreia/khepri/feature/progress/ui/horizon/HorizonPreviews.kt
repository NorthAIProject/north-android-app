package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Forecast
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastNeed
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastPoint
import com.fernandocorreia.khepri.feature.progress.domain.model.FormNote
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.LoggedBest
import com.fernandocorreia.khepri.feature.progress.domain.model.PastForecast
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.HorizonLiftContent
import com.fernandocorreia.khepri.feature.progress.ui.horizon.lift.LiftAhead
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import java.time.LocalDate

internal val previewHorizonToday: LocalDate = LocalDate.of(2026, 11, 18)

/** Daily for a fortnight, then weekly to twelve weeks, as the server counts. */
@Suppress("MagicNumber") internal val previewOffsets = (0..14).toList() + (21..84 step 7)

@Suppress("MagicNumber")
private fun points(now: Double, aWeek: Double, upTo: Int = 84) =
    previewOffsets
        .filter { it <= upTo }
        .map {
            val mid = now + aWeek * it / 7
            ForecastPoint(it, mid - it * 0.02, mid, mid + it * 0.03)
        }

@Suppress("MagicNumber")
internal val previewSquat =
    Forecast(
        ForecastOf.Lift("barbell-squat", "Barbell Squat"),
        "kg",
        isReady = true,
        now = 136.5,
        points = points(136.5, 0.5),
        trackRecord = "Would have landed in range 23 of 23 times",
        note = "Progressing",
    )

@Suppress("MagicNumber")
internal val previewHorizon =
    Horizon(
        isReady = true,
        whatIf = WhatIf(),
        needs = emptyList(),
        summary = listOf("Barbell Squat is climbing.", "Body weight is drifting down slowly."),
        disclaimer = "Ranges from your own logs. They are estimates, not promises.",
        hasPlan = true,
        days =
            previewOffsets.map {
                HorizonDay(
                    it,
                    previewHorizonToday.plusDays(it.toLong()),
                    mapOf(
                        "quads" to 0.8 / (1 + it % 4),
                        "glutes" to 0.6 / (1 + it % 4),
                        "chest" to 0.7 / (1 + (it + 2) % 4),
                        "triceps" to 0.4 / (1 + (it + 2) % 4),
                        "lats" to 0.3 / (1 + (it + 1) % 4),
                    ),
                )
            },
        forecasts =
            listOf(
                previewSquat,
                Forecast(
                    ForecastOf.Lift("bench-press", "Bench Press"),
                    "kg",
                    isReady = true,
                    now = 88.0,
                    points = points(88.0, 0.0, upTo = 35),
                    note = "Plateau",
                ),
                Forecast(
                    ForecastOf.BodyWeight,
                    "kg",
                    isReady = true,
                    now = 81.2,
                    points = points(81.2, -0.25),
                    footnote = "Target weight from 9 December at the earliest",
                ),
                Forecast(ForecastOf.Waist, "cm", isReady = false, needs = listOf("1 of 4 waist measurements")),
            ),
        lighterWeekReasons = listOf("Your last three weeks were each harder than the one before.", "Sleep is down."),
    )

@Suppress("MagicNumber")
internal val previewTooLittle =
    previewHorizon.copy(
        isReady = false,
        hasPlan = false,
        needs =
            listOf(
                ForecastNeed("3 of 6 Barbell Squat sessions", 3, 6),
                ForecastNeed("2 of 8 days with a weigh-in", 2, 8),
                ForecastNeed("No waist measurements yet", 0, 4),
            ),
    )

@Suppress("MagicNumber")
internal val previewLift =
    LiftAhead(
        LiftForecast(
            previewSquat,
            history = List(12) { LoggedBest(previewHorizonToday.minusDays(78L - 7 * it), 128.0 + it * 0.7 + it % 3) },
            past =
                listOf(
                    PastForecast(previewHorizonToday.minusDays(28), 134.0, 136.5),
                    PastForecast(previewHorizonToday.minusDays(35), 133.5, 134.8),
                ),
            formNote =
                FormNote(
                    previewHorizonToday.minusDays(3),
                    "Depth was even on every rep.",
                    Clarity.Medium,
                    cue = "Keep the bar over the middle of the foot.",
                ),
        ),
        previewHorizonToday,
    )

internal val previewLiftRoute = Route.HorizonLift("barbell-squat", "Barbell Squat")

internal fun <T> shownBlock(value: T) = StatsBlock(Loadable.Content(value))

@Composable
private fun Sheet(state: HorizonUiState) {
    KhepriTheme { Surface(color = KhepriTheme.colors.background) { HorizonContent(state, onEvent = {}) } }
}

@Preview @Composable private fun LoadingPreview() = Sheet(HorizonUiState())

@Preview
@Composable
private fun FailedPreview() = Sheet(HorizonUiState(StatsBlock(Loadable.Failed(AppError.Network(interrupted = false)))))

@Preview @Composable private fun ReadyPreview() = Sheet(HorizonUiState(shownBlock(previewHorizon), dayIndex = 5))

@Preview @Composable private fun TooLittlePreview() = Sheet(HorizonUiState(shownBlock(previewTooLittle)))

@Preview
@Composable
private fun LiftPreview() {
    KhepriTheme { HorizonLiftContent(previewLiftRoute, PageUiState(shownBlock(previewLift)), onEvent = {}) }
}
