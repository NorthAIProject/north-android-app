package com.fernandocorreia.khepri.feature.progress.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

@Composable
private fun Preview(state: TrainingStatsUiState) {
    KhepriTheme { TrainingStatsContent(state, onEvent = {}) }
}

private fun everyBlock(error: AppError): TrainingStatsUiState {
    val failed = StatsBlock<Nothing>(Loadable.Failed(error))
    return TrainingStatsUiState(
        changes = failed,
        plan = failed,
        strength = failed,
        balance = failed,
        body = failed,
    )
}

@Preview @Composable private fun LoadingPreview() = Preview(TrainingStatsUiState())

@Preview(heightDp = 2400) @Composable private fun ContentPreview() = Preview(previewStats())

@Preview(heightDp = 1200) @Composable private fun EmptyPreview() = Preview(previewShortStats())

@Preview @Composable private fun FailedPreview() = Preview(everyBlock(AppError.Network(interrupted = false)))

@Preview @Composable private fun UnavailablePreview() = Preview(everyBlock(AppError.NotFound(null)))
