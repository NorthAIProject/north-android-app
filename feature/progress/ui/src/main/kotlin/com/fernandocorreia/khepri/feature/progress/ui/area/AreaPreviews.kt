package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.DatedAmount
import com.fernandocorreia.khepri.feature.progress.domain.model.DayGroup
import com.fernandocorreia.khepri.feature.progress.domain.model.LiftedExercise
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternFinding
import com.fernandocorreia.khepri.feature.progress.domain.model.PatternsPage
import com.fernandocorreia.khepri.feature.progress.ui.activity.ActivityYearContent
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseContent
import com.fernandocorreia.khepri.feature.progress.ui.lifted.LiftedExerciseUiState
import com.fernandocorreia.khepri.feature.progress.ui.page.PageUiState
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import java.time.LocalDate

@Preview
@Composable
private fun LoadingPreview() = KhepriTheme { AreaContent(AreaUiState(InsightsArea.Body, "week"), onEvent = {}) }

@Preview
@Composable
private fun FailedPreview() {
    val failed = StatsBlock<Nothing>(Loadable.Failed(AppError.Network(interrupted = false)))
    KhepriTheme { AreaContent(AreaUiState(InsightsArea.Body, "week", failed), onEvent = {}) }
}

@Preview
@Composable
private fun PatternsPreview() {
    val finding =
        PatternFinding(
            "caffeine-sleep",
            "Late caffeine, shorter nights",
            "You slept less after caffeine past 14:00.",
            "min",
            DayGroup("After late caffeine", mean = 402.0, days = 11),
            DayGroup("Other nights", mean = 451.0, days = 46),
        )
    val page = shown(PatternsPage(days = 90, findings = listOf(finding)))
    KhepriTheme { AreaContent(AreaUiState(InsightsArea.Patterns, "quarter", page), onEvent = {}) }
}

@Preview
@Composable
private fun EmptyPreview() {
    val page = shown(PatternsPage(days = 30, findings = emptyList()))
    KhepriTheme { AreaContent(AreaUiState(InsightsArea.Patterns, "month", page), onEvent = {}) }
}

@Preview
@Composable
private fun ExercisePreview() {
    val first = LocalDate.parse("2026-10-26")
    val exercise =
        LiftedExercise(
            key = "barbell-squat",
            name = "Barbell Squat",
            sets = 16,
            reps = 82,
            volumeKg = 8200.0,
            bestWeightKg = 120.0,
            bestE1rmKg = 137.5,
            lastOn = first.plusDays(14),
            trend = listOf(DatedAmount(first, 131.0), DatedAmount(first.plusDays(14), 137.5)),
        )
    val state = LiftedExerciseUiState("Barbell Squat", PageUiState(shown(exercise)))
    KhepriTheme { LiftedExerciseContent(state, onEvent = {}) }
}

@Preview
@Composable
private fun ActivityPreview() = KhepriTheme { ActivityYearContent("Running", PageUiState(), onEvent = {}) }
