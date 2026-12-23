package com.fernandocorreia.khepri.feature.progress.ui.lift

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecord
import com.fernandocorreia.khepri.feature.progress.domain.model.RepRecords
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock
import com.fernandocorreia.khepri.feature.progress.ui.stats.previewStrength
import com.fernandocorreia.khepri.feature.progress.ui.stats.shown
import java.time.LocalDate

private val loading = LiftStatsUiState("barbell-squat", "Barbell Squat")

private val previewRecords =
    RepRecords(
        StatsUnits.Metric,
        "barbell-squat",
        "Barbell Squat",
        listOf(RepRecord(1, 132.5, LocalDate.of(2026, 10, 2)), RepRecord(5, 120.0, LocalDate.of(2026, 11, 20))),
    )

@Composable
private fun Preview(state: LiftStatsUiState) {
    KhepriTheme { LiftStatsContent(state, onEvent = {}) }
}

@Preview @Composable private fun LoadingPreview() = Preview(loading)

@Preview(heightDp = 1100)
@Composable
private fun ContentPreview() =
    Preview(loading.copy(strength = shown(previewStrength()), recordsOpen = true, records = shown(previewRecords)))

/** The server follows only the most trained lifts, and this one has no loaded set yet. */
@Preview
@Composable
private fun EmptyPreview() =
    Preview(
        loading.copy(
            strength = shown(previewStrength().copy(lifts = emptyList())),
            recordsOpen = true,
            records = shown(previewRecords.copy(rows = emptyList())),
        )
    )

@Preview
@Composable
private fun FailedPreview() =
    Preview(loading.copy(strength = StatsBlock(Loadable.Failed(AppError.Network(interrupted = false)))))
